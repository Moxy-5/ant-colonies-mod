# Red-Earth Thornveld Extras — Pass 1 (Plants & Props) + Pass 2 (Living Ambience)

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-14
- **Status:** **BOTH PASSES APPROVED & EXPORTED!** Approved studio pages saved directly in `references/red_thornveld/` (`red_thornveld_extras_pass1_studio.html` & `red_thornveld_ambience_pass2_studio.html`).
- **Exporter & Verifier:** `node tools/red_thornveld_extras_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`39` block PNGs, `4` item PNGs, `9` particle PNGs, `359` block models [`735` MC 1.21.1 legal elements], `9` item models, `3` particle JSONs, `6` blockstates, `5` data specs/metadata JSONs).

---

## Pass 1 — Plants & Storytelling Props (5 Clean Assets · Option A Warm Kalahari Jewel)

1. **African Flame Lily V2 (`antcolonies:flame_lily` — *Gloriosa superba*):**
   - `PLANT-MAKER-ENGINE` `neoforge:composite` (`6°`-quantized Y-transforms, `32×32` edge-bled petals/leaves/buds, 100% legal `±22.5°/±45°` tilts): **2-segment ruffled reflexed crimson-gold flame petals**, **6 wide chandelier stamens w/ anthers**, arched gooseneck pedicels, and **sculpted 3D tendril-curled lance leaves**.
   - Lifecycle: `sprout`, `young` (both strictly inside 1 block, zero guards needed), plus `form=climber|clump|wall` × `stage=leafy|buds|bloom|pods` × `facing=north|east|south|west`.
   - Item: `flame_lily_tuber` (`16×16`) + `data/antcolonies/flame_lily/metadata.json` (`#antcolonies:nectar_flowers`, climbs Black Thorn / Sickle Bush flanks, poisonous to grazers).

2. **African Matchstick Mistletoe V2 (`antcolonies:matchstick_mistletoe` — *Tapinanthus*):**
   - `neoforge:composite` **3D radiating woody shoots + `32×32` glossy emerald oval leaves**, **5-tube glowing vermilion-gold matchstick umbels**, and **clustered glossy ruby berries**.
   - Mounts: `mount=hanging` (underside of Mopane & Camel Thorn boughs/leaves) and `mount=side` (`facing=north|east|south|west` hugging trunk sides) × `stage=leafy|bloom|berries`.
   - Metadata: `data/antcolonies/matchstick_mistletoe/metadata.json` (`#antcolonies:nectar_flowers`).

3. **Natal Rose-Plume Grass (`antcolonies:rose_plume_grass`, `antcolonies:tall_rose_plume_grass` — *Melinis repens*):**
   - Row-Free 4-Plane Star (`±45°`, `±22.5°`, identical 8-quad cost to `dry_grass`).
   - `3` short variants (`variant=0..2`) + `2` tall 2-block variants (`half=lower|upper`, `variant=0..1`) × `3` seasons (`stage=fresh|drying|bleached`: wine-rose → dusty-pink → silver-blush).
   - Metadata: `data/antcolonies/rose_plume_grass/metadata.json` (sunny trail rims & thicket edges, never blocking `4+ b` game lanes).

4. **Kalahari Desert Truffle (`antcolonies:kalahari_truffle_blister` — *Kalaharituber pfeilii* / *N'abba*):**
   - `3` natural stages (`stage=blister|peeking|exposed`): subtle cracked terracotta soil dome → small sandy crown peeking through → chamfered organic pair of lumpy Kalahari truffles using dedicated 100% opaque `kalahari_truffle_skin.png`.
   - **3 Recipe-Ready `16×16` Food Items:** `kalahari_truffle`, `roasted_kalahari_truffle`, and `sliced_kalahari_truffle`.
   - Metadata: `data/antcolonies/kalahari_truffle/metadata.json` (spawns rarely near Mopane & Tsamma Melon, boosted post-rain; future warthog/honey badger rooting target).

5. **Tsavo Red-Clay Rubbed Mopane Bark (`antcolonies:mopane_log_rubbed`):**
   - Seamless 2-block vertical fade (`part=bottom` polished terracotta clay coat + `part=top` wavy shoulder-height clay rub fading smoothly into vanilla `#60544B` `mopane_bark`, reusing existing `mopane_log_top` on ends).
   - Place on the bottom 2 trunk blocks of Mopane trees standing immediately beside Tsavo Red-Dust Bath Hollows.

---

## Pass 2 — Living Ambience & Soundscape (Option A · Cozy Bushveld Drift)

- **Canonical Spec:** `data/antcolonies/red_thornveld/ambience_spec.json` (exact motion & audio rules; zero server tick cost, rendered in one sorted client batch inside `DustClouds`, synced to `DrylandsWind.gust`, fading cleanly at `28 b`, honoring Minecraft Particles `Decreased`/`Minimal`).
- **Exported `16×16` Particle Textures (`textures/particle/`) & JSONs (`particles/`):**
  1. **Copper/Ochre/Olive Mopane Leaf Fall (`antcolonies:mopane_falling_leaf`):** `mopane_leaf_copper_{0,1}.png`, `mopane_leaf_ochre_{0,1}.png`, `mopane_leaf_olive_0.png` — paired butterfly-wing Mopane leaves detaching from `mopane_leaves` (`55%` copper / `35%` ochre / `10%` olive), gliding down at `0.42–0.76 b/s` with pendulum-spiral rock (`2.2–3.6 Hz`, `0.35–0.70 b` sway), surging in wind gusts (`~18` calm → `~42` gust, cap `48`), and settling softly onto `mopane_leaf_litter` for `2.2 s` before fading. Pauses in rain.
  2. **Golden-Hour Canopy Sun Motes (`antcolonies:mopane_sun_mote`):** `mopane_sun_mote_{0,1}.png` — backlit honey-gold & warm terracotta dust motes floating lazily under shaded Mopane canopies during clear daytime (`0..12500`, brightest at golden hour `9500..12500`, cap `46`).
  3. **Post-Rain Red-Clay Steam (`antcolonies:red_earth_steam`):** `red_earth_steam_{0,1}.png` — soft warm ground-mist wisps lifting off sunlit `red_earth` / `red_earth_pebble` / `red_dust_earth` for `~120 s` after rain clears (`rise 0.32–0.58 b/s`, life `2.8–4.6 s`, cap `26`).
  4. **Lane-Hugging Terracotta Dust & Snagged Copper Tumbleweeds:** Reuses existing `drylands_dust_drift` / `drylands_dust_puff` tinted `[0.74, 0.39, 0.24]` (haze `[0.88, 0.59, 0.42]`) along open red game lanes, plus already-exported `tumbleweed_copper.png` snagging/shuddering against `black_thorn` / `sickle_bush` thickets until lifted by gusts.
- **Tactile Footsteps & Soundscape Spec (in `ambience_spec.json`):**
  - Crisp dry-leaf crunch footsteps on `mopane_leaf_litter` & `thornveld_twigs`, soft powdery thud (+ tiny terracotta puff) on `red_dust_earth`/`red_dust_drift`, gritty crunch on `red_earth_pebble`.
  - Midday Mopane cicada chorus in clear sun (silent in rain/dusk → dry crickets & distant Fiery-Necked Nightjar at twilight) + papery Mopane butterfly-leaf canopy rustle synced to `DrylandsWind.gust`.

*(Explicitly Parked by User for Dedicated Future Passes: Antlion Funnel Pits [ant/termite hazard + lacewings], Sociable & Masked Weaver Nests [w/ weaver birds], Starfish Succulent [Stapelia + fly clouds], and Lightning-Scarred Charred/Ash Bark [cut — too silvery/noisy].)*
