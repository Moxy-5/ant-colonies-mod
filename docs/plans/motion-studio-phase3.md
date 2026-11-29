# Motion Studio, phase 3: animals that touch (what is left)

**The finished parts are deleted here** (the user, 2026-11-28: "just delete the old phases that were already
completed"). Their full record (every measure, pick and check) stays in git: this file at commit `6b2f7956`
(`git show 6b2f7956:docs/plans/motion-studio-phase3.md`), and a bullet each in `docs/HISTORY.md`. Done, in one line
each: step 0 Claude's half (the branches in step); part A, partner moves (spots on the prey's body, riding holders,
the pair checks, strikes that carry themselves, feeding spots: `tools/spots.py`, `Spots`, `Strikes`, `Placement`);
part B, motion as video (`replay_video.py`, `clip_check.py --video`, `--pair`, `--scene`, `--ref --cycle`); part C
step 4 (the turning bench, `turn_report.py`) and step 5 parts 1 to 3 (the lioness's eight walk turn clips played by
the game, `Turns`; gentle bends steered as curves, `Turns.steer`, `steer_check.py`).

## Left
1. **The duets (Neon's play-wrestling plan, `docs/handoff/play-duets.md`; the user's "part 3" is its step 3).**
   Steps 1 (the shared duet tools: `motion_kit` stage helpers, `tools/duets.py`, `clip_check.py --duet`, the duet
   video) and 2 (the lion cubs' `cub_pounce_tumble` and `cub_box_flip`) built by Neon, merged 2026-11-28. **Step 3, the
   otters' two duets** (`otter_rear_spar`, `otter_roll_tangle`, `tools/otter_models.py`, `duets/otter.json`, the
   cubs' and otters' videos looked at): Claude, `claude/otter-duets`, below. **Step 4** (the game: a species-neutral
   `Duets.java` in the framework, wired into the cubs' play and the otters' bouts, `checkDuetTables`, a film, tests):
   **built 2026-11-28** (below); its game tests and film (`tools/film/play_duets.film`) wait for the user's go.
2. **Part C, the turns' in-game check (waits for the user's go to run the game).** The turning bench filmed again
   (`tools/film/turning_bench.film`, then `python tools/turn_report.py run-film/screenshots/turn_lioness`), the turns
   frame by frame from three sides, the `land` tests. The newest turns are on `claude/turns-fix` (BUGS 500 fixed
   offline; the review's R12-89 to R12-93 fixed: a corner's turn is the corner's own angle, `Turns.bendOf`); R12-94 to
   R12-107 open (`docs/reviews/full/round-12-animation-engine.md`, "Third look").
3. **Part C, the trot's turns.** Neon has made the buffalo's walk and trot turn clips (16, `body_plans/buffalo.json`
   `turns`); the game hands turns only to the lioness so far (`LionEntity.handedHeading`). The lioness's trot turns
   are still to make.
4. **Part C step 6, starts and stops (my pick: clips that carry their own travel).** A `start` from standing and a
   `stop` out of the gallop and the charge (Neon: `gallop_start`, `gallop_stop`, `charge_start`, `charge_stop`, its
   live `stop_pitch` and `accel_stride` dropped), made with the kit's `travel` and `on_path` plus Neon's
   `on_path_stride` (each foot held at its touchdown through its stance), entered and left through the clip map; walk
   and stalk ones only if their feet still slide once BUGS 486 is fixed. Checks: `clip_check.py --switches`, the bench
   again, the course scenes and the `land` tests. Neon waits on this for the lion's trot and gallop turns and starts.
5. **Part B, real footage on a real animal:** `clip_check.py <animal> <clip> --video --ref <video> --cycle <s>,<e>`
   is built and proved on a made-up video; it waits for a short real video from the user (Claude downloads nothing
   without asking).

## Not in phase 3
- **Clips still wanted for the animation rework:** the drag (idea 42), forepaws holding the carcass; the cow's cheek in
  a throat holder's neck. (Neon's lion batch 1 made `cling`, `pant`, `hit_recoil` and fixed the hold jaw; its buffalo
  batch 2 fixed 466, the calf gaits of BUGS 378 and the carcass; `docs/plans/lion-hunt-animations.md`.)
- **Small game fixes (for `docs/plans/lion.md`):** the carcass tilted to a slope, holders stepping clear as a dying cow
  rolls, a third lioness gripping mid-sink behind the cow's clock, a feeding spot kept through a save.
- **Phase 4** (the replay key 9, a recording turned into a test 10, the server's ghost 18, the tests 45 and 46): on
  hold. **Phase 5**, the studio and the user's eye (Neon's lane): 4, 48, 49, 50, and the overlays 17 and 19.

## Step 3, the otters' duets (built 2026-11-28, branch `claude/otter-duets`; the user: "start part 3 of the animal maker engine upgrade")
Neon's spec (`docs/handoff/play-duets.md`, part 2), built in Claude's otter maker (`tools/otter_models.py`, section
"DUETS"), with Neon's tools unchanged. Neon's steps 1 and 2 were finished but not committed in `C:\Ant Mod\neon-studio`;
committed there as Neon's stage (`2867d19d`, pushed) and merged. Every number is my pick (animals are fun first).
- **`otter_rear_spar`** (3.6 s, `duet_rear_a` and `duet_rear_b`, dry bank or 1-deep shallows, arena 46 px): the two
  stand 44 px apart (their idle noses 2.2 px apart); A pokes B's nose (B flinches its head back), both rise onto the
  hind legs and tail, B 3 ticks later, each stepping in 8.5 px on its hind feet (stepped, never slid), then box: three
  call-and-answer paw clashes (A's left on B's right, B's left on A's right, again), an S down each spine (the hips,
  which carry the planted feet, never turn), open play gapes, chins up on each swat; A lunges a mock bite over B's
  head while B drops onto its front feet and scoots back the way it came, ducking low; A drops and steps back.
  **Found on the way:** an otter's arms are short for its body: reared, its shoulders sit about 11 px from the middle
  and an arm reaches 7, so the first spacing left the paws 1.8 px apart and a chest pat out of reach (all three swats
  are paw clashes now); dropping onto the front feet throws the head 7.8 px forward, which cancelled B's scoot back,
  so B ducks low instead of away.
- **`otter_roll_tangle`** (4.0 s, `duet_tangle_a` and `duet_tangle_b`, dry flat ground only, arena 40 px): B stands
  side on (facing stage +x); A scoots in low (one hop, all four feet up) and bumps B's shoulder with its nose; B flops
  onto its back past belly-up (so its paddling legs lean away from A) and wriggles; A reaches its neck down and nibbles
  the side of B's neck (aimed at the nearest of B's neck to A's neck root: over the top of B it sank into B's chest,
  which lies 9 px high on its back); B's right forepaw (the one on A's side while it lies on its back) pushes A's snout
  up and away; B rolls back up with its paws tucked, A is shoved back 9 px and tips onto its left side, then
  corkscrews up turned 90 degrees to stand parallel to B (ready for a rest side by side). A body lying or rolling is
  set on the ground from its own boxes each tick (`_ground`, `_floor`); a limb or neck on a rolled body is aimed by a
  small search over its joints (`_reach`), since the leg solver works only in the side plane.
- **Checks** (`clip_check.py otter --duet`): 0 flagged on both: no body cutting over 1 px (worst 0.8, B's pushing
  foreleg against A's head), soft paws and noses at most 1.0 px in; beats: nose poke +1.33 px, paw clashes +0.04,
  +0.18, +0.31, shoulder bump +0.49, nibble +0.18 (at 1.45 s; the nose pulls back between nips), paw push -0.68 (the
  paw on the snout); planted feet 0.00 to 0.07 px a tick; ground clean; the spar's lowest head top 13.69 px, over the
  surface's 11.3; entry and exit seams clean. `clip_check.py otter "duet_*" --switches --fresh`: 0 of 4 clips, 0 of 8
  switches flagged. In the plan: the four clips in `feet_free` and `feet_up_ok` (paws up while reared, every foot up
  while rolling), `duet_rear_b` and `duet_tangle_a` in `tuck_ok` (Neon's way for the cubs) after their elbows pressed
  0.7 and 0.9 px into the chest for a tick or two (B landing from the duck, A tipping over); the spar's raised paws
  splay their elbows out (they had pressed 1.2 px in). The otter's 41 older clips are unchanged to the number.
  `duets.py --check`, `body_plan.py check`, `spots.py --check` pass.
- **Videos** (`clip_check.py <animal> --duet --video --cams side,three-quarter,above --slow 2 --fixed`, in
  `references/anim_lab/<animal>/video/`): `vid_duet_otter_rear_spar.mp4`, `vid_duet_otter_roll_tangle.mp4`, and the
  cubs' `vid_duet_cub_pounce_tumble.mp4`, `vid_duet_cub_box_flip.mp4` (Neon's sandbox could not draw them). Claude
  looked at the same moments as contact sheets (`--times`): the cubs' two duets read cleanly from all three sides.
- **Next, step 4:** built, below.

## Step 4, the game plays the duets (built 2026-11-28, branch `claude/otter-duets`; the user: "Start step 4")
Not run in the game yet (the user, for this engine work: "dont run in game tests just yet wait for my confimation").
- **`framework/.../entity/body/Duets.java`** (species-neutral): reads `assets/<mod>/duets/<animal>.json` (`Duets.of`,
  `reloadAll` for the film's watch mode); `Duets.Stage` turns the stage into the world with the tools' own sums
  (`motion_kit.stage_to_world`, `Spots.world`: x the stage's left, -z its forward, a heading + left);
  `Stage.between` sets a stage between two animals where they stand (the line from A's first spot to B's along the
  line between them, round their middle: each walks least); `Duets.fits` checks the arena (every block column its
  ring touches: a full block top at the stage's height, two open blocks over it, no water, or for a `water_ok` duet
  water a block deep at most; no other animal in the ring at least half as wide as the smaller partner);
  `Duets.Player`, one an animal: its synced `Show` (the duet, its part, the stage, the start's game time, where it
  stood, its partner's id).
- **How the two stay together (my change to Neon's spec, which had B ride A):** each partner keeps the same synced
  show, and the server and every screen work out both one's places from the same clock, as a block move is played
  (`BlockMoves`): the server sets each on its spot every tick through `Placement` (nothing pushes it, its walk's
  leftovers cleared, its height the ground's); a screen sets each on its spot and heading at its own clock
  (`MoveClock`: never follows the server setting the time back) and plays its clip at that moment through the clip
  player's clock (`SteadyController.clock`). No mount, no dismount, nothing left stuck on the other, no drift between
  the two. The start eases each from where it stood onto its first spot over the clips' blend (4 ticks), as its clip
  player blends from idle into the duet's first frame. A cut (either hurt, its partner gone or out of the duet,
  nothing under its feet) leaves it where its last spot put it: on the arena's open flat ground.
- **The otters (`OtterEntity.Bout`):** a round is a duet where one fits: the first round the rear spar (its own nose
  poke opens it), later rounds either (the roll and tangle on dry ground only); stage `GATHER` (each walks straight
  to its first spot and turns there, 3 s at most) and `DUET`; the old poke and rearing stay for where none fits (a
  slope, a narrow bank, a third otter in the way, a mother and her pup). Chirps at the touches, a splash where they
  meet in the shallows (paw clashes, the drop).
- **The cubs (`LionGoals.CubDuet`, `CubDuetGoal`):** a cub's wrestle with a sibling its size, lying, sitting or
  standing calm, is a duet when one fits: tried between the two, then out in front of the pride's beds an arena's
  width at a time (twice; at the den the pride lies in a row, and between two cubs' beds an adult lies too near: my
  pick, as real cubs play just out from the resting pride). Both get up, walk to their spots, turn, play it, and go
  back to their beds. Squeaks at the touches, a soft growl at the shove off.
- **Tags for films and tests:** `play.duet.<name>` picks a duet (and a cub's next play is its wrestle),
  `play.noduet` keeps the old way.
- **Checks:** `checkDuetTables` in the build (`python tools/duets.py --check`); unit tests `DuetsTest` (the stage's
  sums against the tools', a stage between two, a side-on duet, the ease, sizes, the synced show) and
  `DuetTablesTest` (the savanna's four duets read, their gaps); `./gradlew build` passes. **Game tests written, not
  run:** `river`: `twoOttersPlayTheRearSparDuetToItsEnd`, `twoOttersPlayTheRollAndTangleOnDryGround`,
  `ottersAmongPostsPlayTheOldWayNoDuet`, `aHurtOtterCutsTheDuetCleanly`, `twoOttersSparInTheShallows`; `land`:
  `twoCubsWrestleADuetAndGoBackToTheirBeds`, `twoCubsBoxAndFlipADuet`, `aHurtCubCutsTheDuetCleanly`; and the two old
  otter play tests and the den's play test changed to count the duet (box 2: on purpose). **The film:**
  `tools/film/play_duets.film` (each take frozen on its duet's first tick, a tick a picture from three sides, all
  recorded; the cubs on the new film stage `cub_duets`).
- **Unsure until the game is run:** whether an otter in water a block deep stands on the bed (the arena check wants
  its feet on a block top; afloat it plays the old way); how often a real bank or den has an arena free.
