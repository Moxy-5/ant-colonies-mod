# Handoff Card: African Honey Badger / Ratel (*Mellivora capensis*)

- **Status:** Ready for Java | Approved by user 2026-12-10 (Option A Voxel Head, Real-Anatomy Body, 2 Coats, 23 Verified Clips) | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:honey_badger`) | **Family:** `upright_four_legs`
- **Maker:** `tools/honey_badger_models.py` (model, paint, body plan, block moves; run `python tools/honey_badger_models.py game`) + `tools/honey_badger_anims.py` (23 clips + carcass). Never hand-edit exported assets.

## Asset Paths
- **Geo (32 bones incl. animated `lid_l/r` & `pupil_l/r`, 192/250 boxes, `game_faces=True`, `0` face clashes, `minY = 0.000`):**
  - `assets/antcolonies/geo/entity/honey_badger.geo.json` (`256×256` @ 4 texels/px, 100% opaque RGB)
- **Textures (2 approved coats, identical UV layout — pick on spawn and save in NBT):**
  - **Cape Silver-White (Default, ~75%):** `assets/antcolonies/textures/entity/honey_badger.png` — snow-white forehead crown, grizzled salt-and-pepper cool silver dorsal saddle, gleaming white lateral border stripe, lustrous raven-black coat, ivory digging claws.
  - **Smoky Dark-Morph (~25%, *M. c. cottoni* inspired):** `assets/antcolonies/textures/entity/honey_badger_smoky.png` — heavily grizzled charcoal-pewter saddle with frosty brow and crisp pale border over jet-black fur.
- **Animations:** `assets/antcolonies/animations/entity/honey_badger.animation.json` (**23 clips**)
- **Carcass:** `assets/antcolonies/animations/entity/honey_badger_carcass.animation.json` (`carcass`, frozen final frame of `death`)
- **Body plan:** `assets/antcolonies/body_plans/honey_badger.json` (registered in `body_plans/index.json`)
- **Block moves:** `assets/antcolonies/block_moves/honey_badger.json` (`up`, `down`, `up_fast`, `down_fast`, `lead_ticks = 5`, `rest_ticks = 2`)

## Scale & Movement Numbers
- **Drawn scale:** `MODEL_SCALE = 1.0` (`16 model px = 1.0 block`, `px = 0.0625 b/px`)
- **Model size (L × H × W):** `1.75 × 0.63 × 0.47` blocks (`27.97 × 10.06 × 7.56` model px)
- **Suggested hitbox (width × height):** `0.75 × 0.65` blocks
- **Clip-matched speeds (at clip speed 1.0):**
  - `walk`: **`1.00 b/s`** (`16.0 px/s`) — rolling low-slung mustelid prowl
  - `trot`: **`1.50 b/s`** (`24.0 px/s`) — iconic flagged-tail ratel jog-trot (gait switch from `24.0 px/s`)
  - `run`: **`2.00 b/s`** (`32.0 px/s`) — fearless low-slung bounding charge (gait switch from `42.0 px/s`)

## Clips (23 Solo Clips + Carcass)
| Clip | Length (s) | Loop | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | 3.20 | `true` | Restless scent-sniffing, low breathing, nimble tail sway, independent ear twitches |
| `mood_alert` | 1.80 | `true` | Head raised scanning, fierce scowl brows, tail flagged upright |
| `sniff_ground` | 2.00 | `true` | Low nose-to-dirt scent foraging sweep |
| `walk` | 0.56 | `true` | `16.0 px/s` (`1.00 b/s`), scale speed with `SteadyController` |
| `trot` | 0.48 | `true` | `24.0 px/s` (`1.50 b/s`), signature flagged-tail jog-trot |
| `run` | 0.44 | `true` | `32.0 px/s` (`2.00 b/s`), fearless low-slung bounding charge |
| `snarl_threat` | 1.40 | `true` | Defensive rattle-snarl, wide open fangs, tail curled high over back |
| `bite_lunge` | 0.75 | `false` | Explosive crushing snap; **event `hit` on tick `7` (`0.35 s`)** |
| `dig_burrow` | 0.72 | `true` | Rapid alternating 4-phase excavation (steep `-44°..-58°` downward pickaxe claw plunge, pigeon-toed inward scoop, dirt-flick kickback) |
| `dig_burrow_rhythm` | 1.60 | `true` | Extended living burrow-dig cycle: rapid alternating claw tears → heavy synchronized double-paw bulldoze shove → wide-stance nose-dip hole check & double sniff |
| `hive_raid_swipe` | 0.95 | `false` | Full-body coiled horizontal right-claw side-swipe for smashing beehives / comb; **event `hit` on tick `9` (`0.45 s`)** |
| `eat_honey` | 1.40 | `true` | Head dipped chewing honeycomb with happy tongue licks & tail wag |
| `drink` | 1.80 | `true` | Stretched neck lapping water cleanly |
| `shake_off` | 0.90 | `false` | Vigorous cascading bee-sting / savanna-dust shudder |
| `rest_down` | 2.40 | `hold` | Grounded foot-planted IK crouch → belly flush to dirt → C-curl & tail wrap (`0.0 px` seam to `rest`) |
| `rest` | 4.60 | `true` | Grounded C-curl burrow nap (belly `~0.16 px`, all 4 paws flat on `Y = 0.00`, curled tail on ground, slow breathing + sleepy ear flick) |
| `rest_up` | 1.80 | `false` | Grounded push-up wake-up back to standing `idle` (`0.1 px` seam) |
| `death` | 1.10 | `hold` | Side-roll collapse from standing |
| `death_down` | 0.85 | `hold` | Side-roll collapse from `rest` / `rest_down` (`0.0°` seam match) |
| `step_up_1000` | 1.05 | `hold` | 1-block climb (`up`, `ahead_px = 16.0`) |
| `step_down_1000` | 1.05 | `hold` | 1-block drop (`down`, `ahead_px = 14.5`) |
| `step_up_fast_1000` | 0.75 | `hold` | Fast 1-block climb from trot/run (`up_fast`, `ahead_px = 16.0`) |
| `step_down_fast_1000` | 0.75 | `hold` | Fast 1-block drop from trot/run (`down_fast`, `ahead_px = 14.5`) |

- **Postures (`body_plans/honey_badger.json`):** `standing` (`idle`), `lying` (`rest_down` → `rest` → `rest_up`).

## Special Bones (for Java / Renderer)
- **Head look:** `head` (chain `chest → neck → head`) | **Mouth / fangs:** `jaw`, `tongue` (100% sealed at rest) | **Living Eyes & Expression:** `lid_l`, `lid_r` (position-driven blinks, protective digging squints & closed sleeping/death lids), `pupil_l`, `pupil_r` (position-driven eye saccades & downward tracking inside 360° temple-framed Warm Honey-Amber sockets), `brow_l`, `brow_r`, `ear_l`, `ear_r` | **Tail:** `tail_1 → tail_2 → tail_3`
- **Legs (`legs`):** `l1/r1` = `leg_f?_upper → leg_f?_lower → leg_f?_paw`; `l2/r2` = `leg_h?_upper → leg_h?_lower → leg_h?_paw`.
- **RenderType:** Standard opaque `RenderType.entityCutoutNoCull` or default GeckoLib opaque entity layer (100% opaque RGB PNGs, no translucency needed).

## Verification
- [x] `body_plan.py check`: **`honey_badger: OK`** (`192/250` boxes, `32` bones, `0` face clashes, `minY = 0.000`)
- [x] `model_parts.game_faces()` applied on export (`faces=True`)
- [x] `model_parts.block_moves_behind('honey_badger')`: **`OK`**
- [x] `clip_check.py honey_badger "*" --switches --fresh`: **`0 of 23 clips flagged, 0 of 77 clip changes flagged`** (`blend = 5` ticks)
- [ ] In-game `game_compare.py` & 3-angle frame check (once entity exists)

## Notes for Java
- **Coats:** Roll `honey_badger.png` (Cape Silver, ~75%) or `honey_badger_smoky.png` (Smoky Morph, ~25%) on spawn and persist in NBT.
- **Two Dig Clips Included:** Both `dig_burrow` (tight `0.72 s` rapid alternating excavation — ideal for quick termite/prey digs) and `dig_burrow_rhythm` (`1.60 s` alternating claws → synchronized double-paw shove → nose-dip hole check — ideal for extended burrow digging) are exported, verified, and registered in `checks.switches`.
- **Beehive Raiding Synergy:** Pairs directly with our East African Lowland Honeybees (`antcolonies:honey_bee` + `hanging_beehive` / `cavity_beehive_*`): use `hive_raid_swipe` (hit tick `9`) to tear comb, `shake_off` when stung by `cling_sting` bees, and `eat_honey` to feast on honey/brood!
- **Block Moves:** Use `BlockMoves.of(..., "honey_badger")` with `SteadyController` (`blend = 5` ticks): `up`/`down` from walk/idle, `up_fast`/`down_fast` from trot/run.
