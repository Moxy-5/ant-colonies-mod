# Red-Earth Thornveld Extras — Pass 1: Plants & Storytelling Props (`antcolonies:red_thornveld`)

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-14
- **Status:** **Pass 1 Approved & Exported** (`red_thornveld_extras_pass1_studio.html` saved in `references/red_thornveld/`); **Pass 2 (Living Ambience: Copper Mopane Leaf Fall, Canopy Motes, Post-Rain Steam & Audio Spec)** follows next.
- **Exporter & Verifier:** `node tools/red_thornveld_extras_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`39` block PNGs, `4` item PNGs, `359` block models [`735` MC 1.21.1 legal elements], `9` item models, `6` blockstates, `4` metadata JSONs).

---

## Exported Pass 1 Additions (5 Clean Assets — Option A Warm Kalahari Jewel)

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

*(Explicitly Parked by User for Dedicated Future Passes: Antlion Funnel Pits [ant/termite hazard + lacewings], Sociable & Masked Weaver Nests [w/ weaver birds], Starfish Succulent [Stapelia + fly clouds], and Lightning-Scarred Charred/Ash Bark [cut — too silvery/noisy].)*
