# Woodland Flowers Pack V2 — Handoff Card (4 3D Wildflowers + 5 Items)

- **Status:** **Approved by user (2026-12-07)** — Ready for Claude to merge from `neon/studio`!
- **Branch:** `neon/studio`
- **Plan:** `docs/plans/woodland-flowers.md`
- **Generator & On-Disk Verifier:** `node tools/woodland_flowers.js game` (also `counts` and `verify`)
- **Automated Verification:**
  - **Stage 2 Zero-Clip & Zero-Headless-Stem Gate (`counts`):** **`ERRORS: 0`** across all 4 species × 5 growth forms (`f0..f4`) × all grown stages + `young` + `sprout` (`0` bloom overlaps, `0` rejected/headless stems, all 4 Wall-Hugger forms strictly flush at `-3.04` to `-3.66 px` vs `-8.0 px` wall).
  - **On-Disk Minecraft 1.21.1 Audit (`verify`):** **`PASS (0 errors)`** across **`16` blockstates, `125` `neoforge:composite` (`cutout_mipped`) root models, `2,194` child parts, `5,225` Minecraft 1.21.1 legal elements (`[-16, 32]`, legal angles, UV `[0, 16]`), `2,324` PNG checks, and `5` crisp `16×16` item icons & models!**

---

## 1. Exported Species, 5 Growth Forms & Lifecycle Stages

Built to the exact **Savanna Lilies V2.2 3D sculpted craft** (`neoforge:composite`, `6°`-quantized Y-parts, `minecraft:cutout_mipped`, 4×4 SSAA power-of-16 RGBA sheets with 4-texel padding + RGB bleed) so they plug straight into Claude's `LilyShape`, `LilyRoom` (wall-aware growth), `LilySway` (`PlantSwayEngine`), and `#antcolonies:nectar_flowers` (`nectar=0..3`) systems:

| # | Block ID | Sheet | Forms (`shape=0..4`, **Wall-Hugger** bolded) | Stages (+ `_young`, `_sprout`, `_guard`) | Faces (Max) | Height | Ecosystem & Pollinator Role |
|---|---|---|---|---|---|---|---|
| 1 | `antcolonies:sodom_apple` (*Solanum incanum*) | `112×96` | `0` Open Bushy Clump, `1` Tall Forked Stem, `2` Low Spreading Patch, `3` Twin Crown, **`4` Sun-Leaning Wall** (`back_x = -3.21 px`) | `leafy`, `buds`, **`flowering`**, **`fruiting`** | `162–226` | `0.77–1.16 b` | Royal-purple 5-petal cupped stars + golden 5-anther cone & emerald pistil (`flowering` + 2 lingering stars in `fruiting`) + 3 glossy golden **poisonous apples** (grazers avoid; right-click harvest `sodom_apple`!). Sunny woodland glades & path edges. |
| 2 | `antcolonies:lions_ear` (*Leonotis leonurus*) | `80×64` | `0` Classic Triad Spires, `1` Tall Cathedral Spire, `2` Arching Meadow Clump, **`3` Wall-Leaning Spire** (`back_x = -3.04 px`), `4` Twin Clump | `leafy`, `buds`, **`early`**, **`full`**, `seed` | `341` | `1.03–1.32 b` | Tall vertical herbaceous spires stacked with blazing 12-hood fiery tangerine velvet blossom crowns (`early` = lower tier open, `full` = stacked multi-tier fireworks, `seed` = bronze toasted spiky calyxes). Flagship Honeybee & Hawkmoth nectar magnet in sunny woodland meadows & mound margins. |
| 3 | `antcolonies:sun_daisy` (*Gerbera jamesonii*) | `112×96` | `0` Sunny Crown, `1` Tall Graceful Trio, `2` Low Wide Cushion, `3` Twin Rosette, **`4` Sun-Leaning Wall** (`back_x = -3.66 px`) | `leafy`, `buds`, **`flowering`**, `seed` | `158–213` | `0.61–0.81 b` | Low dark-emerald scalloped rosettes launching zero-gap 16-ray coral-magenta sunbursts + circular Fibonacci marigold/espresso disc (`flowering`) → fluffy ivory seed puffs (`seed`). Bright ground-level carpet in open woodland glades. |
| 4 | `antcolonies:african_lily` (*Agapanthus africanus*) | `96×96` | `0` Graceful Fountain, `1` Tall Double Scape, `2` Wide Arching Clump, **`3` Shade-Leaning Wall** (`back_x = -3.14 px`), `4` Twin Rhizome | `leafy`, `buds`, **`flowering`**, `pods` | `228–248` | `1.03–1.34 b` | Arching blue-green strap fountains topped by 14-floret cobalt-sapphire spherical trumpet umbel globes w/ 3D 6-petal facing star-mouth rosettes (`flowering`) → clustered 3-sided emerald pods (`pods`). Dappled umbrella-thorn shade & woodland thicket/pan edges. |

*(Bold stages have active 3D `perches` for pollinators & `nectar=0..3` foraging!)*

---

## 2. Exported Fruit, Seed & Rhizome Items (`5` `16×16` PNGs + `models/item/*.json`)

All icons live in `assets/antcolonies/textures/item/<id>.png` with matching `minecraft:item/generated` models in `assets/antcolonies/models/item/<id>.json`:

- **`antcolonies:sodom_apple`** — Glossy golden-yellow toxic berry with 5-point prickly emerald calyx (right-click harvest `2–3` from `sodom_apple` `stage=fruiting`, resetting to `leafy`; suggested poisonous if eaten by players—brief Poison/Nausea—or craft into `sodom_apple_seeds` / yellow dye).
- **`antcolonies:sodom_apple_seeds`** — Plants `sodom_apple_sprout` on `#minecraft:dirt`.
- **`antcolonies:lions_ear_seeds`** — Toasted bronze spiky calyx seed pod with orange glint; plants `lions_ear_sprout` on `#minecraft:dirt`.
- **`antcolonies:sun_daisy_seeds`** — Fluffy ivory-cream Gerbera parachute seed tuft; plants `sun_daisy_sprout` on `#minecraft:dirt`.
- **`antcolonies:african_lily_rhizome`** — Chunky pale-olive fleshy root crown with cobalt shoot; plants `african_lily_sprout` on `#minecraft:dirt`.

---

## 3. Blockstates, Spatial Data & `PlantSwayEngine` Physics (`data/antcolonies/<flower>/`)

100% drop-in compatible with `LilyShape`, `LilyRoom` wall-aware growth, and `LilySway`:

- **Blockstates (`16` JSONs):** `<flower>.json` (`facing=north|east|south|west, nectar=0..3, shape=0..4, stage=...`), `<flower>_young.json` (`facing, shape=0..4`), `<flower>_sprout.json` (`facing, shape=0..4`), and `<flower>_guard.json`.
- **Spatial Data (`data/antcolonies/<flower>/{grown,young,sprout}_{0..4}.json`):**
  - `outlines`: per-stage 3-band selection box bounds `[x0, y0, z0, x1, y1, z1]` in model-centered pixels.
  - `perches`: per-stage exact 3D bee/moth landing coordinates `{ at, face, flower }` (every open bloom has verified zero-clip petal clearance for `0.23 b` **East African Honey Bees** `flower_forage` and **Death's-Head Hawk Moths** `feed_sip`).
  - `guards`: occupied neighbor block offsets `[dx, dy, dz]` (e.g. `[0, 1, 0]` for tall forms) for `_guard` blocks.
  - `facing`: `0` on the dedicated cardinal Flush Wall-Hugger form (`shape=4` for `sodom_apple`/`sun_daisy`; `shape=3` for `lions_ear`/`african_lily`) so rotating `+X` away from any solid cardinal wall guarantees **zero wall clipping** (`back_x_min >= -3.66 px` vs wall at `-8.0 px`).
  - `physics`: data-driven `PlantSwayEngine` / `LilySway` wake-on-touch spring + `<= 16 b` ambient breeze profile:
    - `sodom_apple`: `woody_shrub` (`max_tilt_deg: 16`, `stiffness: 22`, `damping: 0.85`, `breeze_deg: 2.2`, `shed_particle: "violet_pollen"`)
    - `lions_ear`: `soft_herb` (`max_tilt_deg: 28`, `stiffness: 16`, `damping: 0.83`, `breeze_deg: 3.6`, `shed_particle: "orange_pollen"`)
    - `sun_daisy`: `soft_herb` (`max_tilt_deg: 24`, `stiffness: 20`, `damping: 0.82`, `breeze_deg: 3.2`, `shed_particle: "coral_petal"`)
    - `african_lily`: `soft_herb` (`max_tilt_deg: 25`, `stiffness: 17`, `damping: 0.85`, `breeze_deg: 2.8`, `shed_particle: "cobalt_pollen"`)

---

## 4. Woodland Worldgen Guidance (Step 1 Woodland, `docs/plans/dry-savanna.md`)

- **Woodland Gate:** Mark all 4 flowers as **Woodland** (`TreeLands` / dryness gate) from day one so they enrich Savanna Woodland without spilling into deep Dry Savanna later.
- **Natural Micro-Habitat Placement (drifts of `2–5`, never chaotic uniform spam):**
  - **Sodom Apple:** Sunny woodland glades, path edges, and lightly disturbed soil around thicket fringes (grazers skip it because of toxic berries!).
  - **Lion's Ear:** Sunny open woodland meadows and fertile termite-mound margins (dramatic tall vertical orange flame spires!).
  - **African Sun Daisy:** Low bright coral-magenta drifts carpeting open sunny woodland clearings (contrasts cleanly beside tall Lion's Ear & green bushes).
  - **African Lily:** Dappled shade beneath Umbrella Thorn canopies, woodland thicket borders, and moist pan approaches.
- **Wall-Aware Placement:** When spawning or growing next to a solid block (trunk, boulder, bank, mound wall), snap to the species' Wall-Hugger `shape` (`4` for `sodom_apple`/`sun_daisy`, `3` for `lions_ear`/`african_lily`) with `facing` pointed away from the wall.
