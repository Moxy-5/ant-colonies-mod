# Plant Maker Engine & Workshop Playbook

**Standard workflow for all future flowers, shrubs, grasses, succulents, and wetland plants in the Ant & Termite Colonies Mod** (approved by user 2026-12-07).

Plants are fundamentally different from animals: they use static-baked Minecraft `neoforge:composite` block models (not GeckoLib entity rigs), lifecycle stages instead of animation clips, pollinator/grazer perches instead of hitboxes/gaits, and shared client-side sway/breeze physics + wall-aware growth instead of pathfinding.

---

## 1. Shared Engine Architecture (Built Once by Claude, Data-Driven Per Plant)

Every new plant plugs into two shared systems in Java with **zero new per-plant physics code**:

### A. `PlantSwayEngine` (Client-Side Sway, Breeze & Shed Particles)
- **Beyond ~16 blocks from the camera:** 100% static chunk-baked block geometry (`0.00 ms` frame cost, even with hundreds of plants across a biome).
- **Within ~16 blocks:** Subtle coherent savanna wind wave (`sin(time * freq + worldX * 0.35 + worldZ * 0.25)`) adding gentle ambient life.
- **Wake-on-touch jostle:** When any entity (player, animal, or landing bee/moth) enters or brushes a plant's bounds, impart an impulse along its horizontal velocity into a lightweight client-only **2nd-order damped spring** (`tiltX`, `tiltZ`, `velX`, `velZ`) anchored firmly at ground `y = 0`. The whole plant flexes cohesively in lockstep (zero petal self-clipping!) and shakes loose optional petal/pollen particles.
- **Data-driven `physics` profile** (exported inside `data/antcolonies/<plant>/grown_*.json` or plant metadata):
  ```json
  "physics": {
    "family": "soft_herb | woody_shrub | groundcover | tall_stalk",
    "max_tilt_deg": 26.0,
    "stiffness": 18.0,
    "damping": 0.84,
    "breeze_deg": 3.0,
    "shed_particle": "scarlet_pollen"
  }
  ```

### B. `WallAwareGrowth` (Obstacle Phototropism)
- On worldgen placement and when growing from `sprout/seedling → young → grown`, inspect the 4 cardinal neighbors (`NORTH, EAST, SOUTH, WEST`) at `pos` and `pos.above()` for solid collision blocks (cliffs, boulders, tree trunks, termite mounds, player walls).
- **1 solid wall:** Automatically pick the plant's dedicated **Flush Wall-Hugger Form** (`facing = 0.0°` cardinal `+X`, back strictly `>= -7.5 px`) rotated so its flat back hugs the wall and its foliage/blooms arch cleanly **away from the wall into open air**.
- **2 adjacent walls (corner nook):** Prefer the Wall-Hugger form angled along the most open cardinal direction (or toward water for riparian plants).
- **Open ground (0 walls):** Full 5-form random variety (`0..4`).

---

## 2. Plant Families & Default Physics Profiles

| Family | Examples | Collision | Jostle Feel | Breeze | Particles |
| --- | --- | --- | --- | --- | --- |
| **Soft Herb / Flower** | Scarlet River Lily, orchids, sedges | Walk-through | Whippy `24–30°` parting sway (`~2.2 s`) | `2.5–4.0°` | Pollen motes / tiny petals |
| **Woody Jewel Shrub** | Impala Lily, flowering bushes | Solid center trunk, soft crown | Snappy `10–14°` woody shudder (`~1.3 s`) | `1.0–2.0°` | 2–3 fluttering petals |
| **Groundcover / Pad** | Creeping wildflowers, water lilies | Walk-through / surface | Gentle foot-press bounce or ripple | `0.5–1.0°` | Subtle dust / water drop |
| **Tall Stalk / Succulent** | Candelabra aloe, tall savanna lilies | Solid lower stalk | Stiff base, flexible upper bloom nod | `1.0–2.5°` | Pollen / nectar glint |

---

## 3. The 5-Stage Plant Workshop Pipeline

### Stage 0 — Plant Brief & "Pop Check"
From 2–3 real reference photos, lock five decisions before writing code:
1. **Family & Physics Feel** (table above).
2. **Savanna Contrast Rule** (*fun & gorgeous first, inspired by real life*): Choose colors and dark foliage framing so the plant reads vividly against golden savanna grass or river water at **12+ blocks distance** (never muddy under `cutout_mipped` mipmaps).
3. **Lifecycle Stages:** e.g. `sprout/seedling → young → leafy → buds → flowering → pods/seed`.
4. **5 Growth Forms (`0–4`):** 4 distinct natural silhouettes + **1 dedicated Flush Cardinal Wall-Hugger Form** (`facing = 0.0°` `+X`).
5. **Ecosystem Role:** Pollinator perches (`#antcolonies:nectar_flowers` for honeybees, hawkmoths, sun beetles), grazer food, or poisonous.

### Stage 1 — Hero Bloom & Texture Atlas (Live 3D Macro Check)
- **No flat sticker blooms or painted-on multi-leaf grass cards.**
- Build the single hero bloom/frond first in **true 3D** using `neoforge:composite` (`6°`-quantized Y-part buckets divide `72°` 5-petal pentagons and `60°` 6-petal hexagons cleanly!) + legal Minecraft single-axis element tilts (`{-45, -22.5, 0, 22.5, 45}`).
- Paint each individual petal/leaf in its own dedicated supersampled region (`>= 10×16` texels per petal) on a power-of-16 RGBA atlas (`4`-texel grid padding + RGB edge-bleed into transparent neighbors so mipmaps never create dark halos or color bleed).
- Present in a **Live 3D Sidebar Studio HTML artifact** (`<plant>_studio.html`): spin 360° in **Macro Close-Up** + check **12-Block Mipmap Distance** before building full shrubs.

### Stage 2 — All 5 Forms, Stages & Automated Zero-Clip Gate
Grow all 5 forms × all lifecycle stages + `young` + `sprout/seedling`, and pass the **Automated Plant Gate** (`python tools/<plant>.py verify`) before showing the user:
- **`0` bloom-to-bloom overlaps** (strict 3D sphere clearance between every pair of blooms).
- **`0` stem-to-petal or leaf-to-bloom cuts** (use attached curved pedicels so stems never slice through back petals; keep lower leaves below the flowering zone).
- **`<= 0.10 px` max attachment gap** (every bloom, bud, pod, and pedicel physically anchored — zero floating parts).
- **Flush Wall-Hugger clearance:** Wall-Hugger form locked to `facing = 0.0°` with `back_x_min >= -7.5 px` (zero poking into a wall at `-8.0 px`).
- **100% Minecraft Legal (`PlantModelsTest` / `LilyModelsTest` mirror):**
  - Element `from`/`to` in `[-16, 32]`, rotations in `{-45, -22.5, 0, 22.5, 45}`, UVs in `[0, 16]`.
  - `neoforge:composite`, `minecraft:cutout_mipped`, power-of-16 PNG sheets.
  - `young`/`sprout`/`seedling` outlines strictly inside `[0..1, 0..1.125, 0..1]` (no guards needed).
  - Every open bloom's `flower` cell is either `(0, 0, 0)` or listed in `guards`, and every perch (`flower` & `at`) lies within `outline.inflate(0.3)`.
  - Within face budget (soft herbs `<= ~340` faces; solitary hero shrubs `<= ~600` faces).

Present all 5 forms, stages, Steve/Bee scale, and a multi-plant patch in the **Live 3D Sidebar Studio** → **User OK**.

### Stage 3 — Game Export & Handoff (Neon on `neon/studio`)
- Run `python tools/<plant>.py game` and `python tools/<plant>.py verify` (`0` errors).
- Export all assets into `savanna/src/main/resources/` (`textures/block/<plant>/`, `textures/item/`, `models/block/<plant>/`, `models/item/`, `blockstates/`, and `data/antcolonies/<plant>/*.json`).
- Write a concise handoff card in `docs/handoff/<plant>.md` + add under `"Ready for Claude (from Neon)"` in `docs/HANDOFF.md`.
- Commit and push on `neon/studio`.

### Stage 4 — Shared Engine Wiring & In-Game Verification (Claude)
- Merge `neon/studio` and run `./gradlew test` (`LilyModelsTest` / `PlantModelsTest`).
- Wire the plant block into `PlantSwayEngine`, `WallAwareGrowth`, `#antcolonies:nectar_flowers` (if pollinated), worldgen, and any special mechanics.
- Verify in-game: walk-through jostle, ~16b breeze, wall-hugging growth next to cliffs/trunks, 12b mipmap readability, and bee/moth perch landings.

---

## Reference Implementation
- **Generator & Verifier:** `tools/savanna_lilies.py` (`counts`, `game`, `verify`)
- **First Reference Pair:** Impala Lily (`antcolonies:impala_lily`) & Scarlet River Lily (`antcolonies:river_lily`) — `docs/handoff/savanna_lilies.md`
