# Handoff Card: Synchronized Play-Wrestling Duets (v6 Final — Oblivious Sneak-Ups, All 5 Duets at 0 Flags!)

- **Status:** **v6 FINAL COMPLETE for all 5 play-wrestling duets (`3 lion_cub` + `2 otter`, 0 flags across every duet, single clip, and switch!)** — drop-in compatible with Claude's `Duets.java`, `LionGoals.CubDuet`, and `OtterEntity.Bout` (`FORMAT = 1` duet JSON layout).
- **Branch:** `neon/studio` (`C:\Ant Mod\neon-studio`)
- **Mod & IDs:** `framework` (`entity/body/Duets.java`) + `savanna` (`antcolonies:lion_cub`, `antcolonies:otter`)

---

## 1. What Neon Built & Verified (2026-11-29, v6 Final on `neon/studio`)

All four ambush/sneak-up duets (**`cub_pounce_tumble`**, **`cub_box_flip`**, **`cub_tail_stalk`**, and **`otter_roll_tangle`**) now start **100% genuinely mid-surprise**:
- **Zero fake setup turn-around & zero artificial walk-back reset!** Partner B starts **already turned away / broadside** doing a relaxed oblivious behavior (grooming its lifted paw, sniffing grass, scanning the horizon, or grooming along the riverbank), while Partner A sneaks up behind/beside it and both finish naturally facing each other in `idle`.
- **`otter_rear_spar`** remains a face-to-face mutual nose-poke & rearing patty-cake spar (`water_ok: true`).

### Lion Cub Duets (`tools/lion_anims.py`, `body_plans/lion_cub.json`, `duets/lion_cub.json`, fp `c10cc7a48fe31ff1`)
| Duet | Clips (`A` / `B`) | Length | Start Facing (`A` / `B`) | Verified Offline Numbers (`clip_check.py lion_cub --duet`) | Beats (20 tps) |
|---|---|---|---|---|---|
| `cub_pounce_tumble` *(Oblivious Paw-Groom Ambush & Roll)* | `duet_pounce_a` / `duet_pounce_b` | `3.50 s` (`70` ticks) | `0°` / `136°` *(anchor on B)* | **0 flagged**; Hard: `0.7 px`; soft: `0.8 px`; `push_down -0.12 px`, `chest_pat -0.30 px`; ground clean; planted feet A `0.00 px`, B `0.00–0.21 px`; seams clean | `pounce_launch@11`, `push_down@19`, `chest_pat@31`, `buck_off@51` |
| `cub_box_flip` *(Oblivious Grass-Sniff Sneak-Boop & Cat-Bounce)* | `duet_box_a` / `duet_box_b` | `3.50 s` (`70` ticks) | `0°` / `146°` *(anchor on B)* | **0 flagged**; Hard: `0.7 px`; soft: `0.9 px`; `sneak_boop +0.00 px`, `counter_swat -0.93 px`; ground clean; **all 8 planted feet `0.00 px`**; seams clean | `sneak_boop@18`, `cat_boing@23`, `counter_swat@42` |
| `cub_tail_stalk` *(Oblivious Horizon-Scan & Tail-Tuft Swat)* | `duet_tail_a` / `duet_tail_b` | `3.50 s` (`70` ticks) | `-6°` / `0°` *(anchor on B)* | **0 flagged**; Hard: `0.8 px`; soft: `1.1 px`; `tail_swat +1.17 px`, `payback_boop -0.58 px`; ground clean; **all 8 planted feet `0.00 px`**; seams clean | `tail_swat@19`, `trot_pivot@29`, `payback_boop@44` |

### African River Otter Duets (`tools/otter_models.py`, `body_plans/otter.json`, `duets/otter.json`, fp `389e1e9cba707d70`)
| Duet | Clips (`A` / `B`) | Length | Start Facing (`A` / `B`) | Verified Offline Numbers (`clip_check.py otter --duet`) | Beats (20 tps) |
|---|---|---|---|---|---|
| `otter_rear_spar` *(`water_ok: true`, face-to-face)* | `duet_rear_a` / `duet_rear_b` | `3.80 s` (`76` ticks) | `0°` / `180°` *(mutual)* | **0 flagged**; Hard: `none`; soft: `none`; `spar_hit_1 +3.43 px`, `patty_cake +1.67 px`; ground clean; waterline `16.12 px >= 11.30 px`; planted feet `0.02–0.29 px`; seams clean | `spar_hit_1@18`, `patty_cake@39` |
| `otter_roll_tangle` *(Oblivious Riverbank-Groom Ambush & Roll)* | `duet_tangle_a` / `duet_tangle_b` | `3.50 s` (`70` ticks) | `0°` / `126°` *(anchor on B)* | **0 flagged**; Hard: `0.7 px`; soft: `1.1 px`; `push_down +0.58 px`, `tangle_pat +1.47 px`; ground clean (`0.00` floor clip!); planted feet A `0.02–0.03 px`, B `0.00–0.01 px`; seams clean | `push_down@14`, `tangle_pat@30`, `push_up@50` |

### Offline Verification Summary
- `clip_check.py lion_cub --duet` -> **0 flagged**; `clip_check.py lion_cub "duet_*" --switches --fresh` -> **0/6 clips, 0/12 switches flagged**
- `clip_check.py otter --duet` -> **0 flagged**; `clip_check.py otter "duet_*" --switches --fresh` -> **0/4 clips, 0/8 switches flagged**
- `body_plan.py check` -> **27/27 OK**; `duets.py --check` -> **OK (`otter` 2 duets, `lion_cub` 3 duets)**; `spots.py --check` -> **OK**; `engine_selftest.py duet` -> **all passed**

### Shared Duet Engine Tooling (Step 1, unchanged & verified)
- `tools/motion_kit.py`, `tools/duets.py`, `tools/body_plan.py`, `tools/anim_lab.py`, `tools/clip_check.py`, `tools/clip_video.py`, `tools/replay_video.py`, `tools/verify_animal.py`, `tools/engine_selftest.py`.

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

### Species Wiring (Clever Anchor-on-Target Sneak-Up Approach!)
- **Anchor-on-Target rule for ambush duets (when `b[0][2]` is NOT `180°` — i.e., `cub_pounce_tumble` `136°`, `cub_box_flip` `146°`, `cub_tail_stalk` `0°`, and `otter_roll_tangle` `126°`):**
  - Instead of making Partner B awkwardly walk up face-to-face and turn its back on Partner A, **anchor the stage directly to Partner B's live world position & facing!**
  - Specifically, given Partner B currently calm/standing/sniffing/grooming at `(bWorldX, stageY, bWorldZ)` with facing `bWorldYaw`, compute:
    - `stageYaw = Mth.wrapDegrees(bWorldYaw + (float) b[0][2])`
    - Solve `(stageX, stageZ)` by inverting the World Transform for row `b[0] = [bx0, bz0, byaw0]` so Partner B's current world spot IS `b[0]` with **zero teleport and zero turn**!
  - Only **Partner A** quietly walks (using `stalk` / slow walk) to the world position & yaw of `a[0]` behind/beside oblivious Partner B. The moment Partner A arrives at `a[0]` (and Partner B hasn't turned toward A or walked off), lock in the duet — Partner B keeps grooming/sniffing/looking away seamlessly right into the surprise pounce/boop/tail-swat, and both finish naturally facing each other in `idle`!
- **Mutual face-to-face rule (`otter_rear_spar`, where `b[0][2] == 180°`):**
  - Both otters walk up face-to-face to `start_gap * s / 16.0` on a dry flat bank or 1-deep shallows (spawning water splash particles on sparring beats), supporting both adult+adult (`1.0:1.0`) and pup+pup (`0.55:0.55`).
- **Lion Cubs (`LionEntity` / `LionGoals.cubPlay`):**
  - When a playful cub spots a calm/standing sibling (same scale) on a flat pad, pick `cub_pounce_tumble`, `cub_box_flip`, or `cub_tail_stalk`, anchor the stage to the oblivious sibling (`B`), have the stalker (`A`) quietly approach `a[0]`, and fire soft kitten squeaks/play-growls on `beats`.
- **Otters (`OtterEntity.Bout`):**
  - Use `otter_rear_spar` for face-to-face riverbank/shallows sparring and `otter_roll_tangle` (using the Anchor-on-Target sneak-up rule on a dry flat bank). Mixed-size mother+pup keeps gentle non-contact play until a dedicated Pass 2 mom+pup duet is authored.

### Build Checks, Films & Tests
- Add Gradle `checkDuetTables` (`python tools/duets.py --check`, alongside `checkSpotTables`).
- Add `tools/film/play_duets.film` (frozen 3-side frame-by-frame recording of cub duets + otter duets with `record on 1 all`, checked via `replay_strips.py` and `replay_video.py`).
- Game tests (`land` & `river`): two cubs start and complete a duet on flat ground with jaws/paws in range and zero panic; skips on a step/slope; aborts cleanly on hurt without trapping Partner B in a block; same for two otters.
