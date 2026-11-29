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

## Batch 2 — Cape Buffalo Defense, Grazing, Turns & Calf Pass (`tools/buffalo_anims.py`, `tools/buffalo_models.py`, `body_plans/buffalo.json`) — **COMPLETE (2026-11-28, `neon/studio`)**

### Adjustments to existing clips (from watching `lion_hunt_film-cow` & `turn_buffalo`)
1. **`charge_headbutt` & `headbutt`:**
   - Reworked `charge_headbutt` (`1.80 s`, `RUN_UNTIL=16`, `CHARGE_HIT=24`) with real-speed charging strides (`0..0.80 s`) into wide braking hoof-slam plant into an explosive UP/OUT horn-launch strike; reworked `headbutt` (`1.25 s`, `HEADBUTT_HIT=9`) with coiled boss dip into a grounded front-right power-lunge stomp (`0` flags).
2. **`charge` real-speed stride (`79.365 px/s` / `4.96 b/s`) & `flee` gallop:**
   - Rebuilt `charge` (`0.45 s`) to run at `~1.0×` at pursuit speed (`4.960 b/s` at `1.0×`) and added dedicated panic `flee` (`0.45 s`, `79.365 px/s`: head strained high, wide eyes, pinned ears, high alarm tail).
3. **`graze_down` / `graze_loop` / `graze_up` split + deepened `graze` / `drink`:**
   - Split grazing into `graze_down` (`0.85 s`), looping `graze_loop` (`3.20 s`), and `graze_up` (`0.85 s`, registered in `postures.grazing`), and deepened `graze` (`4.00 s`, preserving `GRAZE_HEAD_DOWN=9`, `GRAZE_BITE=30`, `GRAZE_HEAD_UP=69`) & `drink` (`3.60 s`) so the muzzle reaches grass/water (`head minY +0.04..+0.31 px`, `0` ground clip).
4. **`held_sink → rest_up` tail flick (`BUGS 466`) & `death` / `carcass` grounding:**
   - Aligned resting/held tail & ear poses so `held_down → rest_up` (`1.0 px`) and `held_sink → rest_up` (`0.8 px`) pass with `0` flags while keeping haunch-biting lioness clear (`0.0 px` overlap).
   - Grounded `death`, `death_down`, and `buffalo_carcass.animation.json` (`chest minY=0.00 px`, `hips=0.75 px`, `horns=1.24 px`, `0.00 px` tail clip) and re-synced lion/lioness/cub `spots/` (`feed` jaw miss `0.000 px`).
5. **16 Buffalo turn clips (`walk_turn_*` & `trot_turn_*`), `block_moves`, and mud masks:**
   - Upgraded `BuffaloRig.solve_legs` with singularity-free 3D bend-plane alignment and authored 16 zero-slide 90° turn clips (`walk_turn_{left,right}_{0,25,50,75}` & `trot_turn_{left,right}_{0,25,50,75}`, `0.002–0.023 px/tick` planted foot slide) + `turns` config in `body_plans/buffalo.json`.
   - Exported `block_moves/buffalo.json` with `lead_ticks=5`, multi-size cow (`0.9`) & bull (`1.0`), and slower `2.40 s` climb / `2.10 s` descent; generated all 4 mud masks (`buffalo_mud_{low,full}.png`, `buffalo_calf_mud_{low,full}.png`).
6. **Calf gaits (`BUGS 378`) & bespoke hornless Buffalo Calf + toggleable `horns` bone:**
   - Added `calf_walk` (`19.36 px/s`), `calf_trot` (`43.98 px/s`), and `calf_charge` (`130.21 px/s`) wired under `gaits.*.young` (`below: 0.72`) so `Gaits.java` picks them automatically.
   - Extracted adult boss + sweeping horns onto dedicated `horns` child bone (`parent: "head"`) with enclosed cranium dome underneath, and sculpted bespoke hornless `buffalo_calf.geo.json` (`149/250` boxes, `36` bones) + `buffalo_calf.png` (warm russet coat, `1.38×` floppy leaf ears, flat non-humped barrel, lanky legs).

### New buffalo defense clips (Batch 2)
7. **`threat_stomp` (`1.60 s`) & `head_toss` (`1.35 s`):** Alternating heavy front-hoof ground-slam stomp and sharp low-to-high defiant horn toss & shake.
8. **`retreat_lookback` (`1.44 s`):** Exact 2 trot cycles (`22.222 px/s`) with 56° over-the-shoulder glare as a mother trots away.

### Batch 2 Offline Verification
- `spots.py --check`: PASS (`lion`/`lioness`/`lion_cub`/`buffalo` synced, `0.000 px` feed height error)
- `body_plan.py check`: 27/27 OK
- `clip_check.py buffalo "*" --switches --fresh`: **0 of 54 clip(s) flagged, 0 of 178 clip change(s) flagged**
- `clip_check.py buffalo --model buffalo_calf --size 0.4 ...`: **0 of 9 calf clip(s) flagged**
- `steer_check.py buffalo --clips` & `--gait walk`: **passed**
- Watched 9 rendered `--video` `.mp4`s directly (`charge_headbutt`, `headbutt`, `charge`, `flee`, `graze_loop`, `threat_stomp`, `trot_turn_left_0`, `death`, `buffalo_calf` `calf_charge`).
- Handoff card: `docs/handoff/buffalo.md` + `docs/HANDOFF.md`.
