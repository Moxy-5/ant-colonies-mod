# Handoff Card: African Savanna Warthog (*Phacochoerus africanus*)

- **Status:** Ready for Java | Approved workshop version: `v9` + Stage 5 (`28` clips) + `python_eat_piglet` & **`python_eat_warthog_teen`** Predation Duets | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:warthog`) | **Family:** `hoofed`

## Asset Paths
- **Geos (`38` shared bones across all 3 variants, `game_faces=True`, `0` face clashes):**
  - **Adult Boar:** `savanna/src/main/resources/assets/antcolonies/geo/entity/warthog.geo.json` (`306 / 350` boxes, `512×256` UV)
  - **Adult Sow:** `savanna/src/main/resources/assets/antcolonies/geo/entity/warthog_sow.geo.json` (`225 / 250` boxes, `256×256` UV — slimmer build, shorter single-tier tusks, 1 smaller cheek wart pair, lighter mane)
  - **Warthog Piglet:** `savanna/src/main/resources/assets/antcolonies/geo/entity/warthog_piglet.geo.json` (`152 / 250` boxes, `256×128` UV — tuskless, wartless, rosy-tan hide, oversized alert ears, delicate ridge bristles — primary prey for `african_rock_python`!)
- **Textures (6 UV-identical `100%` solid opaque RGB PNGs, `TEXELS = 4.0`, `BoneMeshTexturesTest`-safe):**
  - **Dry Savanna Coat:** `textures/entity/warthog.png`, `warthog_sow.png`, `warthog_piglet.png`
  - **Mud Wallow Coat (swap on `wallow_roll`, shake off on `wallow_up`):** `textures/entity/warthog_mud.png`, `warthog_sow_mud.png`, `warthog_piglet_mud.png`
- **Animations:**
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/warthog.animation.json` (`28` clips shared by Boar, Sow/Teen, and Piglet!)
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/warthog_carcass.animation.json` (auto-baked carcass pose)
- **Body plans (all 3 registered in `body_plans/index.json`):**
  - `savanna/src/main/resources/assets/antcolonies/body_plans/warthog.json`
  - `savanna/src/main/resources/assets/antcolonies/body_plans/warthog_sow.json` (`checks.animations: "warthog"` — used by Claude's mid-stage `TEEN` warthog & adult sows!)
  - `savanna/src/main/resources/assets/antcolonies/body_plans/warthog_piglet.json` (`checks.animations: "warthog"`)
- **Block moves:** `savanna/src/main/resources/assets/antcolonies/block_moves/warthog.json` (`4` moves: `step_up_1000`, `step_down_1000`, `step_up_fast_1000`, `step_down_fast_1000`)
- **Predation Duets (Piglet & Teen as Partner B):** `savanna/src/main/resources/assets/antcolonies/duets/african_rock_python.json` (`python_eat_piglet` `consume_tick: 300`; **`python_eat_warthog_teen` `warthog_sow` `size_b: 1.35` vs 10–12b Giant Python `size_a: 1.25`, `consume_tick: 382`**)
- **Makers & Workshop:** `tools/warthog_models.py`, `tools/warthog_anims.py`, `tools/python_piglet_duet.py`, `tools/python_teen_duet.py`, `references/workshop/warthog/versions.html` (`v1`–`v9`), `references/inspiration/warthog.brief.md`

## Scale & Movement Numbers
- **Model dimensions at `1.0×` (`16 px = 1 block`):**
  - **Boar:** `~1.48` blocks long × `~0.98` blocks tall × `~0.68` blocks wide (`23.7 × 15.7 × 10.9 px`)
  - **Sow:** `~1.34` blocks long × `~0.88` blocks tall × `~0.58` blocks wide
  - **Piglet:** `0.91` blocks long × `0.62` blocks tall × `0.36` blocks wide (`14.53 × 9.97 × 5.72 px`)
- **Drawn scale:** Boar `1.0f`, Sow `1.0f`, Piglet `1.0f` (each variant already carries its own exact anatomical proportions at `1.0×`!)
- **Suggested Hitbox (width × height):** Adult Boar/Sow `1.10 × 0.85` blocks; Piglet `0.55 × 0.55` blocks
- **Clip-matched locomotion speeds (`1.0×`, drive via `SteadyController` / `Gaits`):**
  - `walk`: **`1.125 b/s`** (`18.0 px/s` — sturdy brisk warthog amble)
  - `trot`: **`1.875 b/s`** (`30.0 px/s` — iconic **vertical antenna-tail** diagonal trot)
  - `run_flee`: **`3.125 b/s`** (`50.0 px/s` — explosive **vertical antenna-tail** flee sprint!)

## Clips (27 Total — Shared Across Boar, Sow & Piglet)
Every clip includes real 2nd-order damped spring-inertia secondary sway physics baked onto `mane_neck`, `mane_back`, `ear_l`/`ear_r`, and a travelling 3-link whip wave on `tail_1..tail_3`.

| Clip | Length (s) | Loop | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | `3.20` | `true` | Alert breathing, ear radar swivels, relaxed tail swish, blinking tucked eyelids |
| `mood_alert` | `2.00` | `true` | Raised snout, flared dorsal bristle mane, **tail snapped straight up like an antenna** |
| `sniff_grunt` | `1.60` | `false` | Brisk snout root/sniff + grunt jaw bob & ear twitch |
| `ear_flick` | `0.90` | `false` | Quick fly-swat ear shudder & tail flick |
| `drink` | `2.60` | `true` | Wide braced front stance dipping snout to water, ears swiveled back on predator watch |
| `walk` | `0.60` | `true` | `1.125 b/s` (`18.0 px/s`) sturdy zero-slide amble |
| `trot` | `0.48` | `true` | `1.875 b/s` (`30.0 px/s`) diagonal trot with **vertical antenna tail** & whipping plume |
| `run_flee` | `0.42` | `true` | `3.125 b/s` (`50.0 px/s`) explosive flee sprint with **vertical antenna tail** |
| `kneel_down` | `0.70` | `hold` | Drops cleanly onto dark calloused front carpal kneeling pads |
| `kneel_graze` | `2.20` | `true` | **Signature warthog kneeling graze** on front carpal pads, snout rooting earth |
| `kneel_up` | `0.70` | `false` | Pushes cleanly back up to standing stance |
| `graze_stand` | `2.20` | `true` | Standing grass/root graze (Piglet & quick grazing) |
| `wallow_down` | `0.85` | `hold` | Drops heavily onto side into mud pit |
| `wallow_roll` | `2.00` | `true` | Side-to-side mud wallow roll (swap texture to `warthog*_mud.png` here!) |
| `wallow_up` | `0.95` | `false` | Stands up + brisk full-body mud-shake shudder |
| `rest_down` | `0.85` | `hold` | Lies down for shade/burrow rest |
| `rest` | `3.20` | `true` | Calm resting/sleeping loop (eyes closed, slow flank breathing) |
| `rest_up` | `0.85` | `false` | Rises smoothly to standing |
| `tusk_gore` | `0.90` | `false` | Explosive low-head upward tusk hook (hit around **tick `8` [`0.40 s`]**) |
| `threat_charge` | `1.10` | `false` | Pawing earth + short defensive charge burst with flared mane & tusks |
| `death` | `1.05` | `hold` | Collapses onto side (`death_down` `0.65 s` from resting/kneeling) |
| `step_up_1000` | `1.10` | `hold` | 1-block walk ledge hop (`block_moves/warthog.json`) |
| `step_down_1000` | `1.10` | `hold` | 1-block walk ledge drop |
| `step_up_fast_1000` | `0.80` | `hold` | 1-block trot/flee fast ledge leap |
| `step_down_fast_1000` | `0.80` | `hold` | 1-block trot/flee fast ledge drop |
| `caught_by_python` | `18.00` | `hold` | **Partner B of `python_eat_piglet` duet** (`duets/african_rock_python.json`, `consume_tick = 300` / `15.00 s`) |
| `caught_by_giant_python` | `23.00` | `hold` | **NEW — Partner B of `python_eat_warthog_teen` duet** (`duets/african_rock_python.json`, `warthog_sow` `size_b = 1.35` for Claude's `TEEN` stage vs 10–12b River Giant Python `size_a = 1.25`, `consume_tick = 382` / `19.10 s`, exact throat-plane `scaleZ` clipping w/ `0/124` dorsal poke-through) |

## Special Bones (for Java / Renderer)
- **Head look:** `head` (optionally split `35%` onto `neck`; damp during `kneel_graze`, `wallow_roll`, `tusk_gore`, and `caught_by_python`)
- **4-Tier AI Bristle Mane (`mane_neck`, `mane_back`):** Articulated secondary-sway dorsal mane spines (107 bristle strands on Boar)
- **3-Bone Antenna Whip Tail (`tail_1 -> tail_2 -> tail_3`):** Snaps straight vertical in `trot`, `run_flee`, and `mood_alert`
- **Sculpted Recessed Eye Sockets (`eye_l/r`, `pupil_l/r`, `lid_l/r`, `brow_l/r`):** Tucked eyelids (`lid_l/r`) close smoothly on blinks, `rest`, and `limp`; live gaze supported on `pupil_l/r`
- **Sealed 3D Mouth & 2-Part Tongue (`jaw`, `tongue_1`, `tongue_2`)**

## Verification
- [x] `body_plan.py check` passed (**35/35 OK**, `warthog: OK`, `warthog_piglet: OK`) & box budgets clean (`Boar 306/350`, `Sow 225/250`, `Piglet 152/250`, `0` face clashes)
- [x] `model_parts.game_faces()` applied on export (`write_assets(..., faces=True)`)
- [x] All 6 Dry + Mud PNGs verified `100%` solid opaque RGB (`0` unmapped/transparent face pixels)
- [x] Offline `clip_check.py warthog "*" --switches --fresh`: **`0 / 26` clips flagged, `0 / 104` clip switches flagged**
- [x] Offline `clip_check.py african_rock_python --duet` (`python_eat_piglet`): **`0` flagged**, `0 / 95` Act 5 top poke-through ticks, `0.02–0.04 px/tick` piglet walk slide, `consumed@300`
- [x] `duets.py --check`: all 4 duet species `OK` (`african_rock_python` fp `746167c612a7f2b7`)
- [ ] In-game `game_compare.py` & 3-angle frame check (once `WarthogEntity` exists in `savanna`)

## Notes for Java
- **Iconic Behaviors:**
  - **Kneeling graze:** Transition `standing` -> `kneel_down` -> `kneel_graze` -> `kneel_up` on dry grass/roots (warthogs graze on their dark calloused front knees!).
  - **Mud wallowing:** Swap texture from `warthog*.png` -> `warthog*_mud.png` after `wallow_roll`; dry/rub off over time or after `wallow_up` mud shake.
  - **Antenna-tail flight:** Use `trot` (`1.875 b/s`) and `run_flee` (`3.125 b/s`) whenever fleeing lions/pythons or darting into burrows — the vertical antenna tail makes sounders instantly readable from across the savanna!
  - **Python Predation Duet (`python_eat_piglet`):** When an adult `AfricanRockPythonEntity` ambushes a `WarthogEntity` piglet (`warthog_piglet`), run `duets/african_rock_python.json` (`python_eat_piglet`, `360` ticks / `18.00 s`). At **`consume_tick = 300` (`15.00 s`)**, `consume_b: true` tells `Duets.java` to **consume/discard Partner B (no carcass drop)** while Partner A finishes Act 6 (`ticks 300..360`: concertina push waves + `65°` jaw-realigning gape yawn + lasting `1.66×` midbody stomach bulge)!
