# Woodland Bushes & Pans Plants Pack — Master Plan

**Created:** 2026-12-07 (Neon Studio + User planning session)
**Branch:** `neon/studio` (block models, textures, item icons, perches/climbing lines) → handoff to Claude for Java blocks, worldgen & AI hooks.
**Aligns with:** `docs/plans/dry-savanna.md` (Step 1: Woodland first — every woodland plant marked `Woodland` from day one), `docs/plans/raisin-bush.md` (proven `16 px/block` composite spray-and-stem bush architecture, `0.00 ms/frame`), `docs/plans/east-african-honey-bees.md` (`flower_forage` bee perches), and `docs/handoff/savanna_lilies.md` (`LilySway` wake-on-touch spring sway).

---

## 1. Approved Bush Craft Standard (User Approved 2026-12-07, V3)

After testing miniature-tree silhouettes (V1) and 32px core-and-billow spheres (V2), the user approved **V3: Bigger, Denser 16px Raisin-Bush Craft**:
- **Authentic `1 texel = 1 model pixel` (`16 px = 1 block`):** Every leaf is a crisp 16px Minecraft pixel-art leaf stamped along branching 1px woody twigs — blending seamlessly with vanilla blocks, Acacia V2, and Raisin Bush.
- **Big & Dense Player-Sized Footprint:** **`~1.92–2.00` blocks tall × `~2.80–2.95` blocks wide** (right up to the `3×2×3` Minecraft composite limit, reaching past Steve's head height).
- **13 Branching Stems + ~78–82 Full Sprays:** `6` low ground-hugging outer stems (foliage starting low near `y = 2–4 px`) + `4` darker shaded inner-mid filler stems (`depth = 0.74` for dense shadow depth, zero cube blobs) + `3` tall overarching crown stems (`depth = 1.05` sunlit dome).
- **Zero-Lag Budget:** **`~510–620` chunk-baked faces** per full grown bush (at or below Raisin Bush's already-measured `617` faces at `0.00 ms` FPS delta).
- **Natural Layered Thicket Clumps (User Vision, 2026-12-07):** Woodlands alternate between **open grassy glades** and **big dense clumps of 3–6 overlapping bushes** (mixing everyday green bushes with fruit/flowering bushes). Each bush species gets its own subtle foliage green so overlapping bushes read richly against one another instead of looking copy-pasted.

---

## 2. The 6-Plant Woodland & Pans Roster

### Group A — Dense Woodland Bushes *(Woodland band, 3×2×3 composite, `climbing_lines` + `interior_hides` + `flower/fruit` perches)*

1. **Dense Woodland Bush (`antcolonies:woodland_bush`) — Everyday Non-Fruit Cover & Bee Bush**
   - **Foliage Tone:** **Lush Green** (`#2a5420 → #74b04b`).
   - **Stages:** `leafy`, `flowers` (creamy-gold bee blossoms), `burned` (charred sticks — 12 termite food pieces → resprouts as `young`), plus `young` & `sprout`.
   - **Ecosystem:** Backbone of dense woodland thicket clumps; primary daytime shelter for **Armored Ground Crickets, Picasso Shield Bugs, Savanna Locusts & Sun Beetles** (`26` interior hides + `13` climbing lines); **Scrub Hares** hide under the skirt (`#antcolonies:hare_cover`); **Honey Bees** visit `flowers`; **Impala & Kudu** browse leaves.

2. **Natal Plum / Crimson Berry Bush (`antcolonies:natal_plum`) — Dense Crimson Berry Bush**
   - **Foliage Tone:** **Deep Forest** (`#193e22 → #519457`) — makes snow-white stars and ruby plums pop!
   - **Stages:** `leafy`, `flowers` (crisp white 5-point star blossoms for **Honey Bees**), `green` (unripe berries), `ripe` (`12` bites, glossy ruby-crimson berries painted at leaf joints + `14` 3D berry boxes), `ripe_half` (`6..1` bites left), `burned`, plus `young` & `sprout`.
   - **Ecosystem:** Right-click harvest **Natal Plums** (`2` hunger, fast snack); thorny shrub lightly slows/pricks mobs >0.5b pushing through while hares & insects slip inside; **Impala, Warthogs, Sun Beetles, Crickets & Shield Bugs** feed on fruit & blossoms.

3. **Golden Kei Apple (`antcolonies:kei_apple`) — Dense Golden Fruit Bush**
   - **Foliage Tone:** **Savanna Olive** (`#3f5722 → #8eb04e`) — makes glowing golden-yellow fruit pop!
   - **Stages:** `leafy`, `flowers` (creamy blossoms for **Honey Bees**), `green`, `ripe` (`12` bites, `12` plump 3D golden apricot berries + **`6` fallen golden fruits on the grass below**), `ripe_half`, `burned`, plus `young` & `sprout`.
   - **Ecosystem:** Right-click harvest **Kei Apples** (`3` hunger, tart golden fruit); fallen fruit beneath the bush draws **Warthogs, Leopard Tortoises & Sun Beetles**; tall `~1.98 b` crown ideal for **Impala & Kudu** browsing.

4. **Popcorn Cassia (`antcolonies:popcorn_cassia`) — Flagship Woodland Bee Bush**
   - **Foliage Tone:** **Vibrant Meadow Green** (`#2c5922 → #7bb344`) with feathery compound-leaf 16px sprays.
   - **Signature Silhouette:** Built on the same dense 16px bush base (`~1.55 b` leafy dome), crowned by **`7–9` rigid upright 3D candle spires** (`~1.98 b` total height) — glowing **buttery chrome-yellow open petals** at the bottom transitioning abruptly to **velvety jet-black bud tips** at the top!
   - **Stages:** `leafy`, `buds` (black-tipped spikes emerging), `flowering` (full yellow-and-black bee candles, `18+` `flower_perches`!), `pods` (flat dark-brown hanging legume pods), `burned`, plus `young` & `sprout`.
   - **Ecosystem:** Top woodland nectar & pollen beacon for **East African Honey Bees** (`flower_forage` w/ golden pollen puffs) & **Death's-Head Hawk Moths**; dense insect shelter underneath.

### Group B — Pan Water & Woodland Floor Accents *(Contrasting silhouettes — floating pan flower + low ground vine!)*

5. **Blue Nile Lotus (`antcolonies:blue_nile_lotus`) — Pan & Oxbow Flagship Bee Flower**
   - **Habitat:** Floating on calm water in **savanna pans, floodplain oxbows, and slow river lagoons** (works in both Woodland and Dryland pans!).
   - **Look (`~160–230` faces, crisp 16px craft):** `1–2` round glossy dark-emerald **V-notched floating lily pads** (`12–14 px` wide with subtle purplish-brown age flecks) beside a sturdy upright green stalk lifting a **symmetrical 3D 8-petal sharply-pointed sky-blue / lavender-blue star flower** (`4–6 px` above the water!) cradling a glowing **sun-gold stamen crown**.
   - **Stages:** `pad` (leaves only), `bud` (tight closed blue-tipped cone — also used at **dusk/night**!), `open` (full sun-open star with golden bee landing bowl at sunrise → late afternoon!).
   - **Ecosystem:** **East African Honey Bees** & **Sun Beetles** skim over water to land directly on the golden stamen `flower_perches`; **Dragonflies** perch on the notched pads; **Bullfrogs** lurk beneath; living day/night clock!

6. **African Horned Melon / Kiwano Vine (`antcolonies:horned_melon`) — Woodland Floor Edible Fruit Vine *(Neon's pick for Slot #6)***
   - **Habitat:** Sunny woodland clearings, pan approaches & warm sandy woodland margins (`0.35–0.45 b` low sprawling ground creeper — contrasts cleanly with our `2.0 b` bushes!).
   - **Look (`~180–260` faces, crisp 16px craft):** Sprawling ground runners with lobed 16px cucumber leaves, curly tendrils, dainty **bright-yellow bee blossoms**, and **`2–3` chunky 3D spiky horned melons** resting on the grass (mottled green when unripe → **vibrant glowing tangerine-orange studded with sculpted 3D blunt spikes** when ripe!).
   - **Stages:** `sprout`, `vine` (leafy runners), `flowering` (yellow bee flowers), `unripe` (mottled green spiky melons), `ripe` (`2–3` bright orange spiky Kiwanos, right-click harvestable!).
   - **Ecosystem:** Harvested **Horned Melons** slice/eat with **electric neon-lime jelly** item art (`3` hunger + refreshing hydration flavor); **Warthogs, Impala, Leopard Tortoises, Elephants & Sun Beetles** seek out ripe ground melons; **Honey Bees** visit yellow flowers.

*(Parked for Pans/Dryland Phase 2: Stylized **African Sundew** on wet pan mud, plus Dryland batch: Torch Aloe, Sickle Bush, Balloon Milkweed, Devil's Claw, Candelabra Euphorbia, Giant Starfish Cactus.)*

---

## 3. Shared Ecosystem & Technical Contract (Neon → Claude)

1. **Minecraft 1.21.1 Legality:** Every model verified (`elements` inside `[-16, 32]`, rotations strictly in `{-45, -22.5, 0, 22.5, 45}`, `neoforge:composite` Y-rotations quantized cleanly, power-of-16 `cutout_mipped` PNG sheets, `0` errors).
2. **Spatial Data JSONs (`data/antcolonies/<plant>/`):**
   - Bushes (`woodland_bush`, `natal_plum`, `kei_apple`, `popcorn_cassia`): `outlines`, `climbs` (ground-to-twig paths for `pinnedRoot` Crickets & Shield Bugs), `hides` (shady interior daytime roosts), `flower_perches` (Honey Bees / Hawk Moths), `fruit_perches` + `fallen` (Sun Beetles / Impala / Warthogs / Tortoises).
   - `blue_nile_lotus`: `outlines`, `flower_perches` (elevated golden stamen bowl), `pad_perches` (Dragonfly rest spots).
   - `horned_melon`: `outlines`, `flower_perches` (yellow vine blooms), `fruit_perches` (ground melon nibble points).
3. **Worldgen Clump Rule (Woodland Step 1):** Dense Woodland Bushes spawn in **patchy thicket clumps** (`3–6` touching/overlapping bushes, mixing Everyday Bush + Natal Plum / Kei Apple / Popcorn Cassia) separated by open grassy glades — denser around termite mounds (`14–20 b` ring) and umbrella thorn crown edges, never blocking rivers or mud!
4. **Client Sway (`LilySway` compatible):** Ground-anchored gentle breeze within `16 b` + wake-on-touch spring rustle shedding 2–4 leaf/petal particles when brushed by players or wildlife.
