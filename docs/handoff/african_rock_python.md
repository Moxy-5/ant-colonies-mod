# Handoff Card: African Rock Python (*Python sebae*)

- **Status:** Ready for Java | Approved workshop version: `v10` + Reworked Tight Saddle Constriction + `18s` `python_eat_piglet` Predation Duet | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:african_rock_python`) | **Family:** `legless` *(first snake & first legless-family animal)*

## Asset Paths
- **Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/african_rock_python.geo.json` (`41` bones, `294 / 400` boxes, `61` slanted, `512×256` UV, `game_faces=True`, `0` face clashes)
- **Textures (100% solid opaque RGB, `BoneMeshTexturesTest`-compliant):**
  - **Look A (Savanna Adult / Juvenile):** `savanna/src/main/resources/assets/antcolonies/textures/entity/african_rock_python.png` (warm olive-khaki ground, espresso-chocolate dorsal saddles with luminous golden-ochre halos, iconic *Python sebae* spearhead crown + dark postocular eye mask + subocular cheek teardrop, golden-amber cat-slit eyes, Deep Crimson Vault mouth, dark plum-to-obsidian forked tongue)
  - **Look B (Ancient River Giant, `>= 10.0` blocks / `>= 1.25×`):** `savanna/src/main/resources/assets/antcolonies/textures/entity/african_rock_python_giant.png` (weathered river-moss olive-slate saddles, antique-bronze halos, pale battle-scar speckles, fiery-copper predator eyes)
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/african_rock_python.animation.json` (`22` clips: `21` solo + `hunt_piglet_swallow` duet)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/african_rock_python.json` (registered in `body_plans/index.json`; includes `duets.python_eat_piglet`)
- **Duet table:** `savanna/src/main/resources/assets/antcolonies/duets/african_rock_python.json` (`python_eat_piglet`, `360` ticks / `18.00 s`, `consume_b: true`, `consume_tick: 300`, fp `746167c612a7f2b7`)
- **Makers & Labs:** `tools/african_rock_python_models.py`, `tools/african_rock_python_anims.py`, `tools/python_piglet_duet.py`, `tools/motion_kit.py` (`serpenoid_slither()`), `tools/model_parts.py` (`snake_eye()`, `paint_snake_eye()`), `tools/python_eye_lab.py`, `tools/python_mouth_lab.py`
- **Workshop History:** `references/workshop/african_rock_python/versions.html` (`v1`–`v10`, approved `v10`)

## Scale & Movement Numbers
- **Model length (base `1.0×`):** `128.0` model px (`8.0` blocks at `16 px = 1 block`; Hero Heavy `~14.5:1` constrictor silhouette, `28` spine segments: `neck_1..2`, `body_1..18`, `tail_1..8`)
- **Drawn scale (growth & rare giants):**
  - **Juvenile (`4.0` blocks):** `0.50×` (`african_rock_python.png`)
  - **Typical Adult (`6.0–9.0` blocks):** `0.75×` – `1.125×` (`african_rock_python.png`)
  - **Ancient River Giant (`10.0–12.0` blocks, rare elder):** `1.25×` – `1.50×` — swap texture to `african_rock_python_giant.png` once drawn length `>= 10.0` blocks (`scale >= 1.25f`)!
- **Suggested Hitbox (at `1.0×` = `8.0` blocks, scaled with size):**
  - Core body/navigation cylinder: **`1.35 × 0.55` blocks** (low enough to fit smoothly under savanna tree branches & banks, wide enough for coiled/slither footprint; use multi-part or generous melee reach on `head` during `strike_lunge` / `alert_turret`!)
- **Clip-matched locomotion speeds (at `1.0×` = `8.0` blocks; scale linearly by drawn scale via `SteadyController` / `Gaits`):**
  - `slither_prowl`: **`1.526 b/s`** (`24.41 px/s` — stealth ambush stalk)
  - `slither`: **`2.009 b/s`** (`32.15 px/s` — cruising Hirose serpenoid ground-track slither)
  - `slither_fast`: **`2.996 b/s`** (`47.93 px/s` — rapid escape / river-dash slither)
  - `swim`: **`~2.2–2.6 b/s`** (hydrodynamic lateral surface-swim wave; waterline at **`4.5` model px** so crown, eyes & nostrils cruise cleanly at the water surface while midbody/tail undulate underwater!)

## Clips (21 Total)
| Clip | Length (s) | Loop | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | `4.00` | `true` | Relaxed ground S-curve aligned to `slither(0)`, subtle head scan + ambient tongue flick (`1.55–2.17 s`) |
| `coil_in` | `2.00` | `false` | 2-phase ground-glued coiling into flat basking spiral (`0.00 px` float) |
| `coil_rest` | `4.80` | `true` | Flat Archimedean basking spiral with chin perched cleanly on coil rim + ambient tongue flick (`2.35–2.99 s`) |
| `coil_out` | `2.00` | `false` | 2-phase ground-glued unspooling back to `idle` |
| `tongue_flick` | `0.95` | `false` | Dedicated chemosensory scent-sampling flick (`0.14–0.76 s`, reaches `5.9 px` past snout, downward scent dip + upward whip + stereo V-fork splay) |
| `slither_prowl` | `2.80` | `true` | `1.526 b/s` (`24.41 px/s`) — low flat stealth stalk, dilated pupils, subtle tongue flick (`1.20 s`) |
| `slither` | `2.00` | `true` | `2.009 b/s` (`32.15 px/s`) — zero-skid Hirose serpenoid ground-track slither + ambient flick (`0.72 s`) |
| `slither_fast` | `1.25` | `true` | `2.996 b/s` (`47.93 px/s`) — high-amplitude rapid flight/chase slither |
| `swim` | `1.80` | `true` | Surface-swimming anguilliform wave (`1.1 -> 8.5 px` head-to-tail amplitude), waterline `4.5 px` |
| `alert_hiss_in` | `1.40` | `false` | **Threat 1 (Open Ground):** pulls into flat 100%-grounded S-coil with raised hissing neck |
| `alert_hiss` | `2.80` | `true` | **Threat 1 hold:** menacing S-coil hiss + mock-strike feint lunge (hiss peak & feint snap around **tick `26–28` [`1.30–1.40 s`]**; trigger hiss SFX here!); rear body/tail anchored rock-still |
| `alert_hiss_out` | `1.40` | `false` | Smoothly lowers neck & relaxes out of `alert_hiss` back to `idle` |
| `alert_turret_in` | `2.00` | `false` | **Threat 2 (Coiled Fortress):** **head rears up first** locked on `-Z` watching the threat while body & tail glide flat underneath into fortress ring (`0.02 px` max rear lift) |
| `alert_turret` | `3.00` | `true` | **Threat 2 hold:** hypnotic raised center-coil turret weave + wide-gape hiss (hiss peak **tick `22–30` [`1.10–1.50 s`]**; ambient flick at `2.15 s`); rear ring rock-still |
| `alert_turret_out` | `2.00` | `false` | **Watchful retreat:** raised defensive head stays up watching threat while tail unspools flat behind it, then lowers smoothly into `idle` |
| `strike_lunge` | `1.25` | `false` | Ambush coil-back -> explosive forward lunge (`14.5 px` reach) + `62°` Deep Crimson Vault gape -> jaw snap! **Hit / bite event on tick `10` (`0.50 s`)** |
| `constrict_in` | `2.20` | `false` | 2-phase ground-glued wrap into tight muscular 2-tier saddle coil (`r = 11.4 px`) |
| `constrict` | `2.60` | `true` | Upgraded tight body-hugging 2-tier saddle constriction (`r = 11.4 -> 10.55 px`) with asymmetric exhale-cinch squeezes, inward-clamping bite grip (`26°–31°`), and braced flat anchor tail (`-1.10 px` head-body clearance) |
| `constrict_out` | `2.20` | `false` | 2-phase ground-glued release back into `idle` |
| `gape_yawn` | `3.20` | `false` | Post-meal / basking jaw-realignment stretch (`68°` full gape showing all 6 Deep Crimson Vault tooth rows & glottis breathing tube; peak stretch **tick `28` [`1.40 s`]**) |
| `hunt_piglet_swallow` | `18.00` | `hold` | **Partner A of `python_eat_piglet` 6-Act predation duet** (`duets/african_rock_python.json`, partner `warthog_piglet`): ambush (`0–2.5 s`) -> bite-anchor & throw (`strike_latch` tick `55`) -> tight body-hugging saddle coil w/ 3 exhale squeezes (`constrict_tight` tick `87`, `piglet_limp` tick `155`) -> organic loose-coil release & tongue-flick snout search (`snout_find` tick `193`) -> stationary-prey 9-stroke pterygoid jaw-walk swallow w/ gravity-curved remains on lower jaw (`swallow_start` tick `209`, **`consume_tick = 300` / `15.00 s`**, `0/95` roof poke-through ticks) -> concertina S-wave push, `65°` jaw-realigning yawn (`jaw_yawn` tick `334`) & lasting `1.66×` midbody stomach bulge! |
| `death` | `1.80` | `hold` | Brief spasm then limp side-head slump, half-open jaw, dilated pupils, and limply splayed dark forked tongue |

## Postures State Machine (`body_plans/african_rock_python.json`)
Already authored under `postures` for `ClipMap`:
- `standing` -> `idle`
- `coiled` -> `coil_in` / `coil_rest` / `coil_out` (basking / resting / digesting)
- `alert_hiss` -> `alert_hiss_in` / `alert_hiss` / `alert_hiss_out` (use when disturbed on open ground / while travelling)
- `alert_turret` -> `alert_turret_in` / `alert_turret` / `alert_turret_out` (use when cornered, guarding eggs/prey, or defending a coiled resting spot!)
- `constricting` -> `constrict_in` / `constrict` / `constrict_out` (active prey constriction wrap — place prey inside the central coil cavity!)

## Special Bones (for Java / Renderer)
- **Head look:** `head` (optionally split `35%` onto `neck_1` when in `idle` / `slither` / `coil_rest`; damp head-look during `strike_lunge` and `constrict`)
- **Jaw & Mouth:** `jaw` (fang-free **Mouth B2 · Deep Crimson Vault** — deep wine-crimson palate & throat, glowing pale-coral gum arches with 6 anatomical rows, organic 2-step gape cheek webs, raised glottis breathing tube; 100% hidden when `jaw` is at `0°`)
- **4-Bone Articulated Forked Tongue:** `tongue_base` -> `tongue_fork` -> `tongue_tip_left` / `tongue_tip_right` (dark mulberry-wine -> obsidian-black; 100% tucked inside closed mouth at bind pose)
- **Lidless Snake Eyes (NO eyelids — snakes NEVER blink!):**
  - `brow_left` / `brow_right`: expressive angry furrow / defensive pitch & roll (already keyed in threat/hunt clips)
  - `eye_left` / `eye_right`: glossy golden-amber (Adult) / fiery-copper (Giant) convex orbs
  - `pupil_left` / `pupil_right`: live **Z-scale vertical cat-slit dilation** (`scaleZ = 0.40` bright midday sun slit -> `1.00` alert -> `1.90` strike / night hunting!) and subtle live gaze tracking (`±0.18 px` Z, `±0.10 px` Y)
- **28-Segment Legless Spine Chain (`chain`):** `head -> neck_1 -> neck_2 -> body_1..body_18 -> tail_1..tail_8` (4.20 px chords; `body_1` is `forebody`, `root` carries ground alignment)

## Verification
- [x] `body_plan.py check` passed (**29/29 OK**, `african_rock_python: OK`) & box budget checked (**`294 / 400`** boxes, `41` bones)
- [x] `model_parts.game_faces()` applied on export (`write_assets(..., faces=True)`)
- [x] 100% solid opaque RGB textures verified for both `african_rock_python.png` and `african_rock_python_giant.png` (`BoneMeshTexturesTest`-safe)
- [x] Offline `clip_check.py african_rock_python "*" --switches` passed (**`0 / 21` clips flagged, `0 / 84` switches flagged**, `0.00 px` ground clip, all 4 tongue bones hidden at rest `-0.1/-0.1/-0.0/-0.0 px`, `swim` wave passing `1.1 -> 8.5 px`)
- [ ] In-game `game_compare.py` & 3-angle frame check (once `AfricanRockPythonEntity` exists in `savanna`)

## Notes for Java
- **First `legless` family animal:** `body_plans/african_rock_python.json` has `"family": "legless"` and `"legs": {}` — `Gaits.java` / `SteadyController` can drive `slither_prowl` / `slither` / `slither_fast` directly from `gaits`. Because the body is `8.0` blocks long (up to `12.0` blocks for giants), keep yaw turning gentle when slithering (or use a small path-following/trail yaw bend on `body_1..tail_8` if terrain turns are sharp) and let the python cross shallow water smoothly via `swim` (pythons are strong floodplain/river-edge swimmers!).
- **Two threat stances:** Trigger `alert_hiss` when startled while moving on open ground, and `alert_turret` when cornered, guarding a resting spot/nest, or approached while already coiled!
- **Constriction gameplay idea:** Play `strike_lunge` (grab prey on tick `10`), transition into `constrict_in` -> `constrict` holding small/medium savanna prey (scrub hare, young monitor, baboon, calf/impala-sized prey) inside the open central coil cavity (the head is raised cleanly above the upper coil aiming inward with `-2.08 px` clearance), then play `gape_yawn` occasionally after feeding!
- **Predation Duet (`python_eat_piglet`) & New `consume_b` Duet Field:** `duets/african_rock_python.json` introduces optional `"consume_b": true, "consume_tick": 300` on `python_eat_piglet` (supported cleanly by `tools/duets.py` & `tools/clip_check.py`). In `Duets.java`, when `consume_b` is `true`, **discard/remove Partner B at `consume_tick` (`300`, `15.00 s`) with no carcass drop**, while Partner A finishes the final `60` ticks (`15.00–18.00 s`) performing concertina push waves and its `65°` jaw-realigning yawn with a `1.66×` midbody stomach bulge!
- **No mud layer yet:** Add mud mask generation if pythons are wired into `MudCoatLayer` later.
