# Handoff Card: African Impala

- **Status:** Ready for Java | Approved by user 2026-12-04 (head v10, body v11, paint v13, Stage 4 clips) | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:impala`) | **Family:** `upright_four_legs`
- **Maker:** `tools/impala_models.py` (model, paint, body plan, block moves; run `python tools/impala_models.py game`) + `tools/impala_anims.py` (clips). Never hand-edit the exported files.

## Asset Paths
- **Geo (one shared 34-bone rig, same bone names in all three):**
  - Ram (male, horned): `assets/antcolonies/geo/entity/impala.geo.json` (205 boxes, 512×256)
  - Ewe (female, hornless): `assets/antcolonies/geo/entity/impala_female.geo.json` (183 boxes, 512×256)
  - Fawn: `assets/antcolonies/geo/entity/impala_fawn.geo.json` (183 boxes, 256×256)
- **Textures: two coats per form, pick one at random on spawn and keep it saved (the user chose "both, random"):**
  - Look A (natural tan-cinnamon three-tone): `impala.png`, `impala_female.png`, `impala_fawn.png`
  - Look B (sunlit golden-tan): `impala_golden.png`, `impala_female_golden.png`, `impala_fawn_golden.png`
  - Same UV layout for A and B, so the coat is only a texture swap.
- **Animations:** `assets/antcolonies/animations/entity/impala.animation.json` (23 clips, shared by all three geos)
- **Carcass:** `assets/antcolonies/animations/entity/impala_carcass.animation.json` (`carcass`, the last frame of `death`)
- **Body plan:** `assets/antcolonies/body_plans/impala.json` (registered in `body_plans/index.json`)
- **Block moves:** `assets/antcolonies/block_moves/impala.json` (`up`, `down`, `up_fast`, `down_fast`)

## Scale & Movement Numbers
- **Drawn scale:** `MODEL_SCALE = 1.0` for all three geos (16 px = 1 block; the fawn is modelled small, not scaled down). Do not scale the fawn geo again in Java.
- **Model size (W × H incl. horns × L):** Ram `0.78 × 2.48 × 1.63` b, Ewe `0.67 × 1.80 × 1.53` b, Fawn `0.57 × 1.25 × 0.93` b.
- **Suggested hitbox (width × height):** Ram `0.9 × 1.6`, Ewe `0.8 × 1.5`, Fawn `0.6 × 1.0` (horns left outside the box, like the buffalo).
- **Clip-matched speeds (at clip speed 1.0):** `walk` 1.25 b/s, `trot` 2.50 b/s, `gallop` 4.00 b/s, `pronk` 3.50 b/s. Gait order and ranges are in the body plan (`gaits`: walk → trot from 28 px/s → gallop from 60 px/s; `pronk` is its own gait, not in the order).

## Clips
| Clip | Length (s) | Loop | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | 4.00 | `true` | Breathing, look-around, double blink ~tick 27, independent radar ears, fly-flick tail ~tick 54 |
| `mood_alert` | 2.40 | `true` | Tall sentry stance, ears locked forward, slow scan |
| `ear_flick` | 0.90 | `false` | Starts/ends on idle pose; fire every few seconds over `idle` |
| `snort_alarm` | 1.15 | `false` | Alarm snort peak tick ~13 (sound), right forehoof stamp lands tick ~14 (thud), tail flared. Herd alarm before `pronk`/`gallop` |
| `walk` | 1.00 | `true` | 20 px/s; scale with speed |
| `trot` | 0.65 | `true` | 40 px/s |
| `gallop` | 0.60 | `true` | 64 px/s, ears pinned |
| `pronk` | 0.80 | `true` | 56 px/s; signature stotting bound, airborne ticks ~5–14, white rump tail flared. Use for flee bursts / predator display |
| `graze_down` | 0.75 | `hold` | Posture `grazing` down |
| `graze_loop` | 2.60 | `true` | Nibble jaw/tongue, ears swivel backward listening |
| `graze_up` | 0.75 | `false` | Posture `grazing` up, ends on idle |
| `drink` | 3.20 | `false` | Self-contained: dips 0–0.68 s, laps to ~2.5 s with a wary ear-perk ~1.5 s, rises by 3.2 s. Starts and ends on idle — play once per sip |
| `rest_down` | 1.20 | `hold` | Front knees fold first, then hind |
| `rest` | 3.60 | `true` | Lying, cud chew, blinks |
| `rest_up` | 1.15 | `false` | Hind end up first, then front |
| `horn_butt` | 0.85 | `false` | Ram only (works on all rigs, but only the ram has horns). Hit on tick `8` |
| `spar_lock` | 2.40 | `false` | Ram rut wrestle: drops into locked horns, two shoves, springs back up. Starts/ends on idle; chain with `horn_butt` |
| `death` | 1.15 | `hold` | Collapse onto left flank from standing |
| `death_down` | 0.90 | `hold` | Collapse from `rest` |
| `step_up_1000` | 1.25 | `hold` | Walk climb of one full block |
| `step_down_1000` | 1.25 | `hold` | Walk step down one full block |
| `step_up_fast_1000` | 0.80 | `hold` | Coiled spring-vault onto the block (from trot/gallop) |
| `step_down_fast_1000` | 0.85 | `hold` | Edge spring, drop and landing cushion (from trot/gallop) |

- **Postures (body plan):** `standing` (hold `idle`), `grazing` (`graze_down` → `graze_loop` → `graze_up`), `lying` (`rest_down` → `rest` → `rest_up`).

## Special Bones (for Java / Renderer)
- **Head look:** `head` (neck chain `neck_base` → `neck_mid` → `head`) | **Mouth:** `jaw` (+ `tongue`) | **Extra layers:** eyelids `lid_l`/`lid_r` (position-driven blinks), pupils `pupil_l`/`pupil_r`, ears `ear_l`/`ear_r`, horns `horns` (empty on ewe/fawn geos), tail `tail_base` → `tail_tip`.
- **Legs (body plan `legs`):** `l1/r1` = `leg_f?_upper → _fore → _cannon → _hoof`; `l2/r2` = `leg_h?_thigh → _gaskin → _cannon → _hoof`.

## Verification
- [x] `body_plan.py check` — `impala: OK`; boxes Ram 205 / Ewe 183 / Fawn 183 (under 250), `0` face clashes on all three
- [x] `game_faces=True` applied on export
- [x] `clip_check.py impala "*" --switches --fresh` — **0 of 23 clips flagged, 0 clip changes flagged**; also clean on `--model impala_female` and `--model impala_fawn`
- [ ] In-game `game_compare.py` & 3-angle frame check (once the entity exists)

## Notes for Java
- **Coats:** roll Look A or Look B once at spawn (50/50), save it in NBT, and pass it to the fawn's adult form when it grows up if you want families to match.
- **Block moves:** use `block_moves/impala.json` like the buffalo: `up`/`down` from walk or idle, `up_fast`/`down_fast` from trot or gallop. Only size `1.0` is exported (the fawn plays the same clips; it is drawn small, so climbs look a little big on it, which is fine for a first pass — ask Neon for fawn-size moves if needed).
- **`drink` and `spar_lock` are one-shots** that start and end on the standing pose (not loops), so they blend cleanly from and back to `idle`. Replay `drink` for a longer drinking bout.
- **`feet_up_ok`** in the body plan lists `pronk`, `rest*`, `death*` and `snort_alarm` (right forehoof) as clips where lifted feet are on purpose.
- **Behaviour ideas from the brief:** `snort_alarm` → herd `pronk` when a lion/leopard is spotted; rams `horn_butt`/`spar_lock` each other in the rut; grazers keep ears back in `graze_loop` and switch to `mood_alert` on a threat.
