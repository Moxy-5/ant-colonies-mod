# Handoff Card: African Cheetah

- **Status:** Ready for Java | Approved by user 2026-12-14 (Stage 1 v5, Stage 2 Option C, Stage 3/4 Paint, Stage 5 1200fps Gallop + 4 Curved Fangs + Extendable Claws, Cheetah vs. Impala Speed-Adaptable Hunting Duets w/ 5s Neck-Bite Hold) | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:cheetah`) | **Family:** `upright_four_legs`
- **Biome Focus:** Golden Grass Plains (`antcolonies:dry_savanna`) exclusive high-speed open-plains predator
- **Makers (never hand-edit exported files):**
  - `python tools/cheetah_models.py game` — Option C Athletic Hero 39-bone geo + Classic & Rare King Cheetah `256×256` textures
  - `python tools/cheetah_anims.py game` — 20 solo clips + `cheetah_carcass` + `body_plans/cheetah.json` + `block_moves/cheetah.json`
  - `python tools/cheetah_impala_duet.py game` — 3 speed-adaptable Cheetah vs. Impala hunting leap & 5s neck-bite duets (`cheetah_hunt_sprint`, `cheetah_hunt_canter`, `cheetah_hunt_stalk`) + Impala `dead` hold clip + baked `duets/cheetah.json`

## Asset Paths
- **Geo (`39` bones, `320/400` cubes, `0` face clashes, `game_faces=True`, `minY = 0.000`):**
  - `savanna/src/main/resources/assets/antcolonies/geo/entity/cheetah.geo.json` (`256×256` UV)
- **Textures (100% solid opaque RGB — Classic ~95% + Rare King Cheetah ~5% recessive tabby morph, pick on spawn & save in NBT):**
  - Classic (`Acinonyx jubatus`): `savanna/src/main/resources/assets/antcolonies/textures/entity/cheetah.png`
  - Rare King Cheetah: `savanna/src/main/resources/assets/antcolonies/textures/entity/cheetah_king.png`
- **Animations (`23` clips: `20` solo + `3` hunting duet clips):**
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/cheetah.animation.json`
  - Carcass: `savanna/src/main/resources/assets/antcolonies/animations/entity/cheetah_carcass.animation.json` (`carcass`, exact final frame of `death`)
  - Partner B Impala duet clips + held `dead` pose added cleanly into `savanna/src/main/resources/assets/antcolonies/animations/entity/impala.animation.json` (`27` clips total; all original impala clips untouched)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/cheetah.json` (registered in `body_plans/index.json`)
- **Block moves:** `savanna/src/main/resources/assets/antcolonies/block_moves/cheetah.json` (`step_up`, `step_down`)
- **Baked Duet Table:** `savanna/src/main/resources/assets/antcolonies/duets/cheetah.json` (`3` duets, fp `2939d85f9834fec3`)

## Scale & Movement Numbers
- **Drawn scale:** `MODEL_SCALE = 1.0` (`16 px = 1 block`; note duets use `size_a = 0.90` against `size_b = 1.00` Impala so the cheetah looks sleek beside an adult ram — `0.90f` or `1.00f` both look great, `0.90f` matches the baked duet scale 1:1!)
- **Model bounds (at scale 1.0, W × H × L):** `0.43 × 1.28 × 2.84 b` (tail tip to nose tip; sleek deep-chested wasp-waisted frame)
- **Suggested hitbox (width × height):** `0.85 × 1.15` blocks
- **5-Gear Smooth Acceleration Ladder (zero 1→100 teleport, ground-locked IK stances at clip speed `1.0`):**
  - `stalk`: `0.67 b/s` (`10.73 px/s`) — named stealth gait (outside `gaits.order`)
  - `walk`: `1.05 b/s` (`16.84 px/s`)
  - `trot`: `2.47 b/s` (`39.51 px/s`, `from: 24.411 px/s`)
  - `canter`: `3.74 b/s` (`59.87 px/s`, `from: 57.291 px/s`) — asymmetric 3-beat accelerating bridge gear
  - `sprint`: `5.48 b/s` (`87.64 px/s`, `from: 85.021 px/s`, scales up to `1.8×` ≈ `9.86 b/s`!) — 1200fps double-suspension rotary gallop with extended + gathered flight, full foreleg extension past snout, straight-back hind kick, and laser-flat gyro head!

## Solo Clips (`20`)
| Clip | Length (s) | Loop | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | 3.20 | `true` | Alert plains breathing, subtle tail sway, blinks & watchful gaze |
| `stalk` | 1.32 | `true` | `10.73 px/s`; low shoulder-blade stealth creep, ears flattened, claws retracted (`1.0×`) |
| `walk` | 0.90 | `true` | `16.84 px/s`; relaxed 4-beat savanna patrol |
| `trot` | 0.58 | `true` | `39.51 px/s`; springy diagonal 2-beat hunter trot |
| `canter` | 0.56 | `true` | `59.87 px/s`; asymmetric 3-beat accelerating bound (bridge between trot & sprint) |
| `sprint` | 0.58 | `true` | `87.64 px/s`; 1200fps rotary gallop, `1.72×` cleat-claws deployed, gyro-stabilized head |
| `sprint_launch` | 0.65 | `false` | Explosive crouch-to-gallop acceleration one-shot (`stalk -> sprint_launch -> sprint`) |
| `sprint_brake` | 0.60 | `false` | High-speed skid stop w/ tail counterbalance (`sprint -> sprint_brake -> idle`) |
| `pounce` | 1.05 | `false` | Solo ambush pounce w/ `path root` travel note, `1.72×` claws, `44°` jaws |
| `bite` | 0.55 | `false` | Quick predatory snap exposing all 4 curved fangs & hollow U-rimmed mouth; hit peak tick `6` (`0.30s`) |
| `sit_down` / `sit` / `sit_up` | 0.65 / 3.00 / 0.60 | `false`/`true`/`false` | Upright termite-mound lookout sit (`sitting` posture) w/ horizon scan |
| `rest_down` / `rest` / `rest_up` | 0.80 / 3.20 / 0.75 | `false`/`true`/`false` | Pure-IK Golden Plains sphinx rest (`lying` posture) |
| `drink` | 2.40 | `false` | One-shot watering-hole dip, 3 laps w/ curved pink tongue, clean rise back to `idle` |
| `death` | 1.00 | `hold` | Collapse onto side (`cheetah_carcass.animation.json` holds exact end frame) |
| `step_up_1000` / `step_down_1000` | 0.80 / 0.80 | `false` | 1-block climbs/descents (`block_moves/cheetah.json`) |

- **Postures (`body_plans/cheetah.json`):** `standing` (`idle`), `sitting` (`sit_down` → `sit` → `sit_up`), `lying` (`rest_down` → `rest` → `rest_up`).

## Speed-Adaptable Hunting Duets (`duets/cheetah.json`, Partner `antcolonies:impala`)
All 3 duets (`7.50 s` / `150` ticks, `size_a = 0.90`, `size_b = 1.00`, `water_ok = false`) adapt the pursuit intro to the cheetah's active hunting gait (never casual walk/idle!), angle `-26°` inward for a two-paw claws-forward leap (`1.72×` extended claws + hooked dewclaw), trip & tumble the impala onto its left side, pin its shoulder with `leg_fl_paw`, and **clamp all 4 curved fangs onto its throat (`neck_mid`) for 5 full seconds** while the impala kicks through 5 weakening surges until completely still (`impala_still`), followed by jaw release & alert savanna scan (`exit_clip_a: "idle"`, `exit_clip_b: "dead"`):

| Duet ID | Entry (`A` / `B`) | Arena `r` | Key Beats (`t` in seconds) |
|---|---|---|---|
| `cheetah_hunt_sprint` | `sprint` / `gallop` | `94.9 px` (`5.93 b`) | `leap_launch` `0.44`, `dewclaw_trip` `0.96`, `impala_down` `1.48`, `shoulder_pin` `1.93`, `throat_clamp` `2.03`, `impala_still` `6.60`, `release_scan` `6.90` |
| `cheetah_hunt_canter` | `canter` or `trot` / `trot` | `86.0 px` (`5.38 b`) | `leap_launch` `0.56`, `dewclaw_trip` `1.08`, `impala_down` `1.58`, `shoulder_pin` `2.03`, `throat_clamp` `2.13`, `impala_still` `6.68`, `release_scan` `6.98` |
| `cheetah_hunt_stalk` | `stalk` / `idle` | `71.5 px` (`4.47 b`) | `leap_launch` `0.62`, `dewclaw_trip` `1.14`, `impala_down` `1.64`, `shoulder_pin` `2.09`, `throat_clamp` `2.19`, `impala_still` `6.72`, `release_scan` `7.02` |

## Special Bones (for Java / Renderer)
- **Head look:** `head` (`neck_base` → `neck_upper` → `head`) | **Mouth:** `jaw` + `tongue` + hollow U-rimmed lips + 4 spline-curved tapered fangs (cleanly hidden/sealed at `jaw = 0°`!) | **Carry socket:** `carry`
- **Face expressions:** `brow_l/r`, `lid_l/r`, `pupil_l/r`, `ear_l/r`
- **Semi-retractable cleat claws (scale-driven by clips `1.0×` → `1.72×`):** `claws_fl`, `claws_fr`, `claws_bl`, `claws_br` (front paws include hooked inner dewclaws!)
- **Counterbalance rudder tail:** `tail_1` → `tail_6` (`turns.bow` configured in body plan for high-speed turn lean!)
- **Render type:** Standard opaque `RenderType.entityCutoutNoCull` (100% opaque `256×256` RGB PNGs).

## Verification
- [x] `body_plan.py check` — `cheetah: OK` (`52/52` plans OK); `320/400` cubes, `0` face clashes, `minY = 0.000`
- [x] `game_faces=True` applied on export
- [x] `duets.py --check` — `OK cheetah: 3 duet(s) up to date (2939d85f9834fec3)`
- [x] `clip_check.py cheetah "*" --switches --fresh` — **0 of 23 clips flagged, 0 of 60 clip changes flagged**
- [x] `clip_check.py cheetah --duet` — **0 flagged** across all 3 `7.50 s` hunting duets
- [ ] In-game `game_compare.py` & 3-angle frame check (once `CheetahEntity` exists)

## Notes for Java
- **Acceleration Ramp ("no 1→100"):** Drive movement speed smoothly through `Gaits` (`walk` → `trot` → `canter` → `sprint`) with a real acceleration curve (`~2.0–2.5 s` ramp to top sprint speed, or fire `sprint_launch` when bursting out of `stalk`, and `sprint_brake` when decelerating sharply from `sprint`).
- **Hunting Duet Selection:** Pick the duet matching the cheetah's active chase gait (`sprint` → `cheetah_hunt_sprint`, `canter`/`trot` → `cheetah_hunt_canter`, `stalk` → `cheetah_hunt_stalk`); kill/convert the Impala to carcass at the `impala_still` beat (`~6.6–6.7 s`) or upon duet completion (`exit_clip_b: "dead"`).
- **Post-Sprint Overheating & Lookout:** Cheetahs overheat after a high-speed chase — transition into `rest` (`lying`) or climb a termite mound/boulder to `sit` (`sitting`) and scan the Golden Grass Plains!
- **Coats:** Roll Classic (`cheetah.png`, ~95%) vs. Rare King Cheetah (`cheetah_king.png`, ~5%) once on spawn and persist in NBT.
