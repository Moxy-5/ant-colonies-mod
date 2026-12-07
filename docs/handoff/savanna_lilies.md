# Savanna Lilies V2.2 — From-Scratch 3D Remake + Physics & Wall-Growth Spec

- **Status:** **Approved by user (2026-12-07)** — Ready for Claude to merge from `neon/studio` and implement Phase 2 Java sway/breeze & wall-aware growth!
- **Branch:** `neon/studio`
- **Generator & Verifier:** `tools/savanna_lilies.py` (`counts`, `game`, `verify`)
- **Validation:** `python tools/savanna_lilies.py verify` → **`70` root composite models, `4,282` Minecraft-legal elements checked, `0` errors** (mirrors every assertion of `LilyModelsTest.java`: blockstate variants, `neoforge:composite`, `cutout_mipped`, power-of-16 sheets, element `[-16, 32]`, angles `{-45, -22.5, 0, 22.5, 45}`, UV `[0, 16]`, guards, outlines, perches, young/sprout/seedling bounds, plus `0` bloom clips, `0` stem cuts, `<= 0.08 px` attachment gaps).

---

## 1. What Changed (Drop-In Asset Replacement — Zero Java Rewrites Needed for Models)

All paths, blockstate properties, stages, form indices (`0..4`), item models, and `data/antcolonies/{impala_lily,river_lily}/*.json` schemas match Claude's existing `ImpalaLilyBlock`, `RiverLilyBlock`, `LilyShape`, and `LilyModelsTest` **100% drop-in**:

### Impala Lily (*Adenium multiflorum* — Lush Desert-Rose Jewel Shrub)
- **Why rebuilt:** User feedback on V1 was that it looked like a pastel sakura blossom tree; our first baobab-caudex pass felt boxy. User approved the **Lush Desert-Rose Jewel Shrub** redesign:
  - **Sleek curving warm olive-walnut stems** (`0.88–1.36 b` tall) rising from a neat, subtle woody root crown (no bulky baobab cube stack, no tall sakura canopy).
  - **Rich glossy dark-emerald 3D spoon-leaf collars** framing every single bloom tip cleanly below the petal plane (creating dramatic contrast against golden savanna grass).
  - **True 3D 5-petal sculpted star-trumpet blooms** (`5` individually angled 3D petals spaced every `72°` via `6°`-quantized `neoforge:composite` Y-parts + tapered crimson-rose 3D trumpet tube + deep velvet burgundy striped throat + crisp snow-white & electric crimson ruffled margins; `12×20` texels per single petal on `80×80` `impala_lily/sheet.png`).
  - **Mathematically zero-clipping (`0` bloom overlaps, `<= 0.05 px` branch attachment gap):** `6–8` open 3D stars per flowering shrub (`240–312` faces in flower — well under `600`).
  - **5 Forms (`0..4`):** `0` Jewel Crown, `1` Twin Bouquet, `2` Low Cushion, `3` Sculpted Arch, `4` **Sun-Leaning / Wall-Hugger** (`facing = 0.0°` cardinal `+X`, **flush back `x_min = -2.16 px`** against a wall at `-8.0 px`!).

### Scarlet River Lily / Crimson Flag (*Hesperantha coccinea*)
- **Why rebuilt:** User feedback on V1 was that flat 2D multi-leaf fan cards and flat red stamps looked "painted on." User approved the **3D sculpted scarlet chalice + individual 3D sword blades** remake:
  - **Individual 3D arching iris sword-leaf blades** (2-segment curving blades fanning out in real 3D space, kept cleanly below the first flowering node).
  - **True 3D 6-petal cupped scarlet chalices** (`6` individually angled petals every `60°`, 3 outer vermilion + 3 inner velvety crimson + glowing golden-amber throat + 3D golden anther/white style stamen burst, on `80×64` `river_lily/sheet.png`).
  - **Physically attached curved green pedicels (`1.35 px` at `67.5°`) → scarlet tubes (`1.15 px` at `45°`):** `<= 0.08 px` attachment gap (zero floating!), **`0` stem-to-petal cuts**, **`0` bloom-to-bloom clips**, `6–10` open blooms in `full` flower (`264–339` faces).
  - **5 Forms (`0..4`):** `0` Fountain, `1` Tall Upright, `2` Spreading, `3` **Bank-Leaning / Wall-Hugger** (`facing = 0.0°` cardinal `+X`, **flush back `x_min = -2.32 px`** against a wall at `-8.0 px`!), `4` Twin Rhizome.

### Ready for Honeybees & Hawkmoths
- Every open bloom exports its exact 3D `flower` throat position, `at` hover approach point, and `face` normal in `data/antcolonies/{impala_lily,river_lily}/grown_<0..4>.json`.
- Because every bloom has mathematically verified petal clearance (`0` clips), our `0.23 b` **East African Honeybee** (`antcolonies:honey_bee`) can fly straight to any `perches[i].flower` point and physically land right on the 3D petals using `flower_forage` with zero clipping into neighboring blooms.

---

## 2. Exported Files on `neon/studio`
- `tools/savanna_lilies.py`
- `savanna/src/main/resources/assets/antcolonies/textures/block/{impala_lily,river_lily}/{sheet,particle}.png`
- `savanna/src/main/resources/assets/antcolonies/textures/item/{impala_lily_seed,river_lily_corm}.png`
- `savanna/src/main/resources/assets/antcolonies/models/item/{impala_lily_seed,river_lily_corm}.json`
- `savanna/src/main/resources/assets/antcolonies/models/block/{impala_lily,river_lily}/` (`70` root composite models + quantized `f0..f4` child parts + `guard.json`)
- `savanna/src/main/resources/assets/antcolonies/blockstates/{impala_lily,river_lily}{,_young,_sprout,_seedling,_guard}.json`
- `savanna/src/main/resources/data/antcolonies/{impala_lily,river_lily}/{grown,young,sprout,seedling}_{0..4}.json`

---

## 3. Phase 2 Gameplay & Client Physics Spec for Claude (User-Approved Plan)

The user explicitly asked for two living-plant behaviors once these models are merged:

### A. Walk-Through Spring Jostle + Subtle Ambient Breeze (`LilySway`, client-side)
- **User pick:** **Wake-on-touch spring jostle + subtle ambient breeze within ~16 blocks of the player** (zero idle FPS cost beyond 16 blocks; static chunk-baked blocks everywhere else!).
- **Walk-through / brush-past physics:**
  - When any entity (player, impala, warthog, buffalo, honeybee landing) enters or brushes a lily's AABB, impart an impulse along the entity's horizontal velocity vector into a lightweight client-only **2nd-order damped spring** (`tiltX`, `tiltZ`, `velX`, `velZ`) anchored firmly at ground `y = 0` (so the base never lifts off dirt/grass while upper stems & blooms flex smoothly together as one cohesive body — zero self-clipping!).
  - **River Lily feel:** Soft, whippy, flexible parting sway (`~22–30°` peak lean, lower stiffness, gentle 3–4 oscillation settle over `~2.2 s`) + puff `1–2` tiny golden pollen / scarlet petal dust motes when disturbed.
  - **Impala Lily feel:** Stiffer, snappy woody-shrub shudder (`~8–14°` peak recoil when brushed, faster damped settle over `~1.3 s`) + shake loose `2–3` fluttering white-and-crimson petal particles when flowering.
- **Ambient breeze (`<= 16 blocks` from camera):**
  - Gentle coherent savanna wind wave (`sin(time * 1.4 + worldX * 0.35 + worldZ * 0.25)`) adding `~2–4°` soft sway on River Lilies and `~1–2°` subtle shiver on Impala Lilies within 16 blocks so nearby riverbanks feel alive without breaking distant chunk batching.

### B. Wall-Aware Growth & Placement (Obstacle Phototropism)
- Whenever a River Lily or Impala Lily spawns in worldgen **OR** grows from `sprout/seedling → young → grown`, inspect its 4 cardinal neighbors (`NORTH, EAST, SOUTH, WEST`) at `pos` and `pos.above()` for solid collision blocks (dirt cliff, stone boulder, acacia/baobab trunk, mound wall):
  - **Solid block on 1 side (wall):** Automatically assign the species' flush-backed **Wall-Hugger Leaning Form** (`shape = 3` for River Lily `Bank-Leaning`, `shape = 4` for Impala Lily `Sun-Leaning`) and set `FACING` so its `+X` (`facing = 0.0°`) leaning crown points **directly AWAY from the solid wall** into open air & sunlight!
    - Because both Form `3` (River, `back_x_min = -2.32 px`) and Form `4` (Impala, `back_x_min = -2.16 px`) have strictly flush backs aligned to cardinal `+X`, rotating by `0°/90°/180°/270°` guarantees **zero wall clipping** on all 4 cardinal walls!
  - **Solid blocks on 2 adjacent sides (corner nook):** Prefer the flush-backed leaning form angled out of the corner along whichever open cardinal side has more air (or toward water for River Lily).
  - **Open ground (0 walls):** Full 5-form random variety (`0..4`; River Lily Form `3` still keeps its existing `RiverLilyBlock.facingToward()` water-leaning behavior!).
