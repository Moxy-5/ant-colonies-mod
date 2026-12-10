# Handoff Card: African Rock Python (*Python sebae*)

- **Status:** Ready for Java (**Constrict Zero-Skid SnakeRail Remake + `python_eat_warthog_teen` 10–12b River Giant Duet Approved 2026-12-03**) | Approved workshop version: `v10` + `24` Overhauled Solo Clips (incl. remade zero-skid 3D SnakeRail `constrict_in`/`constrict`/`constrict_out` + `sleep_in`/`sleep`/`sleep_out`) + **`2` Predation Duets (`python_eat_piglet` `18s` & `python_eat_warthog_teen` `23s`)** | Branch: `neon/studio`
- *(Claude, 2026-12-10, `claude/python-eats-warthogs`: the game's clip file holds the 21 clips as first approved in the game plus the five new ones below, `hunt_piglet_swallow`, `hunt_teen_swallow`, `sleep_in`, `sleep`, `sleep_out`; the remake of the other 21 described in this card waits on `neon/studio`. The hunt is planned in `docs/plans/python-hunt.md`.)*
- **Mod & ID:** `savanna` (`antcolonies:african_rock_python`) | **Family:** `legless` *(first snake & first legless-family animal)*

## Asset Paths
- **Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/african_rock_python.geo.json` (`41` bones, `294 / 400` boxes, `61` slanted, `512×256` UV, `game_faces=True`, `0` face clashes)
- **Textures (100% solid opaque RGB, `BoneMeshTexturesTest`-compliant):**
  - **Look A (Savanna Adult / Juvenile):** `savanna/src/main/resources/assets/antcolonies/textures/entity/african_rock_python.png` (warm olive-khaki ground, espresso-chocolate dorsal saddles with luminous golden-ochre halos, iconic *Python sebae* spearhead crown + dark postocular eye mask + subocular cheek teardrop, golden-amber cat-slit eyes, Deep Crimson Vault mouth, dark plum-to-obsidian forked tongue)
  - **Look B (Ancient River Giant, `>= 10.0` blocks / `>= 1.25×`):** `savanna/src/main/resources/assets/antcolonies/textures/entity/african_rock_python_giant.png` (weathered river-moss olive-slate saddles, antique-bronze halos, pale battle-scar speckles, fiery-copper predator eyes)
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/african_rock_python.animation.json` (`26` clips: **`24` solo** + `hunt_piglet_swallow` + `hunt_teen_swallow` duets)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/african_rock_python.json` (registered in `body_plans/index.json`; includes `postures.sleeping`, `alert_hiss -> strike_lunge` switch, `duets.python_eat_piglet`, and `duets.python_eat_warthog_teen`)
- **Duet table:** `savanna/src/main/resources/assets/antcolonies/duets/african_rock_python.json` (`2` duets: `python_eat_piglet` `360` ticks / `18.00 s` `consume_tick: 300`, and **`python_eat_warthog_teen` `460` ticks / `23.00 s` `size_a: 1.25` vs `warthog_sow` `size_b: 1.35` `consume_tick: 382`**, fp `76f8ed5e01203c1e`)
- **Makers & Labs:** `tools/african_rock_python_models.py`, `tools/african_rock_python_anims.py`, `tools/python_piglet_duet.py`, `tools/python_teen_duet.py`, `tools/motion_kit.py` (`serpenoid_slither()`), `tools/model_parts.py` (`snake_eye()`, `paint_snake_eye()`), `tools/python_eye_lab.py`, `tools/python_mouth_lab.py`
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

## Clips (24 Solo + 1 Duet = 25 Total)
| Clip | Length (s) | Loop | `RailedBody` | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|---|
| `idle` | `7.20` | `true` | Yes | **Overhauled 2-beat living idle:** steady `scaleX` rib breathing, curious ground scent-dip + stereo tongue flick, right horizon scan + quick air-taste (`RailedBody`-safe 3-axis head/neck!) |
| `coil_in` | `4.40` | `false` | No | **Rebuilt 100% pure zero-skid head-led rail:** relaxed head tastes ground, sweeps lazily into a wide loose sun-basking oval (`~2.6 × 2.2 b`) and perches chin atop its outer shoulder facing outward (zero turret recoil, `0.41 px` max tick skid!) |
| `coil_rest` | `9.60` | `true` | No | **Awake Casual Sun-Bask / Pet Lounge (3 living beats):** deep basking breaths, curious pet peek (`+2.2 px` lift + friendly head-tilt + lazy tongue flick at `4.30 s`), cozy shoulder snuggle & tail-tip shift (`-2.33 px` head clearance) |
| `coil_out` | `5.20` | `false` | No | **100% pure zero-skid head-led exit:** waking tongue flick, lazy slide off shoulder over South rim (`+5.0 px` bridge drape), pours straight onto `idle`'s exact S-curve |
| `sleep_in` | `4.40` | `false` | No | **NEW — 100% pure zero-skid head-led cinnamon-roll sleep entry:** head tastes dirt, sweeps calmly around into a compact tight round bun (`~2.15 b`), tucks dead-flat inside the cozy center pocket, pupils narrow to sleep slits (`0.55`), settling sigh |
| `sleep` | `10.00` | `true` | No | **NEW — Deep Cinnamon-Roll Sleep loop:** head melted dead-flat inside cozy center pocket (`-2.14 px` clearance), **narrow calm slit pupils (`0.55`)**, **ZERO tongue flicks, ZERO head lifts**, 3 slow heavy rib-cage breaths + dead-weight micro-sigh |
| `sleep_out` | `5.00` | `false` | No | **NEW — 100% pure zero-skid center-pocket wake-up:** pupils widen (`0.55 -> 1.00`), waking tongue flick, head **drapes smoothly UP & OVER its own outer coil** (`+5.4 px` bridge arch flattening as tail clears), pours straight onto `idle` |
| `tongue_flick` | `1.35` | `false` | Yes | **Overhauled stereo scent-check:** slight chin rise, expressive left-right head tilt while forked tongue waves `5.6 px` past snout and retracts cleanly (`RailedBody`-safe) |
| `slither_prowl` | `2.80` | `true` | Yes | `1.526 b/s` (`24.41 px/s`) — low flat stealth stalk + `SnakeRail` `rotZ` bank & `scaleX` breathing overlays, dilated pupils, subtle tongue flick |
| `slither` | `2.00` | `true` | Yes | `2.009 b/s` (`32.15 px/s`) — zero-skid Hirose serpenoid ground-track slither + `rotZ` banking roll, rib breath, ambient flick |
| `slither_fast` | `1.25` | `true` | Yes | `2.996 b/s` (`47.93 px/s`) — rapid flight/chase slither + aggressive `rotZ` banking & breathing |
| `swim` | `1.80` | `true` | Yes | Surface-swimming anguilliform wave (`1.1 -> 8.4 px`) + subtle hydrodynamic `rotZ` roll, waterline `4.5 px` |
| `alert_hiss_in` | `1.25` | `false` | Yes | **Threat 1 (Open Ground, `RailedBody`-built):** urgent defensive rear-up into towering S-hook (`0.000°` residual rear tilt via exact 3D matrix cancellation!) |
| `alert_hiss` | `5.60` | `true` | Yes | **Overhauled 2-beat towering S-hook threat (`RailedBody`-safe):** cascading `scaleX` rib flare (`1.135×`), explosive bluff-feint hiss at **exact tick `26` (`1.30 s` — synced to `RockPythonEntity` `CAT_HISS`!)**, asymmetric hood shift + high-alert tongue flick, secondary warning puff |
| `alert_hiss_out` | `1.30` | `false` | Yes | Smoothly lowers forebody & relaxes out of `alert_hiss` back to `idle` |
| `alert_turret_in` | `2.40` | `false` | No | **Threat 2 (Coiled Fortress — Option 3):** Angry Concertina Recoil + Ground-Track Perimeter Tail-Tuck — head snaps high locked on `-Z` with a `26°` hiss-crack while front recoils around anchored midbody and tail glides smoothly around the left perimeter (zero windshield-wiper sweep!) |
| `alert_turret` | `8.00` | `true` | No | **Overhauled 3-beat Coiled Fortress Showpiece (zero repetition!):** Beat 1 deep lung inflation + fierce hiss at **exact tick `22` (`1.10 s` — synced to `CAT_HISS`!)**; Beat 2 asymmetric figure-8 predator weave + tongue flick; Beat 3 low compression + lightning `48°` bluff-strike snap (`6.15 s`) + high guard recovery |
| `alert_turret_out` | `2.60` | `false` | No | **Option 3 Watchful Forward Track-Unspool:** elevated watchful head glides forward over front rim while every segment flows forward through its own spiral groove into `idle` + parting tongue flick |
| `strike_lunge` | `1.45` | `false` | No | **Overhauled bullwhip catapult strike:** rear anchored rock-still (`0.00 px` tail skid), muscular S-spring compression, explosive catapult uncoil + `68°` Deep Crimson Vault gape, **exact bite/hit on tick `10` (`0.50 s`, `"timeline": {"0.5": "hit"}`)**, predatory bite-yank recoil & guard recovery; also verified direct `alert_hiss -> strike_lunge` switch! |
| `constrict_in` | `4.00` | `false` | No | **Remade 100% pure zero-skid 3D SnakeRail spiral wrap:** head flicks tongue, snaps a `52°` crimson bite flash, spirals smoothly UP onto the 2nd saddle tier while every segment glides cleanly through its own track (`0.00 px` ground clip) |
| `constrict` | `6.00` | `true` | No | **Upgraded 3-beat living muscular saddle constriction (`r = 11.4 -> 10.45 px`):** Beat 1 deep exhale-cinch + cascading `scaleX` rib muscle flare (`1.12×`), Beat 2 jaw bite-grip re-clamp (`26°–34°`) & shoulder shift, Beat 3 heavy finishing crush + braced anchor tail (`-1.10 px` head-body clearance, closed loop seam) |
| `constrict_out` | `4.80` | `false` | No | **Remade 100% pure zero-skid gravity-settling SnakeRail unspool:** jaw releases smoothly, head pours off the 2nd tier forward onto `idle`'s exact S-curve with parting scent flick |
| `gape_yawn` | `3.40` | `false` | Yes | **Overhauled asymmetric pterygoid jaw-walk yawn (`RailedBody`-safe):** graceful forebody arch + lung inflation, `70°` Deep Crimson Vault stretch w/ left-then-right jaw realignment, throat-swallow nod, cleanup tongue flick |
| `hunt_piglet_swallow` | `18.00` | `hold` | No | **Partner A of `python_eat_piglet` 6-Act predation duet** (`duets/african_rock_python.json`, partner `warthog_piglet`, `size_a = 1.0`, `size_b = 1.0`): ambush (`0–2.5 s`) -> bite-anchor & throw (`strike_latch` tick `55`) -> tight body-hugging saddle coil w/ 3 exhale squeezes (`constrict_tight` tick `87`, `piglet_limp` tick `155`) -> organic loose-coil release & tongue-flick snout search (`snout_find` tick `193`) -> stationary-prey 9-stroke pterygoid jaw-walk swallow (`swallow_start` tick `209`, **`consume_tick = 300` / `15.00 s`**, `0/95` roof poke-through ticks) -> concertina S-wave push, `65°` jaw-realigning yawn (`jaw_yawn` tick `334`) & lasting `1.66×` midbody stomach bulge! |
| `hunt_teen_swallow` | `23.00` | `hold` | No | **NEW — Partner A of `python_eat_warthog_teen` 6-Act River Giant predation duet** (`duets/african_rock_python.json`, partner `warthog_sow` [Claude's mid-stage `TEEN` warthog], authored at **`size_a = 1.25` [10b Giant] × `size_b = 1.35` [2.15b Teen]** so `±12%` scaling covers **10–12b River Giants** eating `TEEN` warthogs!): ambush (`0–2.8 s`) -> torso-stop `76°->52°` bite-latch (`strike_latch` tick `62`) & 50 Hz follow-the-leader rope-reel forebody throw onto front chest flank (`constrict_tight` tick `119`) -> 4 heavy exhale-cinch squeezes (`teen_limp` tick `202`) -> smooth horizontal-yaw unwind & snout search (`snout_find` tick `245`) -> 12-stroke pterygoid jaw-walk swallow with exact throat-plane `scaleZ` clipping (`swallow_start` tick `261`, `0/124` dorsal roof poke-through, **`consume_tick = 382` / `19.10 s`**) -> 3-wave concertina push, `72°` double-click jaw yawn (`jaw_yawn` tick `427`) & giant `1.94× -> 1.54×` midbody stomach bulge! |
| `death` | `2.20` | `hold` | Yes | **Overhauled cascading dead-weight roll (`RailedBody`-safe):** brief convulsive arch + `42°` crimson gasp, heavy cascading `rotZ` side-roll down the spine into limp dead weight, slack jaw, dilated pupils & lolling forked tongue |

## Postures State Machine (`body_plans/african_rock_python.json`)
Already authored under `postures` for `ClipMap`:
- `standing` -> `idle`
- `coiled` -> `coil_in` / `coil_rest` / `coil_out` (**awake casual sun-basking / ambush / pet lounge** — wide open oval, chin pillowed outward!)
- `sleeping` -> `sleep_in` / `sleep` / `sleep_out` (**NEW deep cinnamon-roll sleep** — compact round bun, head tucked dead-flat inside center pocket, narrow calm slit pupils! Great for midday `SHADE` naps, post-meal naps, and pet sleep!)
- `alert_hiss` -> `alert_hiss_in` / `alert_hiss` / `alert_hiss_out` (use when disturbed on open ground / while travelling; `RailedBody`-safe!)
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
- [x] `body_plan.py check` passed (**40/40 OK**, `african_rock_python: OK`, `warthog_sow: OK`) & box budget checked (**`294 / 400`** boxes, `41` bones)
- [x] `model_parts.game_faces()` applied on export (`write_assets(..., faces=True)`)
- [x] 100% solid opaque RGB textures verified for both `african_rock_python.png` and `african_rock_python_giant.png` (`BoneMeshTexturesTest`-safe)
- [x] Offline `clip_check.py` passed across all **24 solo clips** (incl. remade `constrict_in`/`constrict`/`constrict_out` **`0/3` clips, `0/22` switches flagged**) and **both predation duets** (`python_eat_piglet` & `python_eat_warthog_teen`: **`0` flagged**, `0/124` Act 5 dorsal roof poke-through ticks, `duets.py --check` OK fp `76f8ed5e01203c1e`)
- [x] In-game 3-angle frame check (2026-12-02, Claude: `RockPythonEntity` in `savanna`; still clips `tools/film/rock_python_frames.film`, its moves `tools/film/rock_python_moves.film`)

## Notes for Java (`SnakeRail` / `RailedBody` Overhaul)
- **Built specifically for Fable 5.2's `SnakeRail` / `RailedBody`:**
  - Every `railed()` clip (`idle`, `tongue_flick`, `gape_yawn`, `death`, `alert_hiss*`, `slither*`, `swim`) uses **exact `scaleX`-only cascading rib breathing** (child/parent ratio compensated so head and tail stay `1.000×` and never clash with `RailedBody`'s low-roof `scaleY`), **exact 3D matrix-cancelled forebody pitch** (`0.000°` residual tilt on `body_3..tail_8`), natural `rotZ` banking/death rolls, and full 3-axis `neck_2/neck_1/head` posing when stationary!
  - All existing event ticks are preserved verbatim: `strike_lunge` hit = **tick `10` (`0.50 s`)**, `alert_hiss` `CAT_HISS` = **tick `26` (`1.30 s`)**, `alert_turret` `CAT_HISS` = **tick `22` (`1.10 s`)**.
- **New `sleeping` posture (`sleep_in` / `sleep` / `sleep_out`, `railed = false` like `COIL_*`):**
  - Ready to wire into `RockPythonEntity` / `RockPythonMind` for midday **`Part.SHADE`** deep naps, post-meal naps, or future pet python sleep! Keeps **`coiled` (`coil_in / coil_rest / coil_out`)** cleanly for awake morning `Part.BASK` sun-lounging, ambush waiting, and awake pet lounging!
  - All four transitions (`sleep_in`, `sleep_out`, `coil_in`, `coil_out`) are 100% pure zero-skid rail tracks (`0.4–1.2 px` max tick skid, exact `0.0°` round-trip winding).
- **First `legless` family animal:** `body_plans/african_rock_python.json` has `"family": "legless"` and `"legs": {}` — `Gaits.java` / `SteadyController` drives `slither_prowl` / `slither` / `slither_fast` directly from `gaits`.
- **Two threat stances:** Trigger `alert_hiss` when startled while moving on open ground (`RailedBody`-safe), and `alert_turret` when cornered, guarding a resting spot/nest, or approached while already coiled!
- **Predation Duet (`python_eat_piglet`) & `consume_b` Duet Field:** `duets/african_rock_python.json` uses `"consume_b": true, "consume_tick": 300` (`15.00 s`, fp `a550a7f78895970b`).
- **No mud layer yet:** Add mud mask generation if pythons are wired into `MudCoatLayer` later.
