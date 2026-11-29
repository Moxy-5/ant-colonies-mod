# Lion & Buffalo Hunt Animation Rework Plan (2026-11-28)

Planned by Neon after watching Claude's reworked hunt AI videos (`claude/lion-hunt-ai`: `lion_hunt_film-lioness-3`, `lion_hunt_film-cow`, `lion_hunt_film-elder`). The hunt AI now approaches from behind/flanks with a 220° vision cone, mothers immediately whip around and charge, and herds retreat off kills. This plan covers the full animation pass across **Batch 1 (Lion Pride)** and **Batch 2 (Cape Buffalo)**.

Every clip is verified offline via `clip_check.py` (with `--switches`, `--pair`, `--scene`, and `--video` multi-angle `.mp4` review) plus `spots.py --check`, `body_plan.py check`, and live 3D sidebar viewers before handoff to Claude.

---

## Batch 1 — African Lion Pride Hunt Pass (`tools/lion_anims.py`, `body_plans/lion*.json`, `buffalo.json` spots) — **COMPLETE (2026-11-28, `neon/studio`)**

### Adjustments to existing clips
1. **`stalk` (Lioness, Male, Cub):**
   - Dropped into a true predatory belly-to-the-grass crawl (lioness `body_drop` `-5.8`, male `-5.2`, cub `-4.6`, elbows flaring subtly above shoulder line, pinned flat ears, head gimbal-locked straight ahead).
   - Replaced the stiff J-hooked high tail with a low, stealthy ground-skimming sweep (`0.00 px` ground clip; exact `stride_len`/`duty`/`L` preserved).
2. **`ambush_freeze` (Lioness):**
   - Visibly flatter & wider than `stalk` (`dy = -6.25*sc`, `chest=11°`, `neck=15°`, `head=-25.5°`, `x_pad=1.40`), forepaws stretched slightly forward, ears pinned tight, rock-steady staring head, and **only** a tense, hypnotic low tail-tip twitch.
3. **`stalk_leap_bite` (Lioness, Male):**
   - Matched `t=0.0` seamlessly to the new lower `stalk` baseline (`0` switch flags).
   - Sharpened the pre-launch coil (`0.04–0.26 s`: deeper hind-quarter gather + ear/gaze lock + tail tension) while preserving exact `travel(t, v, 0.26, 0.36, 0.70, 0.80)` and hit tick `16` (`0.80 s`).
4. **`feed` (Lioness, Male, Cub) + Calf Feast Spacing (`BUGS 467`):**
   - Upgraded from "polite tucked nap paws + up-down head dip" to real big-cat feeding: left forepaw splayed forward-outward with claws unsheathed bracing/pinning the carcass, right forepaw braced wide, unmistakable sideways **carnassial-shear head tilt** (`+17°` roll) + taut neck/shoulder tug-back, chin-up 3-chomp chew, and relaxed low ground-resting tail (`0.000 px` height miss at tick `12`).
   - Spread out `calf_*` feeding spot angles in `buffalo.json` (`calf_haunch` `-160°`, `calf_back` `-85°`, `calf_shoulder` `10°`, `calf_belly` `105°`) to ease multi-lion crowding around small calf carcasses (`BUGS 467`).
5. **`hold_sink` & `hold_down` jaw height fix (Lioness; R12-7 FIXED):**
   - Filtered carcass spots (`"pose"` entries) out of `_prey_heights` and dropped `hold_frame` into a deep braced crouch (`dy = -0.30*sc - 7.0*sc*low`), cutting jaw-to-spot height error from `5.5–5.9 px` down to **`0.0–0.3 px`** across all 15 buffalo spot pairs with zero holder-to-holder overlap.

### New hunt & life clips (Batch 1)
6. **`cling` (Lioness, Male — `1.60 s` loop, `holds.clips` bite/clamp tick `8`):**
   - Rearing powerfully onto a standing/moving buffalo's haunch/rump: hind paws braced wide on ground with traction claws, torso pitched up, both forelegs raised high in Direct FK with 100% hooked talons hugging the prey's flanks, jaws clamped & tugging, streaming balance tail. Precomputed in `spots/lion.json` and `spots/lioness.json`.
7. **`hit_recoil` (Lioness, Male, Cub — `0.75 s` one-shot):**
   - Impact reaction when horned by a defending buffalo mother/bull (`charge_headbutt` / `gore`): sharp sideways-back recoil shock, ears flattened, startled snarl, front paws knocking up off the grass before slamming back down wide to catch balance, ending cleanly back into standing `idle` / retreat `trot`.
8. **`pant` (Lioness, Male, Cub — `2.40 s` lying loop, in `postures.lying.clips`):**
   - Post-chase exhaustion loop sharing exact `rest_frame(1.0)` leg geometry (`0.0°` blend seam with `rest_down` / `rest` / `rest_up`): rapid rhythmic rib/belly heaving, open jaws with lolling pink tongue bobbing over the chin, tired half-closed eyes, drooping ears, and lazy tail flick.

### Batch 1 Offline Verification
- `spots.py --check`: PASS (`lion` 4 holds, `lioness` 7 holds, `lion_cub` 2 holds, `buffalo` 13 spots)
- `body_plan.py check`: 27/27 OK
- `clip_check.py ... --switches --fresh`: **0 clip flags, 0 switch flags** across all 3 forms (`lioness` 0/9 clips & 0/58 switches, `lion` 0/6 & 0/34, `lion_cub` 0/4 & 0/20)
- Watched all 8 `--video` `.mp4`s (`stalk`, `ambush_freeze`, `stalk_leap_bite`, `feed`, `cling`, `hit_recoil`, `pant`, and `hold_sink --pair buffalo`).

### Deferred to Batch 1b / once Claude adds gameplay hooks
- **`drag`** (walking backwards pulling a calf carcass away from the herd into shade) — needs Claude's carcass-drag carrier hook & reverse-path spot placement.
- **`scent_mark`**, **`roar_lying`**, cub **`rest`** tucked against mom, and **cub play-wrestling duets** (synced two-cub `play_wrestle_a/b` once duet anchor is wired).
- **Trot / gallop turn clips & fast start/stop clips** (once Phase 3 C6 `on_path_stride` lands).

---

## Batch 2 — Cape Buffalo Defense, Grazing & Calf Pass (`tools/buffalo_anims.py`, `tools/buffalo_models.py`, `body_plans/buffalo.json`)

### Adjustments to existing clips (from watching `lion_hunt_film-cow` & `turn_buffalo`)
1. **`charge_headbutt` & `headbutt` (biggest visual catch in cow video):**
   - Replace stiff sliding hooves (`5.8–8.6 px/tick` red skids during mother defense!) with real driving/bracing leg steps (hind hooves digging in, front hooves slamming down on impact) and travel-matched forward lunge.
2. **`charge` real-speed stride (~5 b/s) & `flee` gallop:**
   - Rework `charge` stride length/cycle so it runs near `1.0×` at real pursuit/flee speed instead of playing hurried at `2.0–2.5×`.
3. **`graze_down` / `graze_loop` / `graze_up` split:**
   - Lower the muzzle genuinely onto the grass while grazing so players can clearly read "head down (safe to creep) vs. head up (watching!)" during hunts.
4. **`held_sink → rest_up` tail flick (`BUGS 466`) & `death` / `carcass` head grounding:**
   - Fix the tail snap exiting `held_sink` and ground the dead buffalo's head (currently ~4.5 px above ground) so the carcass lies naturally on its flank.
5. **Buffalo turn/pivot clips & block moves:**
   - Add walk/trot turn clips (`TurnSteps` / `arc_note`) so mothers whipping 180° around to defend a calf don't spin on ice (`5–6 px/tick` skid); export `block_moves/buffalo.json` with `lead_ticks=5` and slower `step_up_1000` + cow size.
6. **Calf gaits (`BUGS 378`) & hornless Buffalo Calf look:**
   - Add calf-scaled gait clips so running calves don't skate at max play speed; add a hornless calf model/bone toggle (big ears, lanky legs, rounded hornless brow) so calves and calf carcasses no longer show tiny adult horns.

### New buffalo defense clips (Batch 2)
7. **`threat_stomp` / `head_toss`:** Mother or bull pawing the savanna dirt and tossing horns low as a fierce visual warning when spotting stalking lions.
8. **`retreat_lookback` (optional):** Quick over-the-shoulder glare as a mother trots away from a lost calf.
