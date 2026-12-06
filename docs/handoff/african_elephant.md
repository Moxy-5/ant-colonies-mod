# Handoff Card: African Savanna Elephant (`Loxodonta africana`)

- **Status:** Ready for Java (4 shared-rig forms + 20 Adult & 20 Calf clips + carcasses + 1-block moves, approved by user 2026-12-06) | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:african_elephant`) | **Family:** `upright_four_legs`
- **Generator Scripts:** `tools/african_elephant_models.py` (`game` / `anims`) & `tools/african_elephant_anims.py`

## Asset Paths
All 4 forms share one exact **40-bone** GeckoLib hierarchy (`MODEL_SCALE = 1.0`, `16 px = 1 block`, `1 px = 0.0625 b`, `minY = 0.000 px`, `game_faces = True`, **`0` face clashes**):

- **Geometries (`savanna/src/main/resources/assets/antcolonies/geo/entity/`):**
  - **Adult Bull:** `african_elephant.geo.json` (`40` bones, `232/400` boxes, `4.61 × 5.36 × 7.90 b`, shoulder `~4.80 b`, curved bull ivory tusks seated coaxially in tubular tusk sheaths)
  - **Adult Cow / Matriarch:** `african_elephant_cow.geo.json` (`40` bones, `232/400` boxes, `4.01 × 4.76 × 6.21 b`, shoulder `~4.27 b`, sleeker matriarch brow & slender shorter tusks)
  - **Baby Calf:** `african_elephant_calf.geo.json` (`40` bones, `210/400` boxes, `2.29 × 2.43 × 2.71 b`, shoulder `~2.02 b`, tuskless fuzzy calf with proportionally larger ears & rounder forehead)
  - **Rare Old Tusker:** `african_elephant_tusker.geo.json` (`40` bones, `234/400` boxes, `5.10 × 5.66 × 10.54 b`, shoulder `~4.99 b`, massive sweeping ground-skimming patriarchal tusks & weathered notched ears)
- **Textures (`savanna/src/main/resources/assets/antcolonies/textures/entity/` — 100% solid opaque RGB, 1:1 `TEXELS = 1.0`, crisp `GL_NEAREST` pixel art):**
  - `african_elephant.png` (`512×512`) — warm sun-baked savanna slate-umber bull hide with vertical leg creases, ear vein filigree, trunk ring banding, and pale toenails
  - `african_elephant_cow.png` (`512×256`) — warmer dusty taupe-ochre matriarch coat
  - `african_elephant_calf.png` (`256×128`) — softer russet-tinted young savanna calf hide
  - `african_elephant_tusker.png` (`512×512`) — deeper weathered ash-umber elder hide with aged ivory yellowing and pale tusk wear tips
- **Animations (`savanna/src/main/resources/assets/antcolonies/animations/entity/`):**
  - **Adult Suite (shared by Bull, Cow, and Old Tusker):** `african_elephant.animation.json` (**20 clips**) + `african_elephant_carcass.animation.json` (`carcass` side-lying pose matching `death` end frame)
  - **Dedicated Baby Calf Suite (`0.42×` exact translations & `0.454×` eyelid blinks):** `african_elephant_calf.animation.json` (**20 clips**) + `african_elephant_calf_carcass.animation.json` (`carcass` pose)
- **Body Plans (`savanna/src/main/resources/assets/antcolonies/body_plans/`, registered in `index.json`):**
  - `african_elephant.json` (Adult Bull/Cow/Tusker)
  - `african_elephant_calf.json` (Baby Calf — prevents calf sinking underground during `rest`/`death`/`walk`/`charge`!)
- **Block Moves (`savanna/src/main/resources/assets/antcolonies/block_moves/`):**
  - `african_elephant.json` (`lead_ticks = 6`, `rest_ticks = 4`; `up`: `step_up_1000` `86` ticks / `4.30 s`, `ahead_px = 66.0`; `down`: `step_down_1000` `76` ticks / `3.80 s`, `ahead_px = 38.0`)
  - `african_elephant_calf.json` (`lead_ticks = 6`, `rest_ticks = 4`; `up`: `step_up_1000` `58` ticks / `2.90 s`, `ahead_px = 40.0`; `down`: `step_down_1000` `52` ticks / `2.60 s`, `ahead_px = 17.5`)

## Scale & Movement Numbers
- **Drawn scale:** **`MODEL_SCALE = 1.0f`** for all 4 geos (each variant is already sculpted at its true in-world block size; do NOT downscale Bull geo for Cow or Calf — swap geo + texture, and swap animation/body_plan/block_moves for Calf!).
- **Recommended Entity Hitboxes (width × height):**
  - Adult Bull / Old Tusker: `~3.2 × 4.6 b` (visual ear-to-ear `4.6–5.1 b`, shoulder `4.8–5.0 b`)
  - Adult Cow / Matriarch: `~2.8 × 4.1 b`
  - Baby Calf: `~1.5 × 2.0 b`
- **Clip-matched gait speeds (`checks.walks`, at `1.0×` playback):**
  - **Adult (`african_elephant.json`):**
    - `walk`: **`24.0 px/s` (`1.500 b/s`)** — heavy 4-beat lateral amble (`BL → FL → BR → FR`), `min: 0.45`, `max: 1.85`
    - `charge`: **`68.0 px/s` (`4.250 b/s`)** — ear-flared pounding savanna charge (`from: 44.0 px/s` / `2.75 b/s`), `min: 0.55`, `max: 1.75`
  - **Baby Calf (`african_elephant_calf.json`):**
    - `walk`: **`15.5 px/s` (`0.969 b/s`)**, `min: 0.45`, `max: 1.85`
    - `charge`: **`41.0 px/s` (`2.563 b/s`)** (`from: 26.0 px/s` / `1.625 b/s`), `min: 0.55`, `max: 1.75`
- **Transition blend:** `blend: 8` ticks (0.40 s) configured in both body plans — gives smooth weight transfer across all 49 tested switches.

## Full Animation Table (20 Clips — Identical Names on Adult & Calf)
| Clip | Adult Len | Calf Len | Loop | Notes & Gameplay Event Ticks (20 tps) |
|---|---|---|---|---|
| `idle` | `4.80 s` | `4.80 s` | `true` | Calm breathing, gentle ear fan, soft trunk sway, tail flick, eyelid blinks (`lid_l`/`lid_r`) |
| `ear_fan` | `1.80 s` | `1.80 s` | one-shot | Double cooling thermoregulation ear-fan beat |
| `mood_alert` | `2.80 s` | `2.80 s` | `true` | Sentry ears flared wide, raised scanning trunk tip smelling the savanna breeze |
| `walk` | `2.00 s` | `1.30 s` | `true` | Zero-slide 4-beat lateral elephant amble with heel-to-toe foot roll & balanced mid-leg pillar knees |
| `charge` | `1.00 s` | `0.70 s` | `true` | Wide flared ears, tucked defensive trunk, pounding stride (`4.25 b/s` adult / `2.56 b/s` calf) |
| `feed_ground` | `4.40 s` | `4.40 s` | one-shot | 3-phase elbow-fold feeding: dip to grass → pluck → clean fold into open jaw → chew |
| `browse_high` | `4.40 s` | `4.40 s` | one-shot | Stretches trunk skyward to strip acacia crown leaves, then elbow-folds straight into open mouth |
| `drink` | `4.00 s` | `4.00 s` | one-shot | Waterhole sip: dip to water → draw up → fold into wide-open jaw & tongue |
| `trumpet` | `2.60 s` | `2.60 s` | one-shot | Regal zero-kink S-curl trunk trumpet with wide flared ears & open mouth (**`TRUMPET_PEAK = tick 14`**, `0.70 s`) |
| `dust_bath` | `3.60 s` | `3.60 s` | one-shot | Scoops red savanna dirt, swings trunk up & sideways over shoulder with head shake (**`DUST_BURST = tick 34`**, `1.70 s` — spawn dust/mud particles!) |
| `threat_flare` | `1.90 s` | `1.90 s` | one-shot | Mock-charge intimidation: wide ear slap, head shake & heavy right-forefoot stomp (**`STOMP_TICK = tick 14`**, `0.70 s`) |
| `tusk_gore` | `1.45 s` | `1.45 s` | one-shot | Explosive dip-and-heave upward tusk sweep with forward left-forefoot lunge (**`GORE_HIT = tick 12`**, `0.60 s`) |
| `tree_shove` | `2.20 s` | `2.20 s` | one-shot | Savanna tree-shaper forehead brace & heavy forward acacia push with trunk tucked safely (**`TREE_IMPACT = tick 16`**, `0.80 s`) |
| `rest_down` | `2.40 s` | `2.40 s` | `hold` | Controlled sternal kneel into compact folded loaf (`postures.lying.down`) |
| `rest` | `4.80 s` | `4.80 s` | `true` | Cozy folded sternal loaf (all 4 legs tucked forward beside flanks, trunk draped on grass, `0` splits, `0` ground clip) |
| `rest_up` | `2.40 s` | `2.40 s` | one-shot | Smooth heavy heave back to standing `idle(0)` (`postures.lying.up`) |
| `death` | `2.00 s` | `2.00 s` | `hold` | Side-lying collapse onto left flank — flush on top of grass, matches `*_carcass.animation.json` |
| `death_down` | `1.60 s` | `1.60 s` | `hold` | Smooth side-roll death directly from `rest` / `rest_down` posture |
| `step_up_1000` | `4.30 s` | `2.90 s` | `hold` | Slow deliberate 1-block climb (`block_moves/`): forward-up trunk ledge probe, strict 3-point support (`FL→FR→BL→BR`), `-10.5°` uphill spine heave, lateral weight shift |
| `step_down_1000` | `3.80 s` | `2.60 s` | `hold` | Slow cautious 1-block descent (`block_moves/`): strict 3-point support (`FL→FR→BL→BR`), `+11.2°` downhill slope, foot-plant cushions |

## Special Bones & Java Wiring Notes
- **Dedicated Calf Suite:** When `isBaby()` is true, point the renderer/controller/block-moves to `african_elephant_calf.geo.json`, `african_elephant_calf.png`, `african_elephant_calf.animation.json`, `african_elephant_calf_carcass.animation.json`, `body_plans/african_elephant_calf.json`, and `block_moves/african_elephant_calf.json`. Because GeckoLib bone translations (`body.y` kneel drops, `lid_l/r` blinks, `step_*` root paths) are authored in model pixels, using the calf suite keeps the `2.02 b` calf 100% flush with the ground.
- **Adult Variant Selection (Bull / Cow / Old Tusker):** All three adult geos share `african_elephant.animation.json`, `african_elephant_carcass.animation.json`, `body_plans/african_elephant.json`, and `block_moves/african_elephant.json` with zero changes — just swap `.geo.json` + `.png` based on sex/age (e.g., matriarch herd of Cows + Calves, solitary/bachelor Bulls, and rare Old Tusker elders).
- **Articulated Trunk (`trunk_1`..`trunk_7`), Ears (`ear_l`/`ear_l_outer`, `ear_r`/`ear_r_outer`), Tusks (`tusk_l`/`tusk_r`), Eyes (`lid_l/r`, `pupil_l/r`), Jaw & Tongue (`jaw`, `tongue`), Tail (`tail_1..3`):** All 40 bones are listed in `body_plans/african_elephant.json` and cleanly separated for future procedural look-at or particle anchors (e.g., dust/water burst from `trunk_7`, impact from `head`/`tusk_l`/`tusk_r`).
- **Strictly Inscribed Pillar Knees & Coaxial Tusk Sockets:** Knee/elbow joints are mathematically inscribed (`0.695×`) with zero protrusion or clipping at any walk/charge/rest/step bend; all tusks are twist-free cubic curves seated dead-center inside tubular tusk sheaths.

## Verification
- [x] `body_plan.py check`: **`43/43 OK`** (`african_elephant: OK`, `african_elephant_calf: OK`)
- [x] `model_parts.game_faces()` applied on all 4 geos (`minY = 0.000 px`, `0` face clashes)
- [x] Offline `clip_check.py african_elephant "*" --switches --fresh`: **`0 of 20 clip(s) flagged, 0 clip change(s) flagged`**
- [x] Offline `clip_check.py african_elephant_calf "*" --switches --fresh`: **`0 of 20 clip(s) flagged, 0 clip change(s) flagged`**
- [x] Offline cross-variant step checks on `african_elephant_cow` & `african_elephant_tusker`: **`0 of 2 clip(s) flagged`** each
- [x] Visual inspection & user approval across Stage 1 (head/face), Stage 2 (body + elbow-fold feeding), Stage 3 (4 savanna coats), and Stage 4 (all 20 clips, coaxial tusk sockets, inscribed pillar knees, folded loaf rest, and remade slow 1-block `step_up_1000`/`step_down_1000`)
