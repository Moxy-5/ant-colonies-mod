# Handoff Card: Martial Eagle (*Polemaetus bellicosus*)

- **Status:** Ready for Java (Parent Nesting, Dead-Grass Lining, Stick-by-Stick Eyrie & Stage 3 Pale Juvenile approved 2026-11-30!) | Approved workshop version: `v9` | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:martial_eagle`) | **Family:** `flier` (first true savanna Flier!)

## Asset Paths
- **Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/martial_eagle.geo.json` (`349/400` boxes, `62` bones, `game_faces=True`)
- **Textures (Shared-Geo):**
  - Adult: `savanna/src/main/resources/assets/antcolonies/textures/entity/martial_eagle.png` (`512x512`, `TEXELS = 2.0`, `scale = 0.50` male / `0.55` female)
  - **Stage 3 Pale Young / Fledged Juvenile (NEW 2026-11-30):** `savanna/src/main/resources/assets/antcolonies/textures/entity/martial_eagle_juvenile.png` (`512x512`, `scale = 0.42`, inherits all `42` clips — snowy-white head/neck/unspotted breast & trousers, frosted silvery-grey scalloped mantle/wings, bright pale snowy-white soaring underwings, warm amber-hazel irises, broad white tail tip!)
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/martial_eagle.animation.json` (`42` clips: `14` flight + `10` perch/ground/death + `4` hare-hunt duet/mantle + **`14` parent nesting, egg brooding, talon food-carry, chick-feeding, stick-building & dead-grass lining clips**)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/martial_eagle.json` (registered in `body_plans/index.json` alongside `martial_eagle_hatchling` & `martial_eagle_brancher`; `31/31` plans OK)
- **Duet table:** `savanna/src/main/resources/assets/antcolonies/duets/martial_eagle.json` (re-synced via `duets.py write martial_eagle`, fp `787db9f1a90a8d05`)
- **Stick-by-Stick Eyrie Build Plan:** `savanna/src/main/resources/assets/antcolonies/nest/eagle_eyrie_build_plan.json` (32 progressive steps with exact per-step `stick_center`, `perch_pos`, `approach_yaw`, `material`, `gather_clip`, `carry_clip`, `place_clip`, `place_tick`, `carried_prop`)
- **Makers:** `tools/martial_eagle_models.py`, `tools/martial_eagle_anims.py`, `tools/eagle_hare_duet.py` (plus reusable bird systems `bird_beak`, `bird_eye`, `bird_talon_foot`, `feather_fan`, `feather_grain` in `tools/model_parts.py` and `wing_cycle`, `soar_bank`, `head_stabilize`, `bird_look`, `biped_bird_gait` in `tools/motion_kit.py`)

## Scale & Movement Numbers
- **Drawn scale:** `0.50` (`32` model px = `1` real block; `px = 0.03125` blocks/px at size `1.0`). Female Martial Eagles are ~10% larger (`scale ~0.55`, male `0.50`, fledged juvenile `0.42`).
- **Real in-game dimensions (at `scale = 0.50`):**
  - Perched standing height: `~1.25` blocks (`40.0 px`), shoulder width `~0.62` blocks (`19.8 px`).
  - Soaring wingspan: `~3.32` blocks (`106.2 px` wingtip-to-wingtip), body length `~1.55` blocks (`49.6 px`).
- **Suggested Hitbox (width x height):** perched `0.70 x 1.20` blocks; soaring `1.10 x 0.70` blocks (wings overhang visually like a real raptor).
- **Clip-matched ground speeds (in `body_plans/martial_eagle.json` `gaits` + `checks.walks`):**
  - `walk`: `17.188 px/s` (`0.537` blocks/s at size `1.0`), `from: 0.0`, `min: 0.5`, `max: 1.6`, `change.hop: 0.37 s`.
  - `hop`: `25.385 px/s` (`0.793` blocks/s at size `1.0`), `from: 21.0 px/s`, `min: 0.6`, `max: 1.8`, `change.walk: 0.06 s`.
- **Body controller blend:** **`8` ticks (`0.40 s`)** via `new SteadyController<>(this, "body", 8, ...)` — verified `0/34` switches flagged at 8 ticks!

## Clips (28 Total)
| Clip | Length (s) | Loop | Category | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|---|
| `perch_idle` | `4.8` | `true` | `perch` | Saccadic avian scanning, curious head-tilts, natural blinks, gripping branch (`y=0, r=1.8, z=-1.6`) |
| `perch_alert` | `2.0` | `true` | `perch` | Prey spotted below: athletic crouch lean, raised occipital crest, fierce predator brow glare |
| `perch_call` | `1.8` | `false` | `perch` | Territorial whistle: head throws skyward, beak opens wide showing tongue; sound hook at tick `7` (`0.35 s`) |
| `perch_preen` | `3.2` | `false` | `perch` | Curls neck to left wing coverts, nibbles plumage 3x (`0.8–2.4 s`), settles back to rest |
| `perch_rouse` | `2.2` | `false` | `perch` | Classic eagle feather-rouse: crest puffs, brisk wing/tail shake (`0.5–1.6 s`), sleek settle |
| `idle` | `3.6` | `true` | `land` | Ground standing sentinel (`0.00 px` flat contact), saccadic scanning & blinks |
| `walk` | `1.0` | `true` | `land` | Proud bipedal IK ground strut (`17.19 px/s`, `0.00 px` clip, hitched folded wingtips, head-bob); `Gaits` #1 |
| `hop` | `0.65` | `true` | `land` | Bounding two-footed ground hop-run (`25.39 px/s`); takeoff tick `6`, landing tick `11`; `Gaits` #2 |
| `eat_tear` | `2.2` | `false` | `land` | Braces feet over carcass, plunges beak down, clamps (tick `9`), rips sharply upward (tick `13`), swallows |
| `takeoff` | `1.2` | `false` | `air` | Crouch coil -> leap & tucked-cape-to-spread unfold (`BUGS 513`, Claude's fix intact!) -> launch beat into `fly_climb`/`fly_flap` |
| `fly_climb` | `1.05` | `true` | `air` | **NEW (2026-11-29):** Heavy nose-up (`~21°`) climbing wingbeats with wide lift tail (`wing_wave` verified) — use for `Phase.CLIMBING`! |
| `fly_flap` | `1.0` | `true` | `air` | Deep majestic level wingbeats with outer-primary wrist whip lag (`wing_wave` verified) & gimbal-leveled head |
| `soar_glide` | `4.0` | `true` | `air` | **UPGRADED (2026-11-29):** Visibly alive thermal ride from ground view — upturned slotted wingtip flex, asymmetric thermal breath, active twisting/fanning rudder tail & ground scans |
| `glide_fast` | `2.4` | `true` | `air` | **NEW (2026-11-29):** Sharper swept M/W tucked gull-wing cruise with narrowed blade tail — use when flying straight between thermals or `Phase.GOING_HOME`! |
| `bank_left` | `2.0` | `true` | `air` | **POLISHED (2026-11-29):** `-19°` left thermal bank with tucked inside wing, active rudder tail & level gaze into turn |
| `bank_right` | `2.0` | `true` | `air` | **POLISHED (2026-11-29):** `+19°` right thermal bank with tucked inside wing, active rudder tail & level gaze into turn |
| `glide_scan` | `4.4` | `false` | `air` | **NEW (2026-11-29):** Long two-sided hunting search while gliding — slows w/ fanned tail & alula, rocks left peeking steeply down (`+36–40°`), checks below, rocks right w/ crisp avian saccades, settles flush to `soar_glide(0)`! |
| `glide_flap_burst` | `2.1` | `false` | `air` | **NEW (2026-11-29):** 2 lazy cruise maintenance wingbeats starting & ending flush in `soar_glide(0)`; `wingBeat()` sound ticks `10` (`0.50 s`) & `26` (`1.30 s`) |
| `glide_gust` | `1.8` | `false` | `air` | **NEW (2026-11-29):** Savanna crosswind wobble — asymmetric wing-tip flex/dip + wide twisted tail flare recovery, head gimbal-locked steady, flush to `soar_glide(0)` |
| `glide_call` | `1.8` | `false` | `air` | **NEW (2026-11-29):** Mid-air territorial sky whistle (beak wide open, crest flared, slight wing dip), flush to `soar_glide(0)`; `call()` sound hook at tick `7` (`0.35 s`, same as `perch_call`) |
| `stoop_dive` | `1.4` | `true` | `air` | High-speed `+20°` nose-down hunting stoop with M-delta swept wings (`0` midline crossings) |
| `stoop_strike` | `1.1` | `false` | `air` | Starts flush from `stoop_dive`; flares wings & shoots talons wide forward, **strike/grab at tick `10` (`0.50 s`)** |
| `land_flare` | `1.2` | `false` | `air` | Stall-braking flare -> touchdown -> spread wings fold back along flanks (`TUCK`, `BUGS 513`) before cape swap -> perch settle |
| `duet_snatch` | `5.0` | `false` | `air` | Eagle part of `eagle_snatch` hare-hunt duet (`tools/eagle_hare_duet.py`) |
| `mantle` | `4.0` | `true` | `land` | Mantling with spread wings over a fresh scrub-hare kill |
| `mantle_feed` | `2.4` | `false` | `land` | Tearing & feeding under mantled wings |
| `mantle_takeoff` | `1.2` | `false` | `air` | Lifting off directly from a mantled kill into `fly_climb`/`fly_flap` |
| `nest_sit_down` | `1.4` | `false` | `land` | **NEW (2026-11-30):** Lowers into straw cup, shuffles brood patch side-to-side over egg, fluffs wing capes -> flush to `nest_incubate(0)` |
| `nest_incubate` | `4.8` | `true` | `land` | **NEW (2026-11-30):** Cozy egg-brooding loop (`hip_y -9.2 px`, `body +40°`), fluffed capes, breathing, watchful horizon scans & soft blinks |
| `nest_egg_turn` | `2.8` | `false` | `land` | **NEW (2026-11-30):** Starts & ends flush at `nest_incubate(0)`; rises slightly, hooks/rolls Style A egg twice with beak (`ticks 20 & 29`), shimmies back down |
| `nest_stand_up` | `1.3` | `false` | `land` | **NEW (2026-11-30):** Starts flush at `nest_incubate(0)`, lifts cleanly back to `idle(0)` with subtle feather settle |
| `fly_carry_flap` | `1.1` | `true` | `air` | **NEW (2026-11-30):** Heavy laboring wingbeats (`wing_wave` verified) with legs hung cleanly DOWN beneath belly (`~12 px` below body, zero tail clip) clutching prey in talons |
| `glide_carry` | `2.8` | `true` | `air` | **NEW (2026-11-30):** Homeward glide carrying prey in lowered clenched talons with gentle load pendulum sway & wide lifting tail |
| `land_carry` | `1.3` | `false` | `air` | **NEW (2026-11-30):** Heavy eyrie approach flare swinging talons forward -> releases prey onto eyrie floor at **`drop_tick = 15` (`0.75 s`)** with `BUGS 513` wing fold -> `idle(0)` |
| `nest_feed_chick` | `3.0` | `false` | `land` | **NEW (2026-11-30):** Tears bite from prey at feet (`tear_tick = 11` / `0.55 s`), leans to begging chick height (`~14.4 px`), tilts beak sideways (`+28°` roll) & passes morsel at **`transfer_tick = 36` (`1.80 s`)** -> `idle(0)` |
| `stick_gather` | `2.2` | `false` | `land` | **NEW (2026-11-30):** Curious head-tilt, bows low to ground `eagle_stick`, clamps beak at **`grab_tick = 20` (`1.00 s`)**, brisk weight-test lift -> `idle(0)` |
| `fly_carry_stick` | `1.05` | `true` | `air` | **NEW (2026-11-30):** Steady homeward flight (`wing_wave` verified) carrying crooked acacia stick horizontally across clamped beak (`jaw 8°`, streamlined tucked legs) |
| `nest_place_stick` | `2.8` | `false` | `land` | **NEW (2026-11-30):** Bows low over eyrie rim, weaves/wedges stick twice, releases at **`place_tick = 38` (`1.90 s`)** -> **`eagle_eyrie[build] + 1`** -> tap-checks & rises to `idle(0)` |
| `grass_gather` | `2.4` | `false` | `land` | **NEW (2026-11-30):** Bows into dry savanna grass, clamps (`bite_tick = 14`), gives 2 snappy root-yanks (**`pluck_tick = 26` / `1.30 s`**), shakes dirt & rises with golden `eagle_grass_tuft` in beak |
| `fly_carry_grass` | `1.05` | `true` | `air` | **NEW (2026-11-30):** Brisk buoyant flight (`wing_wave` verified) carrying golden dead-grass tuft streamlined in clamped beak (`jaw 6°`, tucked legs) |
| `nest_place_grass` | `2.8` | `false` | `land` | **NEW (2026-11-30):** Bows into eyrie center bowl, drops golden grass at **`place_tick = 24` (`1.20 s`)** -> **`eagle_eyrie[build] + 1`** -> 2 cozy beak-patting dabs & wiggle -> `idle(0)` |
| `death` | `1.4` | `hold` | `land` | Natural ground collapse (`0.00 px` ground clip), eyelids shut, relaxed wings |

## Special Bones (for Java / Renderer)
- **Dual-Wing Architecture (ZERO Java work needed!):** Both folded capes (`wing_fold_left/right` + `wing_fold_tip_*`) and spread soaring wings (`wing_upper_* -> wing_fore_* -> wing_hand_* -> wing_tips_* + alula_*`) live in the single `.geo.json` (`349/400` boxes). **Every clip sets their `scale` channels directly (`[1,1,1]` vs `[0,0,0]`)**, and `takeoff` / `land_flare` cross-scale them mid-beat!
- **Head look / `Attention`:** `head` (plus `neck_1`, `neck_2` for soft distributed tracking; see `head_player` list in `body_plans/martial_eagle.json`).
- **Expressive face bones:** `brow_left/right`, `eye_left/right`, `pupil_left/right`, `ulid_left/right`, `lid_left/right`, `crest_c/left/right`, `jaw`, `tongue`.
- **Talon grip / carried prey socket:** `leg_foot_left` & `leg_foot_right` (when flying with small savanna prey like monitor/hare/cub, hang prey cleanly beneath the clenched ankles!).

## Verification
- [x] `body_plan.py check` OK & box budget checked (`349/400` large animal, `62` bones)
- [x] `model_parts.game_faces()` applied automatically on export (`faces=True`)
- [x] `clip_check.py --gait-changes --write` populated `walk <-> hop` matching-footfall switch moments (`0.37 s`, `0.06 s`)
- [x] Offline `clip_check.py` (all 18 clips + `wing_wave` + `perch` + `air` + `hidden_at_rest: tongue -0.1`) & `--switches` (`0/34` flagged!) passed
- [x] In-game 3-angle frame check (2026-11-29, `tools/film/martial_eagle_frames.film`: every clip, the homecoming and the hunt; the wings' swap at takeoff and landing popped in a tick or two, BUGS 513: since 2026-11-29 `takeoff` and `land_flare` lay the spread wings back along the body (`TUCK`) and swap over about 4 ticks)

## Notes for Java (`EagleMind.java` & `MartialEagleEntity.java` Wiring)
- **Alive Flight Wiring (2026-11-29):** Add 6 new `DOING` bytes to `MartialEagleEntity.DOING_CLIPS` (`CLIMB = "fly_climb"`, `GLIDE_FAST = "glide_fast"`, `GLIDE_SCAN = "glide_scan"`, `GLIDE_FLAP = "glide_flap_burst"`, `GLIDE_GUST = "glide_gust"`, `GLIDE_CALL = "glide_call"`):
  1. **`Phase.CLIMBING`:** play `fly_climb` instead of flat `fly_flap` (right after `takeoff`, `mantle_takeoff`, or a missed `stoop_strike`), so the climb to thermal height has steep nose-up climbing beats (`wingBeat()` every ~21 ticks).
  2. **Straight cruise / `GOING_HOME`:** when flying straight toward a distant thermal (`d > radius + 6.0` in `thermalAim()`) or on a straight planned flight in `Phase.GOING_HOME`, use `glide_fast` when not banking (`|turning| < 0.4`)!
  3. **Mid-glide life during `Phase.SOARING` (exact same pattern as perched `perch_preen`/`perch_rouse`/`perch_call`!):** while straight-gliding in `SOAR` (not banking), fire a random mid-glide one-shot every ~5–10 s (`100–200` ticks), weighted toward **`glide_scan`** (longest & liveliest while hunting for hares!), plus **`glide_flap_burst`** (`wingBeat()` at `clipTick() == 10` and `26`), **`glide_gust`**, and occasional **`glide_call`** (`call()` at `clipTick() == 7`). Let the one-shot play out (`!e.doingDone()`) before returning to `SOAR`/`bank()`, or cut cleanly into `STOOP`/`LAND` if needed (all switches verified at `BLEND = 8`!).
- Use `SteadyController<>(this, "body", 8, ...)` so blends match the verified 8-tick offline check (and `Gaits` from `BodyPlans.gaitsOf("martial_eagle")` for `walk`/`hop` ground locomotion).
- Visible bounds in `martial_eagle.geo.json` are set generously (`4.0 x 2.4` blocks) so soaring wingtips never frustum-cull near screen edges.
- `perch_*` clips align the eagle's gripping talons onto a horizontal branch top at `y = 0.00` (centered around `z = -1.6 px` = `-0.05` blocks) — snapping perched entities directly onto acacia branch tops will look dead-on!
