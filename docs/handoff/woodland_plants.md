# Woodland Bushes & Pans Plants Pack — Handoff Card (6 Species + 10 Items)

- **Status:** **Approved by user (2026-12-07)** — Ready for Claude to merge from `neon/studio`!
- **Branch:** `neon/studio`
- **Plan:** `docs/plans/woodland-bushes-and-plants.md`
- **Generator & On-Disk Verifier:** `node tools/woodland_plants.js game` (and `verify`)
- **Automated Verification:** **`PASS (0 errors)`** across **`18` blockstates, `108` `neoforge:composite` (`cutout_mipped`) root models, `854` child parts, `4,873` Minecraft 1.21.1 legal elements, `10` crisp `16×16` item PNGs & models, and `1,435` PNG checks!**

---

## 1. Exported Species & Blockstates (`3` Forms `0..2` × `4` Cardinal Facings)

All 4 dense bushes use the **approved V3 `16 px/block` Raisin-Bush craft** (`1 texel = 1 model pixel`, `~1.83–1.99 b` tall × `~2.73–2.94 b` wide, `450–607` chunk-baked faces = `0.00 ms` FPS cost), sharing Claude's `RaisinBushBlock` pattern (`shape=0..2, facing=north|east|south|west, stage=...` plus `_young`, `_sprout`, and `_guard` blocks):

| # | Block ID | Zone | Foliage Tone | Stages | Faces (Grown) | Ecosystem Role |
|---|---|---|---|---|---|---|
| 1 | `antcolonies:woodland_bush` | Woodland | **Lush Green** | `leafy`, `flowers`, `burned` (+ `young`, `sprout`, `guard`) | `513` | Everyday dense thicket cover; `26` insect `hides`, `13` `climbs`, `50` creamy bee `flower_perches`, `#antcolonies:hare_cover`, burned = 12 termite food → resprouts |
| 2 | `antcolonies:natal_plum` | Woodland | **Deep Forest** | `leafy`, `flowers`, `green`, `ripe`, `ripe_half`, `burned` (+ `young`, `sprout`, `guard`) | `593` | Dense thorny ruby-berry bush; `63` white star bee `flower_perches`, `14` 3D crimson berry `fruit_perches` (`12` bites, `ripe` → `ripe_half` → `leafy`); lightly slows mobs `>0.5b` |
| 3 | `antcolonies:kei_apple` | Woodland | **Savanna Olive** | `leafy`, `flowers`, `green`, `ripe`, `ripe_half`, `burned` (+ `young`, `sprout`, `guard`) | `607` | Tall golden fruit shrub; `42` bee `flower_perches`, `12` 3D golden `fruit_perches` + **`6` `fallen` ground fruits** beneath bush for Warthogs, Leopard Tortoises & Sun Beetles |
| 4 | `antcolonies:popcorn_cassia` | Woodland | **Meadow Green** | `leafy`, `buds`, `flowering`, `pods`, `burned` (+ `young`, `sprout`, `guard`) | `450` | Flagship woodland bee bush crowned w/ **9 upright 3D chrome-yellow & jet-black candle spires** (`18` `flower_perches` for Honey Bees & Hawk Moths, `24` insect `hides`) |
| 5 | `antcolonies:blue_nile_lotus` | Pans & Oxbows *(both lands)* | Dark Emerald + Sky-Blue/Gold | `pad`, `bud`, `open` | `4 / 34 / 58` | Floating V-notched pads (`2` `pad_perches` for Dragonflies) + elevated rigid 3D sky-blue & gold star (`1` `flower_perches` for Honey Bees/Sun Beetles); **switch `open` at sunrise ↔ `bud` at dusk!** |
| 6 | `antcolonies:horned_melon` | Woodland Floor | Rough Cucumber Green + Tangerine | `sprout`, `vine`, `flowering`, `unripe`, `ripe` | `8..252` | Low trailing vine (`0.28 b` tall × `2.19 b` wide) w/ `4` yellow bee `flower_perches` and **`3` chunky 3D spiky melons** (`fruit_perches` for Warthogs, Impala, Tortoises & Elephants) |

---

## 2. Exported Berry, Fruit & Seed Drop Items (`10` `16×16` PNGs + `models/item/*.json`)

All icons live in `assets/antcolonies/textures/item/<id>.png` with matching `minecraft:item/generated` models in `assets/antcolonies/models/item/<id>.json`:

- **Edible Berries & Fruits:**
  - `antcolonies:natal_plum` — Glossy ruby-crimson twin plums on dark emerald leaves (right-click harvest from `natal_plum` `ripe`/`ripe_half`; suggested `2` hunger, fast eat, small chance to drop `natal_plum_seeds` or craft seeds).
  - `antcolonies:kei_apple` — Plump golden-yellow velvety apricot fruit (right-click harvest from `kei_apple` `ripe`/`ripe_half`; suggested `3` hunger, tart golden fruit).
  - `antcolonies:horned_melon` — Chunky bright tangerine-orange spiky Kiwano (right-click harvest from `horned_melon` `ripe`, drops `2–3` melons and resets to `vine`).
  - `antcolonies:horned_melon_slice` — Sliced orange spiky wedge revealing glowing neon lime-green jelly (craft 1 `horned_melon` → `3–4` slices + `horned_melon_seeds`; suggested `2` hunger, fast eat).
- **Planting Seeds & Rhizomes (drop on breaking plant / crafting from fruit):**
  - `antcolonies:natal_plum_seeds` — Plants `natal_plum_sprout` on `#minecraft:dirt`.
  - `antcolonies:kei_apple_seeds` — Plants `kei_apple_sprout` on `#minecraft:dirt`.
  - `antcolonies:horned_melon_seeds` — Plants `horned_melon` (`stage=sprout`) on `#minecraft:dirt`.
  - `antcolonies:woodland_bush_seeds` — Plants `woodland_bush_sprout` on `#minecraft:dirt`.
  - `antcolonies:popcorn_cassia_seeds` — Plants `popcorn_cassia_sprout` on `#minecraft:dirt`.
  - `antcolonies:blue_nile_lotus_rhizome` — Plants `blue_nile_lotus` (`stage=pad`) on still water surface in pans/oxbows.

---

## 3. Spatial Data Schemas & Worldgen Guidance (`data/antcolonies/<species>/`)

Every form exports `grown_<0..2>.json` (and `young_<0..2>.json` / `sprout_<0..2>.json` for bushes) in model-centered pixels `(x, y, z)` around `(0, 0, 0)` (turn by blockstate `facing` clockwise `0/90/180/270°` exactly like `RaisinBushShape` & `LilyShape`):
- `outlines`: per-stage `[x0, y0, z0, x1, y1, z1]` selection box bounds.
- `guards`: occupied neighbor block offsets `[dx, dy, dz]` (excluding `[0, 0, 0]`) for `_guard` blocks.
- `climbs`: ground-to-twig polyline paths for `pinnedRoot` **Armored Ground Crickets** & **Picasso Shield Bugs**.
- `hides`: shady interior branch roost coordinates for daytime insect shelter.
- `flower_perches`: per-stage 3D bloom landing targets for **East African Honey Bees** (`flower_forage`), **Sun Beetles**, & **Death's-Head Hawk Moths**.
- `fruit_perches` & `fallen`: per-stage 3D berry/melon bite positions for **Sun Beetles**, **Crickets**, **Shield Bugs**, **Impala**, **Warthogs**, & **Leopard Tortoises**.
- `pad_perches` (`blue_nile_lotus`): floating emerald pad tops for **Dragonflies**.

### Worldgen & Sway Notes (User Approved 2026-12-07)
- **Woodland Thicket Clumps (Step 1 Woodland, `docs/plans/dry-savanna.md`):** Alternate between **open grassy glades** and **big dense clumps of `3–6` touching/overlapping bushes** (mixing `woodland_bush` ~50%, `natal_plum` ~20%, `kei_apple` ~15%, `popcorn_cassia` ~15%), denser around termite mounds (`14–20 b` ring) and umbrella thorn crown edges; mark all 4 bushes + `horned_melon` as **Woodland** (`TreeLands` / dryness gate) so they stay out of deep Dry Savanna later.
- **Blue Nile Lotus:** Spawn small clusters of `2–5` on calm water in **savanna pans and floodplain oxbows** (works in both Woodland and Dryland pans).
- **Horned Melon:** Small patches of `1–2` vines in sunny woodland clearings & pan approaches.
- **Optional Sway:** Compatible with the `LilySway` wake-on-touch damped spring + subtle `<= 16 b` ambient breeze spec in `docs/handoff/savanna_lilies.md`.
