# Deadwood Flats — Flora, Alkali Pan Treasures & Slender Hollow Silver Logs

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-14
- **Status:** **Approved by user** across live 3D studio passes (`deadwood_flats_flora_treasures_studio.html` v2 — Option A palettes locked across all 6 additions, `78/78` models SAT 3D zero-clip verified).
- **Exporter & Verifier:** `node tools/deadwood_flats_flora_export.js game` / `verify` (`VERIFY PASS: 0 errors` — `31` block PNGs, `6` item PNGs, `268` MC 1.21.1 legal models, `7` blockstates, `13` item models, `5` data metadata JSONs, `1` worldgen spec).

---

## 1. Exported Blocks & Items (`savanna/src/main/resources/`)

### A. 3 Signature Deadwood Flats Plants (`PLANT-MAKER-ENGINE` `neoforge:composite`, `cutout_mipped`)
1. **Carrion Starfish Flower (`antcolonies:carrion_starfish` — *Stapelia gigantea*, Option A · Classic Zebra Ivory & Burgundy):**
   - **Properties:** `stage=sprout|young|stems|bud|flowering|pods`, `form=0..4` (`form=4` **Flush Cardinal Wall-Hugger** facing `east` default), `facing=north|east|south|west`.
   - **Visual:** Offset 4-ribbed olive-bronze toothed succulent stem crescent linked by a grounded creeping runner to a seamless 3-segment **5-pointed (`72°`) zebra-striped ivory & burgundy starfish bloom** (or 4-tier swollen lantern bud / twin V-horn seed pods).
   - **Gameplay & Placement (`data/antcolonies/carrion_starfish/metadata.json`):** Place tucked against **Bushveld Tuff boulders**, **Slender Hollow Silver Logs**, and bone sites (snap to `form=4` Wall-Hugger when adjacent to a solid block). Naturally attracts **`antcolonies:fly_cloud`** swarms while `stage=flowering` (`carrion_perches`). Low woody shudder sway (`max_tilt_deg: 10.0`).
   - **Item:** `carrion_starfish_seeds` (`16×16` silk-parachute striped seed icon).

2. **Crimson Alkali Samphire (`antcolonies:alkali_samphire` — *Salicornia / Suaeda*, Option A · Etosha Sage-to-Ruby):**
   - **Properties:** `stage=sprout|young|sage|blushed|crimson`, `form=0..3` (`form=3` **Flush Cardinal Wall-Hugger**), `facing=north|east|south|west`.
   - **Visual:** Flush-pivoted jointed beaded succulent cushions with non-overlapping opposite candelabra side-beads and pale base salt-rime crystal pebbles, grading from dusty sea-sage to glowing coral-amber & ruby-crimson tips.
   - **Gameplay & Placement (`data/antcolonies/alkali_samphire/metadata.json`):** Place strictly in broken natural rings edging **`alkali_pan_clay`** dried seasonal pan saucers & adjacent `hardpan_cracked` margins (never across the open flats). Harvestable for **`alkali_samphire_sprig`**.

3. **Desert Balloon Milkweed (`antcolonies:balloon_milkweed` — *Gomphocarpus fruticosus*, Option A · Luminous Chartreuse & Silver-Sage):**
   - **Properties:** `stage=sprout|young|leafy|flowering|pods|burst`, `form=0..3` (`form=3` **Flush Cardinal Wall-Hugger**), `facing=north|east|south|west`.
   - **Visual:** Slender dusty-silver stems with narrow lance leaves below the crown, pale cream-and-lilac starlet umbels (`flowering`), sculpted **5-tier spiky inflated chartreuse balloon pods** (`pods`), and split-open dry papery husks cradling **3D billowing silvery wind-silk clouds & seeds** (`burst`).
   - **Gameplay & Placement (`data/antcolonies/balloon_milkweed/metadata.json`):** Sparse singles/pairs in gravelly hardpan creases. Include in `#antcolonies:nectar_flowers` when `stage=flowering`; harvesting `burst` drops **`milkweed_silk`** (string/feather craft substitute) & **`balloon_milkweed_seeds`**. Soft herb sway (`max_tilt_deg: 24.0`, optional drifting silk wisp particles).

### B. 2 Alkali Pan Treasures / Interesting Things
4. **Alkali Salt Lick (`antcolonies:alkali_salt_lick`) & Curled Mud-Crust Plates (`antcolonies:mud_crust_plates`) — Option A · Warm Rose-Cream Halite:**
   - **`alkali_salt_lick` (`stage=fresh|licked|worn`, `facing`):** Strictly partitioned tiered crystalline salt benches with stacked cubic halite crystals, grounded salt chips, and a smooth concave rose-pink tongue-worn mineral basin. Place `1–2` inside dried alkali pan floors. Draws Cape Buffalo, Elephants & Impalas (`data/antcolonies/alkali_salt_lick/metadata.json`), wearing `fresh → licked → worn`; mining drops **`pan_salt_chunk`**.
   - **`mud_crust_plates` (`variant=0..2`, 4-way rotated):** Crisp upturned top-hinged dual-curl dried pan clay flakes with pale white salt-rime rims (`0` ground dips). Scatter lightly across `alkali_pan_clay` & `hardpan_cracked` saucers.

5. **Desert Rose Crystal Rosettes (`antcolonies:desert_rose`) — Option A · Warm Sandstone & Pearl Rose:**
   - **Properties:** `size=bud|cluster|giant` (4-way rotated).
   - **Visual:** Sculpted 3-whorl beveled tabular gypsum crystal rosettes (`-45°`, `-22.5°`, `0°`) anchored on a stepped 2-tier sandstone matrix plinth (`bud 0.4b`, `cluster 0.65b`, `giant 0.95b`).
   - **Gameplay & Placement (`data/antcolonies/desert_rose/metadata.json`):** Rare collectible mineral treasure half-embedded along alkali pan margins and windblown `dust_drift` edges (`50% bud / 38% cluster / 12% giant`). Drops **`desert_rose_crystal`** (Silk Touch for intact decorative block).

### C. 3 Consistent Slender Hollow Silver Log Variations (`antcolonies:silver_hollow_log`)
- **Palette:** **Option A · Warm Savanna Silver-Ash** (calm Mojang-native Pale-Oak/aged-Acacia woodgrain — replaces bare plain white fallen log blocks on Deadwood Flats!).
- **Properties:** `variant=a|b|c`, `segment=0..4`, `facing=north|east|south|west` (default `east` lays segments `0 → 4` along `+X`, `5` blocks long).
- **Consistent Base Geometry:** Clean **`0.78 b` (`12.4 px`)** 8-stave circular hollow tube running end-to-end across all 5 blocks (`8.4 px` open see-through tunnel with warm taupe inner floor):
  - **Variation `a` (`36%`):** Side-Knot Window (seg 2) & Twin Silver Branches (seg 3–4).
  - **Variation `b` (`34%`):** Sunlit Open Top Skylight Split (seg 2), Forked Branch & Scattered Fallen Silver Sticks resting on the hardpan.
  - **Variation `c` (`30%`):** Soft Muted Sage Lichen Crown, 3 Tiny Cream Shelf Mushrooms on the shaded side, Bushveld Tuff Cobbles & Windblown Dust Drift.
- **Worldgen & Ecology Spec (`assets/antcolonies/worldgen/silver_hollow_logs.json`):** Place on flat 5-block stretches of `hardpan_*` / `dust_earth` / `pebble_grit` (avoiding alkali pan floors). Counts as termite deadwood forage (`~16` pieces/segment), Matabele ant nest shelter, and future daytime cool-shade shelter for Deadwood Flats arthropods (Armored Ground Crickets, Rhinoceros Beetles, Tarantulas, and upcoming log-dwelling insects!).
