# Handoff Card: Synchronized Play-Wrestling Duets (Engine + Lion Cubs + Otters)

- **Status:** Steps 1 & 2 complete on `neon/studio`; **Step 3 built by Claude 2026-11-28** (`claude/otter-duets`: `otter_rear_spar` and `otter_roll_tangle`, 0 flagged, `docs/plans/motion-studio-phase3.md`, "Step 3"); **Step 4 built by Claude 2026-11-28** (same branch: `Duets.java`, the otters' bouts and the cubs' play, `checkDuetTables`, `tools/film/play_duets.film`, tests; both partners placed from one synced clock instead of B riding A; its game tests and film wait for the user's go; the plan's "Step 4")
- **Branch:** `neon/studio` (`C:\Ant Mod\neon-studio`)
- **Mod & IDs:** `framework` (`entity/body/Duets.java`) + `savanna` (`antcolonies:lion_cub`, `antcolonies:otter`)

---

## 1. What Neon Built & Verified (Steps 1 & 2 — Ready on `neon/studio`)

### Step 1 — Shared Duet Engine Tooling (species-neutral, 39/39 `engine_selftest.py` passing)
- **`tools/motion_kit.py`:** Shared Stage Frame & contact math (`stage_vectors`, `stage_to_world`, `world_to_stage`, `stage_note`, `parse_stage_note`, `sample_stage`, `duet_foot_on_stage`, `surface_target`). Exact bit-for-bit match with `clip_check.place_point` and `Spots.world`.
- **`tools/duets.py`:** Twin of `tools/spots.py` (`write`, `--check`, `report`). Reads each body plan's `"duets"` section + both clips' `"stage root t x z yaw ..."` timeline notes and bakes `assets/<mod>/duets/<animal>.json` (`FORMAT = 1`, with staleness fingerprint).
- **`tools/body_plan.py` & `tools/anim_lab.py`:** `body_plan.py check` validates `"duets"` (partner plan, matching clip lengths, `stage` notes, `soft_bones`, `beats`); `keep_sections` preserves `"duets"` automatically on re-export; `anim_lab.Clip` parses `self.stage` without shifting single-clip local poses.
- **`tools/clip_check.py`, `tools/clip_video.py`, `tools/replay_video.py`, `tools/verify_animal.py`:**
  - `python tools/clip_check.py <animal> --duet [names] [--times ...] [--video ...]` poses Partner A + Partner B in the shared Stage Frame every tick and checks: hard body cutting (`> 1.0 px`), soft paw/muzzle over-penetration (`> 1.2 px` on `soft_bones`), contact-beat surface reach (`<= max_gap`, preventing air-boxing), ground clearance, `arena_radius`, shallow waterline (when `water_ok: true`), stage-space planted foot slide (`<= 0.30 px/tick`), and `entry_clip -> duet -> exit_clip` seams.
  - `--duet --video` renders both partners **solid** (`solid_others=True` in `replay_video.py`) at 60 fps (`SUB = 3`) with red dots on cutting parts.
  - `verify_animal.py` now runs `duets.py --check` + `clip_check.py <animal> --duet` automatically.
- **`tools/engine_selftest.py`:** Added `duet_cutting_and_air_gap_are_flagged_and_clean_duet_passes` and `duet_video_recording_matches_checker_placement` — **all 39/39 tests pass**.

### Step 2 — African Lion Cub Duets (`antcolonies:lion_cub`, 0 flags offline)
- **Files updated/created:**
  - `tools/lion_anims.py` (`make_cub_duets()`)
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/lion_cub.animation.json`
  - `savanna/src/main/resources/assets/antcolonies/body_plans/lion_cub.json` (`"duets"` + `feet_free`/`tuck_ok`/`feet_up_ok`/`switches`)
  - `savanna/src/main/resources/assets/antcolonies/spots/lion_cub.json` (re-synced via `spots.py write lion_cub`)
  - `savanna/src/main/resources/assets/antcolonies/duets/lion_cub.json` (baked via `duets.py write lion_cub`)
- **Clips & Verification (`clip_check.py lion_cub --duet` = `0 flagged`; `clip_check.py lion_cub "duet_*" --switches --fresh` = `0/4 clips, 0/8 switches`):**

| Duet | Clips (`A` / `B`) | Length | Start/End Gap | Arena Radius | Verified Offline Numbers | Event Beats (20 tps) |
|---|---|---|---|---|---|---|
| `cub_pounce_tumble` | `duet_pounce_a` / `duet_pounce_b` | `3.80 s` (`76` ticks) | `36.0 -> 36.0 px` (`2.25 b`) | `38.0 px` (`2.38 b`) | Hard cut: `none`; soft: `0.8 px`; `pin_land` gap `+0.58 px`; ground clean; foot slide `0.00 px/tick` (all 8 paws); seams clean | `pounce_launch@18`, `pin_land@30`, `bunny_kick@43`, `shove_off@58` |
| `cub_box_flip` | `duet_box_a` / `duet_box_b` | `3.40 s` (`68` ticks) | `35.0 -> 35.0 px` (`2.19 b`) | `38.0 px` (`2.38 b`) | Hard cut: `0.7 px`; soft: `0.8 px`; `paw_box` `+2.92 px`, `shoulder_pat` `+0.94 px`; ground clean; foot slide `0.00 px/tick`; seams clean | `paw_box@16`, `shoulder_pat@39` |

- **Note for Claude:** Both cub duets keep claws 100% sheathed (`0.0`) with expressive eyes/ears/tongues and exact `0.0°` `idle` seams. Offline `--duet --video` rendering could not open headless Edge inside Neon's sandbox (`clip_check.py lion_cub --duet --video --cams side,three-quarter,above --slow 2 --fixed`), so please render and visually inspect the mp4s/strips when picking up Step 3/4 (recording accuracy already verified to `0.0000 px`).

---

## 2. Step 3 Handoff — African River Otter Play-Wrestling Duets

Author two synchronized otter duets in `tools/otter_models.py` (following Rule 5: slinky noodle-spine mustelid motion, completely distinct from lion cubs), register under `"duets"` in `assets/antcolonies/body_plans/otter.json`, and bake `assets/antcolonies/duets/otter.json`:

1. **`otter_rear_spar` (`~3.6 s`, `duet_rear_a` + `duet_rear_b`, `water_ok: true`):**
   - Replaces/upgrades the old disconnected solo `play_rear` into a close synchronized duet (works on dry riverbanks AND 1-deep water shallows; keep heads/eyes above the `11.3 px` waterline!).
   - Beat 1: Otter A gives a cheeky nose-poke; both rear onto hind legs + tail tripod staggered 3 ticks apart (never mirrored clones).
   - Beat 2: Opposite S-curves along the 4-segment noodle spine (`hips -> waist -> ribs -> chest`), forward-splayed whiskers, open-mouth play-gapes, alternating nimble paw sparring solved in stage space (`0.5–1.5 px` clearance).
   - Beat 3: Otter A lunges playfully; Otter B ducks down smoothly under A's paws and both drop back cleanly to `idle` (`0.0°` seam).
2. **`otter_roll_tangle` (`~4.0 s`, `duet_tangle_a` + `duet_tangle_b`, `water_ok: false`):**
   - Beat 1: Otter A scoots low and shoulder-nudges B's flank.
   - Beat 2: Otter B flops belly-up in a goofy otter wiggle (tail curled safely `>= 0 px`) while A drapes over in an offset S-curve nibbling playfully near B's neck/cheek as B's nimble paws push/hug A's snout.
   - Beat 3: **Otter Roll Reversal** — B twists its noodle spine to roll upright and briefly flop A onto its side.
   - Beat 4: Both corkscrew smoothly back to `idle` (ready for `shake_dry` or side-by-side `rest`).
- **Verification commands:**
  - `python tools/otter_models.py game` (note: `keep_sections` preserves `"duets"` in `otter.json`)
  - `python tools/duets.py write otter && python tools/duets.py --check`
  - `python tools/body_plan.py check`
  - `python tools/clip_check.py otter --duet --video --cams side,three-quarter,above --slow 2 --fixed`
  - `python tools/clip_check.py otter "duet_*" --switches --fresh`

---

## 3. Step 4 Handoff — Framework `Duets.java` & Gameplay Integration

### Shared Framework Player (`framework/.../entity/body/Duets.java`, species-neutral)
- **File reader:** `Duets.of(Class<?> owner, String modId, String animal)` reads `/assets/<mod>/duets/<animal>.json` (same pattern as `Spots.of` and `BlockMoves.of`, plus `Duets.reloadAll()` for `film.sh watch`).
- **Table layout (`format: 1`):**
  - `duets.<name>`: `partner`, `clip_a`, `clip_b`, `size_a`, `size_b`, `ticks`, `blend_a`, `blend_b`, `arena_radius`, `water_ok`, `start_gap`, `end_gap`, `a: [[x, z, yaw], ...]`, `b: [[x, z, yaw], ...]`, `beats: [{"tick", "name"}]`.
  - All `(x, z)` are in sixteenths of a block (`16 px = 1 block`) in the Stage Frame at authored sizes; `yaw` is degrees `+` left (`0°` = stage forward `-z`, `180°` = stage back `+z`).
- **Exact World Transform (1:1 match with `Spots.world` & `Spots.holderYaw`):**
  - Given stage origin `(stageX, stageY, stageZ)` and orientation `stageYaw` (Minecraft degrees) and shared partner scale `s` (for same-size pairs: `entityA.getScale()`; check `Math.abs(scaleA - scaleB) <= 0.12` so `1.0:1.0` adult otters, `0.55:0.55` pups, and `1.0:1.0` lion cubs all scale cleanly with `0.00 px` extra clipping!):
    - `r = stageYaw * Mth.DEG_TO_RAD`, `fx = -Mth.sin(r)`, `fz = Mth.cos(r)`, `lx = Mth.cos(r)`, `lz = Mth.sin(r)`
    - For row `[x, z, yaw]`:
      - `ahead = (-z) * s / 16.0`, `side = x * s / 16.0`
      - `worldX = stageX + fx * ahead + lx * side`
      - `worldZ = stageZ + fz * ahead + lz * side`
      - `entityYaw = Mth.wrapDegrees(stageYaw - (float) yaw)`
- **Zero-Drift Locking via Existing `Placement`:**
  - **Partner A** = Stage Anchor: server calls `placementA.place(axWorld, azWorld, aYaw)` each tick (no pushing, no walk leftovers, locked facing).
  - **Partner B** = Rides Partner A (`shouldRiderSit() = false`): `Partner A`'s `positionRider` calls `Placement.seat(partnerB, move, bxWorld, stageY, bzWorld, bYaw)` on server and every client alike — **eliminating packet drift between the two models** (same mechanism that fixed `BUGS 373`). `BoneMeshRenderer` already draws non-seated riders at their own `bYaw`.
  - **One Clock:** Sync `(duetIndex, duetTick, stageYaw)` via `SynchedEntityData` on Partner A so both screens advance `duetTick` identically through `SteadyController` at speed `1.0`.
- **Flat Arena Pre-Check (before locking in):**
  - Sample block columns within `arena_radius * s / 16.0` around `(stageX, stageZ)`: require solid ground at uniform `stageY` with clear air above (or `1`-deep water over solid bed when `water_ok: true`). If uneven/cramped, fall back cleanly to existing non-contact play (chase/tag or solo `play_pounce`).
- **Safe `Duets.cut()` Interrupt:**
  - Immediately abort if either animal is hurt (`hurtTime > 0`), scared/predator near, dies, unloads, or a ground block breaks under the arena: dismount Partner B onto safe non-colliding ground (`BlockMoves.cut()` pattern), release `Placement`, and let GeckoLib's 4-tick blend ease out into `idle`/`flee`/`hit_recoil`.

### Species Wiring
- **Lion Cubs (`LionEntity` / `LionGoals.cubPlay`):**
  - When two nearby calm/resting cubs (same scale) choose to wrestle on a flat pad, both get upright via `ClipMap`, walk to `start_gap * s / 16.0` facing each other, randomly assign roles `A`/`B`, and play `cub_pounce_tumble` or `cub_box_flip` (firing soft kitten squeak/play-growl sounds on `beats`).
- **Otters (`OtterEntity.Bout`):**
  - Replace/upgrade the static `REAR` stage with `otter_rear_spar` (dry bank or 1-deep shallows, spawning water splash particles on sparring beats) and `otter_roll_tangle` (dry flat bank), supporting both adult+adult (`1.0:1.0`) and pup+pup (`0.55:0.55`). Mixed-size mother+pup keeps gentle non-contact play until a dedicated Pass 2 mom+pup duet is authored.

### Build Checks, Films & Tests
- Add Gradle `checkDuetTables` (`python tools/duets.py --check`, alongside `checkSpotTables`).
- Add `tools/film/play_duets.film` (frozen 3-side frame-by-frame recording of cub duets + otter duets with `record on 1 all`, checked via `replay_strips.py` and `replay_video.py`).
- Game tests (`land` & `river`): two cubs start and complete a duet on flat ground with jaws/paws in range and zero panic; skips on a step/slope; aborts cleanly on hurt without trapping Partner B in a block; same for two otters.
