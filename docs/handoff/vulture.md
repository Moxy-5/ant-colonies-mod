# Handoff Card: African Savanna Vulture (*Torgos tracheliotos* / Savanna Scavenger)

- **Status:** Ready for Java (Model, Crimson Lappet Hero Look + Optional Flock Morphs, 18 Verified Clips + Carcass approved 2026-12-19!) | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:vulture`) | **Family:** `flier` (completes the Bleached Deadwood Flats savanna trio: **Spotted Hyena → Oryx → Savanna Vulture**!)

## Asset Paths
- **Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/vulture.geo.json` (`161/400` boxes — flock-friendly at under half of Martial Eagle's cube count!, `33` bones, `0` face clashes, `game_faces=True`, exact `minY = 0.000`, `RenderType.entityCutoutNoCull`)
- **Textures (`256×256`, `TEXELS = 2.0`, 100% opaque RGB, Shared-Geo):**
  - **Approved Hero Coat (Primary):** `savanna/src/main/resources/assets/antcolonies/textures/entity/vulture.png` (**Crimson Lappet-Faced Vulture** — sun-baked deep terracotta-crimson bare skull, sparse dark crown stubble, sculpted fleshy side neck lappets, overhanging scowling brow over chestnut-rimmed dark raptor eyes, weathered olive-horn heavy cleaver bill grading into charcoal meat-hook, shaggy cream neck ruff, scalloped espresso-brown wing shingles, pale buff folded outer tips, silvery-slate soaring underwings, banded stone-grey scaly legs).
  - **Optional Flock Morphs (also exported on exact same `256×256` UV atlas if desired for flock variety):**
    - `savanna/src/main/resources/assets/antcolonies/textures/entity/vulture_bleached.png` (Arid Ochre Lappet morph — sun-faded coral-ochre skin & sandy-tan scalloped wings)
    - `savanna/src/main/resources/assets/antcolonies/textures/entity/vulture_griffon.png` (Smoky White-Backed / Griffon morph — dark charcoal-slate bare skin dusted with frosty cream down, solid slate cleaver bill, snowy ruff, sandy coverts)
  - *Owner note (2026-12-19):* User specifically approved **Crimson Lappet (`vulture.png`)** as the hero look (`"Oooo crimson lappet is perfect lets keep that"`). Default to `vulture.png` (100% or high primary weight).
- **Animations:**
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/vulture.animation.json` (**18 clips**: `8` ground/carcass + `2` perch/basking + `8` flight/thermal kettle)
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/vulture_carcass.animation.json` (`carcass` holding exact final frame of `death`)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/vulture.json` (registered in `savanna/src/main/resources/assets/antcolonies/body_plans/index.json`)
- **Makers:** `tools/vulture_models.py`, `tools/vulture_anims.py`
- **Reference:** `references/inspiration/vulture.png`

## Scale & Movement Numbers
- **Drawn scale:** **`0.625f`** (`25.6` model px = `1.0` real block; `px = 0.0390625` blocks/px at size `1.0`).
- **Real in-game dimensions (at `scale = 0.625`):**
  - Perched standing height: **`~1.01` blocks** (`25.77 px` — sits cleanly beneath Spotted Hyena's `1.14 b` shoulders / `1.46 b` ears!), folded width `0.61 b` (`15.64 px`), perched length `1.21 b` (`30.90 px`).
  - Soaring wingspan: **`3.10` blocks** (`79.42 px` tip-to-tip across broad plank wings with 6 separated blocky primary "finger" feathers & sealed inner-tertial trailing curtains).
- **Suggested Hitbox (width × height):** perched `0.65 × 1.05` blocks; soaring `1.00 × 0.65` blocks.
- **Visible bounds (in `vulture.geo.json`):** `3.8 × 2.0` blocks (`[0.0, 0.8, 0.0]`) so 3.10-block wings never frustum-cull near screen edges.
- **Clip-matched ground speeds (in `body_plans/vulture.json` `gaits` + `checks.walks`):**
  - `walk`: **`9.821 px/s`** (`0.384` blocks/s at size `1.0`), `from: 0.0`, `min: 0.5`, `max: 1.6`, `change.hop_run: 0.86 s`.
  - `hop_run`: **`19.231 px/s`** (`0.751` blocks/s at size `1.0`), `from: 15.0 px/s`, `min: 0.6`, `max: 1.8`, `change.walk: 0.54 s`.
- **Body controller blend:** **`8` ticks (`0.40 s`)** via `new SteadyController<>(this, "body", 8, ...)` — verified `0/51` switches flagged at 8 ticks!

## Clips (18 Total + `carcass`)
| Clip | Length (s) | Loop | Category | Notes / Suggested Event Ticks (20 tps) |
|---|---|---|---|---|
| `idle` | `4.00` | `true` | `land` | Hunched lookout with crisp avian neck-craning saccades, head-tilts, eyelid blinks & breathing |
| `perch_idle` | `4.40` | `true` | `perch` | Deadwood-snag / boulder sentinel (`perch_bar y=0, r=1.8, z=-0.45`) scanning horizon & sky |
| `walk` | `1.05` | `true` | `land` | Hunched heavy-shouldered vulture strut (`9.82 px/s` / `0.38 b/s`, `0.00 px` slide, head-bob); `Gaits` #1 |
| `hop_run` | `0.65` | `true` | `land` | Awkward two-footed bounding hop-charge (`19.23 px/s` / `0.75 b/s`) with flared wings; `Gaits` #2 |
| `peck_feed` | `2.40` | `false` | `land` | Plunges bare neck into carcass, clamps cleaver beak (**bite/tear ticks `14–24`**, `0.70–1.20 s`), brisk head-shake & tug (**pull tick `28`**), chin-up swallow gulp (**tick `38`**) → flush `idle(0)` |
| `threaten_in` | `0.80` | `false` | `land` | Smooth 4-tick `BUGS 513` flank-tuck unfold from `idle`/`peck_feed` into `threaten(0)` (puffs `ruff` to `1.18×`) |
| `threaten` | `2.00` | `true` | `land` | Iconic wide-winged carcass standoff against Hyenas/rivals: pulsing 3.10b wings, `1.18×` puffed ruff, open hissing beak & forward neck lunge (**hiss tick `12`**, `0.60 s`) |
| `threaten_out` | `0.80` | `false` | `land` | Smooth 4-tick `BUGS 513` fold from `threaten` back to `idle(0)` / `peck_feed` / `hop_run` / `takeoff` |
| `sun_bask` | `5.00` | `false` | `perch` | Iconic vulture **Horaltic pose** — unfolds both wings symmetrically on a sunny boulder/snag (`0.0–1.0 s`), warms neck with calm blinks (`1.0–4.0 s`), folds cleanly back to `perch_idle(0)` (`4.0–5.0 s`) |
| `takeoff` | `1.20` | `false` | `air` | Crouch coil → push-off leap (**lift tick `6`**, `0.30 s`) & `BUGS 513` cape-to-spread unfold → launch beat into `fly_climb`/`fly_flap` |
| `fly_climb` | `1.15` | `true` | `air` | Laboring nose-up (`-19°`) climbing wingbeats lifting off a carcass into a thermal (`wing_wave` verified: `1.9 → 14.5 px`) |
| `fly_flap` | `1.10` | `true` | `air` | Broad, heavy savanna vulture powered wingbeats with lagging outer primary whip (`wing_wave` verified: `1.4 → 12.9 px`), tucked neck & streamlined aft legs |
| `soar_glide` | `4.00` | `true` | `air` | Effortless thermal kettle soaring on 3.10b plank wings with shallow V-dihedral, upturned slotted fingers, twisting rudder tail & downward carcass scan |
| `bank_left` | `2.00` | `true` | `air` | `-18°` left thermal circling bank (inside wing tucked, counter-rolled rudder tail, gimbal-level head peering down into turn) |
| `bank_right` | `2.00` | `true` | `air` | `+18°` right thermal circling bank (mirror of `bank_left`) |
| `land` | `1.25` | `false` | `air` | Braking flare with feet swung forward → cushioned knee absorb (**touchdown tick `15`**, `0.75 s`) & `BUGS 513` spread-to-cape fold flush to `idle(0)` / `perch_idle(0)` |
| `death` | `1.35` | `hold` | `land` | Grounded collapse (`0.00 px` ground clip, eyelids shut); exact final frame exported in `vulture_carcass.animation.json` (`carcass`) |
| `death_air` | `1.15` | `hold` | `air` | Aerial knockdown collapse: spread wings crumple limply inward with zero mid-air scale-pop (`soar_glide`/`fly_flap`/`fly_climb` → `death_air`) |

## Special Bones & Ecosystem Wiring Notes (for Java)
- **Dual-Wing Architecture (ZERO Java work needed!):** Folded capes (`wing_fold_left/right` + `wing_fold_tip_*`) and spread soaring wings (`wing_upper_* -> wing_fore_* -> wing_hand_* -> wing_tips_* + alula_*`) live in the single `.geo.json`. Every clip sets their `scale` channels directly (`[1,1,1]` vs `[0,0,0]`), and `takeoff`, `land`, `threaten_in`, `threaten_out`, and `sun_bask` run smooth 4-tick `BUGS 513` flank-tuck swaps.
- **Deadwood Flats Ecosystem Trio (Spotted Hyena → Oryx → Vulture):**
  - **Sky Beacon Kettle:** Vultures circle high in `soar_glide` + `bank_left`/`bank_right` over active Spotted Hyena hunts or fresh Oryx/herbivore carcasses (acting as a natural living waypoint visible across the Deadwood Flats!).
  - **Carcass Pecking Order:** Land near a carcass (`land` → `hop_run` / `walk` → `peck_feed`), hold off encroaching rivals or probing hyenas with `threaten_in` → `threaten` → `threaten_out` (with `ruff` puffing to `1.18×`), and flush into `hop_run` or `takeoff` → `fly_climb` if a hyena lunges too close.
  - **Morning Perch Ritual:** Perched vultures on Deadwood Flats bleached leadwood snags or boulders (`perch_idle`) can periodically fire `sun_bask` (Horaltic pose) during bright morning sun!
- **Aerial vs. Ground Death:** Play `death` when dying on ground/perch (`idle`/`perch_idle`/`peck_feed` → `death`) and `death_air` when shot down mid-flight (`soar_glide`/`fly_flap`/`fly_climb` → `death_air`) for zero wing-scale pop.
- **Head Look / `Attention`:** `head_player = ["head", "jaw", "lid_left", "lid_right"]` (plus `neck_1`, `neck_2` for soft distributed tracking).

## Verification
- [x] `vulture_models.py game`: `33` bones, `161/400` cubes, **`0` face clashes**, exact `minY = 0.000`, `256×256` opaque RGB textures, `game_faces=True` applied automatically.
- [x] `body_plan.py check`: `vulture: OK` (registered in `savanna/.../body_plans/index.json`).
- [x] `clip_check.py vulture --gait-changes --write`: populated `walk <-> hop_run` matched switch moments (`0.86 s`, `0.54 s`).
- [x] `clip_check.py vulture "*" --switches --fresh`: **`0 of 18 clips flagged, 0 of 51 switches flagged`** (`inside the ground: nothing` on all 18 clips, `wing_wave` verified on `fly_flap` & `fly_climb`, sealed inner-tertial & elbow/wrist seams visually verified in top-back renders).
