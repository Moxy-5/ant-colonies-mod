# Handoff Card: Savanna Dragonfly (`antcolonies:dragonfly`)

- **Status:** User-Approved & Offline Verified (`0/11` clips, `0/17` switches flagged, `body_plan.py check` 45/45 OK) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Batch:** Prey Batch 2 (#1 of 4)
- **Ecosystem Role:** Solo aerial predator and aquatic insect over savanna pans, oxbows, and riverbanks — hovers, darts after flies/midges, glides in sunny thermals, perches on reeds/grass stems, strikes the midday `sun_obelisk` heat stance, and dips its abdomen over water (`tail_dip`). Feeds bullfrogs, foam-nest tree frogs, mantises, chameleons, bee-eaters, and tarantulas at dusk.
- **Generators:** `tools/dragonfly_models.py` (32-bone sculpted geometry + 2 lossless RGBA coats), `tools/dragonfly_anims.py` (11-clip 4-wing aerodynamics suite + exporter)
- **Inspiration Reference:** `references/inspiration/dragonfly.png` (*Anax imperator africana*)

---

## Scale, Hitbox & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.135f` (`1 model px = 0.0084375 blocks`, `118.52 px = 1 block`)
  - **Body length:** `~0.431 blocks` (`51.1 px`)
  - **4-wing span:** `~0.580 blocks` (`68.7 px`)
  - **Perched height:** `~0.176 blocks` (`20.8 px`, exact `y = 0.000` across all 6 forward-raked spiny legs)
- **Suggested Hitbox:** `0.42 × 0.28`
- **Renderer Note (IMPORTANT):** Both textures are **`512×256` RGBA** with translucent polygonal glass-lace wing cells (`alpha ~ 56–104`) framed by opaque wing veins & pterostigmas (`alpha = 255`). Render with **`RenderType.entityTranslucent(texture)`** (or `RenderType.entityTranslucentCull` / double-sided `entityTranslucent` so the thin `0.10 px` wing cards stay visible from both above and below with full glass translucency!).

---

## Shared-Geo Assets (`game_faces=True`, `0` clashes, `206/300` boxes, `32` bones)
*(User explicitly raised box budget to `300` for solo-hunter dragonflies so the compound eyes, sculpted synthorax, and 4 independent 2-bone wings have full silhouette fidelity.)*

- **Geometry:** `savanna/src/main/resources/assets/antcolonies/geo/entity/dragonfly.geo.json`
  - 7-tier stepped spherical compound-eye domes per side, 3 raised ocelli, 2-segment angled V-antennae, protruding frons/clypeus/labrum mask, forward-canted ribbed synthorax, 3-bone articulated abdomen (`abdomen_1..3`) with dorsal keel & cerci, 6 forward-raked spiny legs, and **4 independent 2-bone wings** (`forewing_{l,r}`, `forewing_{l,r}_tip`, `hindwing_{l,r}`, `hindwing_{l,r}_tip`) with 3D leading-edge costal spars and flush pterostigmas.
- **2 Shared-Geo Coats (pick randomly on spawn, ~60% Blue Emperor / ~40% Emerald Cruiser):**
  1. **`textures/entity/dragonfly.png`** — **Blue Emperor** (*Anax imperator africana*): cerulean-turquoise faceted eyes, apple-lime frons with sapphire brow bar, green synthorax with dark espresso diagonal sutures, green-to-azure abdomen with serrated black dorsal keel & ochre underside ticks, amber-tipped glass wings.
  2. **`textures/entity/dragonfly_emerald.png`** — **Emerald Cruiser** (*Phyllomacromia picta*): glowing neon-emerald eyes, sunflower-gold face mask, metallic forest-emerald thorax with lemon-yellow diagonal racing stripes, obsidian abdomen ringed with golden saddles & bold S7 cruiser beacon, citrine-mint glass wings.
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/dragonfly.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/dragonfly.json` (registered in `body_plans/index.json`)

---

## 11 Verified Animation Clips (`blend = 4` ticks)

| Clip | Length | Loop | Ground / Air | Behavior & Gameplay Wiring |
|---|---|---|---|---|
| `idle_perch` | `3.20 s` | `loop` | Grounded (`y=0`) | Perched on reed/grass/shore: rhythmic abdominal breathing pump, alert left/right compound-eye saccades, brief sunlit wing shimmer. |
| `sun_obelisk_in` | `0.65 s` | `hold` | Grounded (`y=0`) | Smooth pinned-feet entry from `idle_perch` into midday `sun_obelisk`. |
| `sun_obelisk` | `2.80 s` | `loop` | Grounded (`y=0`) | Iconic savanna midday heat posture (abdomen aimed skyward, wings drooped forward shading thorax) — play at sunny midday while perched. |
| `sun_obelisk_out` | `0.65 s` | `hold` | Grounded (`y=0`) | Smooth pinned-feet return from `sun_obelisk` back to `idle_perch`. |
| `takeoff` | `0.85 s` | `hold` | Ground → Air | Reed-launch crouch + high wing cock + **0° in-phase power launch** transitioning seamlessly into `hover(0)` while legs tuck into the spiny hunting basket. |
| `hover` | `0.40 s` | `loop` | Airborne | **Signature `180°` anti-phase counter-stroking hover** along a tilted figure-8 stroke plane with crisp `tanh` pronation/supination feathering and outer-wingtip aeroelastic whip-flex. |
| `dart_fly` | `0.34 s` | `loop` | Airborne | **High-speed `75°` hindwing-lead pursuit flight** with nose-down pitch, gimbal-stabilized eyes, streamlined abdomen, and tucked hunting basket. |
| `glide` | `2.40 s` | `loop` | Airborne | Regal *Anax* double-V dihedral coast over pan water with gentle thermal bank & wingtip micro-flex. |
| `tail_dip` | `1.60 s` | `loop` | Airborne | 4 exact `hover` cycles with two graceful cascading 3-bone abdomen arcs kissing right onto `y ≈ +0.8 px` water surface (play hovering right above pan/river water for egg-laying!). |
| `land` | `0.75 s` | `hold` | Air → Ground | Nose-up braking flare with tail lifted clear, early 6-leg landing-gear deploy, and cushioned `y = 0.000` touchdown seamlessly into `idle_perch(0)`. |
| `death` | `0.80 s` | `hold` | Grounded (`y=0`) | Clean inward leg curl and asymmetric slack wings resting cleanly above `y = 0.000`. |

### Verified Switch Graph (`0/17` switches flagged at `blend = 4` ticks)
- `idle_perch <-> sun_obelisk_in -> sun_obelisk -> sun_obelisk_out -> idle_perch`
- `idle_perch -> takeoff -> hover`
- `hover <-> dart_fly <-> glide <-> hover`
- `hover <-> tail_dip`
- `hover -> land -> idle_perch`
- `idle_perch -> death`

---

## Verification Checklist
- [x] `body_plan.py check`: **`dragonfly: OK`** (`45/45 OK`)
- [x] `clip_check.py dragonfly "*" --switches --fresh`: **`0 of 11` clips flagged, `0 of 17` clip changes flagged**
- [x] `game_faces=True`, `0` face clashes, `206/300` boxes, `32` bones
- [x] Both `512×256` RGBA coats + slow-mo 4-wing flight contact sheet visually verified and approved by user in live interactive 3D WebGL viewer
