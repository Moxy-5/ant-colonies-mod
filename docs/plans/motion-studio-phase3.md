# Motion Studio, phase 3: animals that touch (planned and started 2026-11-26)

The user, 2026-11-26: "while another branch does bug fixing lets start part 3 of improving the animal maker engine".
Phase 3 of `docs/plans/motion-studio.md` (ideas 31 to 41): the lion and the buffalo first, the hold's hand-placed oval
and fixed ticks replaced by spots on the prey's drawn body. Phase 1 (the replay page) is still open in Neon's lane; this
phase needs only the phase 0 recordings and `tools/pair_report.py`, so it does not wait for it. Animals are fun first
(CLAUDE.md, 2026-11-14): every number here is my pick unless measured. Branch `claude/motion-phase3` (worktree
`.claude\worktrees\motion-phase3`, from `claude/review-fix-2`).

## Phase 3 now (tidied 2026-11-27; the user: "its kind of a mess")
**Why it was a mess:** phase 3 was started before phase 2, so the numbers crossed. The first phase 2 (gaits) was built
2026-11-25 and its plan deleted; phase 3 built its steps 1 to 5 (partner moves) on 2026-11-26; its glue ideas, first
called "phase 3b", became the new phase 2 (built 2026-11-27); Neon's "phase 3c" (videos and living motion) was folded
into `docs/plans/motion-studio.md` as its parts H and I. Checked 2026-11-27 against Neon's own file (`neon/studio`,
commit 7ca907b2): every idea of Neon's is there (57 to 59 built in phase 2, 60 to 64 in parts H and I), nothing lost.
**From now on there is no 3b or 3c. Phase 3 is this file, in three parts:**
- **Part A, partner moves (ideas 31 to 41): built** (steps 1 to 5, the record below). What it left, and where each
  goes: "Not in phase 3" at the end of this section.
- **Part B, motion as video** (Neon's 60 to 62): steps 1 to 3.
- **Part C, living motion** (Neon's 63 and 64), measured first and rethought as clips: steps 4 to 6.
- First, **step 0**, the branch sync Neon asked for.
- **The Motion Studio's whole phase list was remade 2026-11-27 with all of Neon's ideas written out in full** (the
  user: "Could remake the phase list with all of neons ideas"): `docs/plans/motion-studio.md`, "The phases". Every
  idea from 1 to 64 has one place there (built, next, later, or not kept); parts B and C below carry Neon's own words.

### Step 0: the branches in step (before Neon is back, about 2026-12-02; no code)
Neon's note asked for this first and it has not happened. `neon/studio` has none of the Motion Studio's work since
phase 0 (149 commits behind: no `tools/recording.py`, `replay.py`, `spots.py`, no `Placement` in the framework), and
`master` stops at `claude/review-fixes` (2026-11-25). Neon's makers on its own branch still write plans the old way, so a
re-export there would drop the `spots`, `holds`, `strikes` and `postures` tables that phase 2's `keep_sections` now
keeps. So: the full run and the whole guard set (the rules before a merge into `master`), the merge into `master` (the
user's yes first), and a line on `docs/HANDOFF.md` asking Neon to merge `master` into `neon/studio` before any new clip.
**Claude's half done 2026-11-27** (another session, the user: "Start step 0"; branch `claude/master-step0`, now
`master`; the note on `docs/HANDOFF.md` written). Left: Neon's merge of `master` into `neon/studio`.

### Part B: motion as video (Neon's 60 to 62)
**Why first:** making animations faster comes first (the user), and the animation rework (every clip redone) comes
next; a video sent to the user's phone shows timing and weight that stills miss. **Said plainly:** Claude cannot watch a
video. It checks the same frames as picture strips; the videos are for the user's eye and Neon's.
1. **A recording to video (60).** `python tools/replay_video.py <scene> --pick <animal> [--from t --to t]
   [--cams side,front,above] [--slow 4]`: the replay page drawn frame by frame by the headless browser
   `replay_strips.py` already uses (the recorded parts, nothing re-imagined), the cameras side by side in one frame,
   played at 1x then slowed, a bar under it with the tick, the clip, the play speed and a red mark for each sliding foot
   (the one feet rule in `tools/recording.py`). An mp4 into `references/replay/video/` (ffmpeg, as the guard films).
   Its own check: one frame matches `replay_strips.py`'s picture of the same tick.
   **Built 2026-11-27 (branch `claude/motion-video`; the user: "Start step 1 of phase 3"), below.**
2. **A clip to video, no game (61).** `python tools/clip_check.py <animal> <clips> --video` (my pick over a new tool:
   the checker already poses every clip as the game draws it, with `--switches`, `--pair`, `--scene` and `--size`).
   Neon's full idea: the same mp4 as step 1 (several cameras side by side, 1x then slowed, the bar) straight from the
   model and clip files: one clip on a floor whose lines move under it at the clip's own stride (a treadmill: a planted
   foot that slides shows against them), a `--switches` blend from one clip into the next, a `--pair` scene of two
   animals with the ground and red marks for parts inside each other and for sliding feet. In seconds, without
   Minecraft, so Neon can watch every animation moving before filming it or building the user's viewer page.
   **Built 2026-11-28 for clips and clip changes (branch `claude/motion-clip-video`; the user: "Start phase 2 of the
   animal maker engine", read as this step), then its pairs and scenes (the user: "I meant phase 3 part 2"), below.**
3. **Real footage beside it (62, grows idea 47), small, last.** `--ref <video> --cycle <start>,<end>`: a trimmed video
   of the real animal the user gives (Claude downloads nothing without asking), its marked stride stretched to the
   clip's length (cycle-matched), side by side in one mp4, so the real cadence, weight shift, spine flow and wingbeat
   timing are set against the clip directly, not from slices of stills.
   **Built 2026-11-28 (branch `claude/motion-b3`, the night the user slept: "complete the rest of the animal maker
   upgrades while I sleep"), below; proved on a made-up stand-in video, waiting for a real one from the user.**
Checks: each tool's self-test; the lion hunt film and the feast bench turned into videos and sent to the user.

#### Step 1, built (2026-11-27)
- **`python tools/replay_video.py <scene> --pick <animal> [--from t] [--to t] [--cams side,front,above] [--slow 4]
  [--fixed] [--no-paths] [--check]`** writes `references/replay/video/<scene>_<animal>_<from>-<to>_<cams>[_fixed]_s<slow>.mp4`:
  the replay page drawn moment by moment (each camera 640 by 480, side by side), every other animal see-through, the
  foot paths drawn, played at the game's speed then `--slow` times slower (`--slow 1`: one pass). Under the pictures a
  bar: the pass, the animal's game tick and seconds into the range, its clip with play speed and how far in, each foot
  (dark down, red sliding with px a tick, light lifted), and a line along the range with a red mark where a foot slides,
  a blue one after ticks not recorded, and the place now. Without `--to`, 200 game ticks. Neon's own note (its file on
  `neon/studio`) added `--fixed` and the see-through animals: both in.
- **Timing (my picks):** each moment lasts the scene's clock till the next (the client's ticks, one a tick through a
  stepped burst, so 1x is the game's speed; the feast bench draws two moments a tick and plays right); a clock step over
  4 ticks (ticks not recorded) plays as 4; 60 frames a second, so a moment a tick is always 3 frames; the real-speed
  pass rests 0.5 s on its last moment.
- **Drawn on the graphics card:** the software drawing every check picture uses took 0.15 s a camera picture (a
  60-tick range: 2 minutes); `viewer_shot.Browser(gpu=True)` draws on the computer's card (the RTX 3080: 0.035 s a
  moment for three cameras, the same range in 25 to 40 s with the page built), falling back to software where there is
  none. The check below proves the card draws what the software draws (2 of 255 apart).
- **The page's own loop held:** the stage redrew the scene behind every picture (doubling the software drawing's time);
  `Replay.hold(true)` (`st.held` in `viewer_common.js`) stops it while a tool draws each picture itself. The strips use
  it too (their pictures unchanged). Also on the page: each row's `clock` and `gapBefore`, and `snap`'s JPEG option.
  `replay_strips.opened` is the one way both tools open a recording.
- **Its own check (`--check`):** the frame of the range's middle moment and the one 4 game ticks before, read back out
  of the mp4, against `replay_strips.py`'s picture of the middle moment (same range, same cameras): must match (under 8
  of 255) and the other must match worse by 1. Feast bench, lioness walking (ticks 130 to 190): 2.06 against 13.45;
  lying down into the feed (214 to 279): 1.93 against 3.74; one camera, one pass: 3.25 against 17.83. A reading made 4
  ticks late on purpose: 16.05, FAILED.
- **Not done yet:** the lion hunt's video (its recording is gone from `run-film` and the old page predates the feet
  rule's move; a re-film waits for the game to be free: another session's game tests were running).

#### Step 2, built (2026-11-28)
- **`python tools/clip_check.py <animal> <clips> --video [--cams side,front,above] [--slow 4] [--plays 2] [--fixed]
  [--no-paths] [--size s] [--model m]`**, and with `--switches` a video of each clip change checked:
  `references/anim_lab/<animal>[_size<s>]/video/vid_<model>_<clip>.mp4` and `vid_sw_<a>_<b>.mp4`. Each clip runs its
  checks as before, then its video. The new `tools/clip_video.py` does the work.
- **One drawing for both (the starting idea):** the clip is posed exactly as the checker poses it (the path, the dragged
  tail, a flight's rise; a clip change through the checker's own blend rule, now one class, `clip_check.Blend`, which
  `switch_poses` uses too), written as a recording in the game's own format (each bone's 3x4 matrix a moment, the boxes'
  corners in the bone's frame, the blocks round it; `run-film/clip_video/<animal>/<name>/`), and handed to step 1's
  `replay_video.make` (step 1's command made callable, with an output path and the bar's words "clip tick"). So an
  offline clip and a game film get the same cameras, bar, see-through neighbours and feet rule, and the recording opens
  on the replay page too (`python tools/replay.py <its folder>`). The game's frame was measured, not guessed: on the
  feast bench's recording a lying lioness's offline pose fits the game's with x mirrored, turned by 180 degrees plus
  the yaw, a model pixel 1/16 block, to 1e-9 of a block; the boxes are stored mirrored, as GeckoLib bakes them.
- **The ground:** a walk (the plan's `checks.walks`, else its stride note: `clip_check.ground_speed`, now the one rule
  the walk check and the video read) walks over still ground at its own speed and the cameras follow it, so the ground
  moves under it like a treadmill. Proved on the buffalo's walk: a planted foot moves 0.014 px a tick (middle) at its
  own speed, 0.051 at 1.1 times, 0.244 at 1.5 times, 0.486 with no moving ground (its walking speed). A move with its
  own path crosses its scene's real blocks (a step up or down, a bank and its water, open water, the perch bar, a floor
  far under a flier), the animal drawn at the size its scene is made for (a block is the scene's own block: the
  monitor's `climb_up_850` is a monitor at 0.85 on a one-block step, as the game draws it). A clip change is shown on
  flat ground, the ground's speed eased from clip a's to clip b's over the blend (my pick), clip a shown up to 1.5 s
  from the moment the check judged (R12-11). A walk with no speed in its plan walks on the spot and says so.
- **Red marks:** the parts inside a block, by the strips' own rule (`clip_check.inside_points`, taken out of `strip`),
  go into the recording as each moment's `marks` and the replay page draws them as red dots (a new layer; game
  recordings have none, so their pages are as before).
- **Timing (my picks):** three moments a tick (the game's drawing at 60 frames a second, a new pose every frame at
  1x); a loop plays twice (`--plays`), a clip played once plays once and holds its end half a second. About 10 to 55 s
  a video on the graphics card (most of it the page and the frames, not the browser's start).
- **Its own check, every time:** the recording read back gives every box corner within 0.01 px of where the checker
  poses it (all tried: within 0.0001). Self-tests (`tools/engine_selftest.py`): a bone moved a pixel in the file is
  caught at its moment; the treadmill keeps the buffalo walk's feet still and shows a walk carried 1.5 times too fast.
  Step 1's own check on the feast bench after the change: 2.06 against 13.44, passed.
- **Tried:** the lioness walk (and at size 0.5), the monitor's `climb_up_850` and `water_in_1000`, the tilapia's swim,
  the bullfrog's hop, the martial eagle's `perch_idle` and `fly_flap`, the buffalo's `held_sink` and its ten clip
  changes (`held_sink -> rest_up` is BUGS 466's tail flick). Frames read back from each video and looked at.
- **What the first videos found (the feet rule on clips it never judged before, for the animation rework):** the
  monitor's climbs drag their feet: on `climb_up_1000` the front left foot moves about 8 px forward over 4 ticks
  while 0.1 to 0.7 px inside the ground (it shuffles instead of lifting), and planted feet slide up to 4.8 px a tick
  in the push (`climb_up_1000` and `climb_down_1000`, every foot); the lioness's walk keeps its feet planted
  (0.004 to 0.009 px a tick, the middle) but its hind feet settle up to 0.75 px a tick as they land and lift; the
  monitor's plan has no walking speed (no `checks.walks`, no stride note), so neither the walk check nor the video can
  judge its walk's feet (BUGS 480; the crocodile's and crab's walks too). The climbs: BUGS 479.
- **Pairs and scenes, built the same day (the user: "I meant phase 3 part 2", phase 3's part B):**
  `python tools/clip_check.py <holder> [holds] --pair <prey> [--spots a,b] --video` runs the pair check as before,
  then a video of each prey clip with every spot checked held at once (`--spots` for fewer; my pick over a video a
  spot: the same lioness on three spots is three videos with one finding): `<holder>/video/vid_pair_<hold>_<prey>
  <size>_<clip>.mp4` (the prey's size in the name: one hold is paired with a grown buffalo and a calf).
  `python tools/clip_check.py <prey> --scene <pose> --video` runs the scene check, then a video a size: the prey, each
  spot taken by one of the forms its pairs allow there (my pick: the forms in turn, spot by spot; the check itself
  tries every form at every spot, which no one video can show), and round a carcass the full lions lying where the
  game lays them (`LionHunt.lieByKill`, the forms in turn, rank by rank, their `rest` loop playing; the check holds
  them at its middle): `<prey>/video/vid_scene_<pose>[_size<s>].mp4`.
- **One placing:** the animals are placed by the checker's own `Pair` (the spot tables, the holder's feet on the ground
  facing in along its spot's way out, a holder riding its sinking prey), each a recording of its own in one folder
  (the format always held several; the page and the video already show several), the prey drawn facing east from
  the middle of a block. A holder's place between two ticks is the spot table's row between them, as the game draws
  a rider. `clip_check.place_point` is now the one placing of a holder, a lion lying by the kill and the videos (it
  was written twice in the checker).
- **Red marks, one rule:** `clip_check.in_each_other` (taken out of the pair strip and made whole): each body's
  points deeper than 1 px (`BODIES_IN`) in another, but a holder's head and the prey in each other (its bite). The
  pair strips use it too, so they now also mark the prey's parts in a holder's body and one holder's in another (they
  marked only a holder's parts in the prey).
- **The cameras:** round the holder of the first spot (a scene: the prey), every other animal see-through (the user's
  call of 2026-11-27, kept), fitted to the space the prey and every holder take up, in the picked animal's own frame
  (the page's `Replay.fit(..., names)`, `replay_video.make(fit_with=...)`; fitted to the holder alone, a buffalo at
  its jaws was cut off; fitted to everyone, the lions lying 5 to 8 blocks out made the carcass a speck, so they are
  left out of the fit and show where they fall in view).
- **Its own check, every time, stronger:** every animal's every corner at every whole tick read back against the
  checker's own placing (`Pair.holder_posed`, `Pair.prey_posed`, `place_points`), now where it is in the world (the
  recorded place as well as the bone's matrix: a check of the matrices alone passed an animal drawn from the wrong
  place); all within 0.0001 of a sixteenth of a block. A new self-test: a lioness biting a buffalo read back where
  the pair check puts them; the holder's place moved a sixteenth in the file is caught at that moment (28 tests).
- **Tried:** the lioness's `bite` on an idle buffalo (rump and both flanks, 88 ticks, about 30 s), `hold_sink` with the
  buffalo's `held_sink` (five holders riding it down; the red marks sit where the check flags the neck holders'
  bodies 1.7 px in the buffalo, and the jaws 5.6 to 5.9 px over their spots, both known), and the buffalo's carcass scene at both sizes (a grown cow and a calf: four feeders, a lion, a lioness
  and a cub in turn, and six lions lying round it, 128 ticks; about 10 minutes for the check and both videos, most of
  it posing eleven animals and finding their parts in each other 385 times, 82 and 43 s drawing). All checks within
  0.0001 of a sixteenth of a block.
- **What they showed:** the rump lioness's hind feet slide 0.24 to 0.27 px a tick for a third of a tick at each bite
  (clip tick 4 of `bite`: its lunge; about a fifth of a model pixel in all, too small to see; the clip's own, not the
  placing's). The carcass videos show the scene check's own crowding (BUGS 467) where it happens: red on the carcass
  between neighbouring feeders, legs and manes in each other; nothing new.
- **Left:** `--hold` (a catch in the jaws); a hop or leap's own travel (the bullfrog hops on the spot: its plan gives
  the hop no ground speed); step 3 (62), when the user gives a real animal's video.

#### Step 3, built (2026-11-28)
**What was built (idea 62):** `python tools/clip_check.py <animal> <clip> --video --ref <video> --cycle <start>,<end>`:
one looping clip's video (step 2's, the cameras side by side, real speed then slowed) with one more picture beside the
cameras, the real animal's footage. The user marks one stride in the video by its start and end in seconds; that
stride is decoded once (60 frames a second, my pick: the game's drawing rate) and stretched to the clip's loop, so at
every moment the footage shows the same point of its stride as the clip (a quarter through the loop, a quarter through
the stride), in the slowed pass too and in every play of the loop. The picture's foot line says where in the real
video it is and how much the stride was stretched (`x0.80`: the footage plays at 0.8 of real time, so the clip's
stride is a quarter longer than the real animal's): the cadence told at a glance. The footage keeps its own shape
(fitted into the tile, dark round it). `tools/clip_video.py`'s `Footage`; `tools/replay_video.py` takes one more
picture beside its cameras (`side`), so a game film's video could carry footage too later (not wired: no ask yet).
Out: `references/anim_lab/<animal>/video/vid_<model>_<clip>_ref.mp4`.
- **Its own check, every time** (`Footage.check`): three frames of the real-speed pass read back out of the mp4 must
  show the footage frame of their stride point (mean difference under 8 of 255) and match the frame half a stride off
  worse (or their timing is said to be unproven). A failed check makes no video count as made (the command stops).
- **Self-test** (`tools/engine_selftest.py`, `real_footage_follows_the_clips_stride_and_a_frame_off_its_stride_is_caught`):
  a made-up video whose brightness rises with time stands in for the footage: the stride 0.5 to 2.0 s on a 1 s loop
  shows at each point of the loop the frame of the same point of the stride (the second play of the loop too, another
  clip never matched); footage shown half a stride off is flagged (42 of 255 off), then the right footage passes. No
  browser, so it stays quick in the build; skipped where there is no ffmpeg.
- **Refused plainly:** `--ref` without `--cycle` (or the other way), more than one clip, `--switches`, `--pair`,
  `--scene`, `--hold`, a clip that plays once (`roar`: a strike or a call has no stride to match), a stride past the
  video's end, a missing file.
- **Tried:** the lioness's `walk` (1.22 s loop) beside ffmpeg's test picture with its running counter (4 s, wider than
  the tiles), its stride marked 0.5 to 1.7 s: 148 moments, 13 s of video, made in 24 s; the check passed (every
  frame within 1.07 of 255 of its footage frame); a frame looked at: the lioness 5.3 ticks into her walk (0.22 of
  it), the footage at 0.75 s (0.22 of the marked stride). **Not tried on a real animal:** there is no real footage
  on the PC, and Claude downloads nothing without asking. To use it: give a short video of a walking lion (or any
  animal with a clip), and say or let Claude find where one stride starts and ends (the same foot down twice).
- **Left:** a game film's video with footage beside it (`replay_video.py --ref`, the same `side`), when wanted.

### Part C: living motion (Neon's 63 and 64), measured first
**What the code says (checked 2026-11-27):** the ants' `BodyTurn`, which Neon's 63 names as its pattern, bends no spine:
it eases the whole body's heading after the head. A big animal turns like a turntable (up to 20 degrees a tick, its
planted feet turning with the body, so likely skating in every turn: not measured yet), and a start or stop is a
straight blend. Neon's 63 and 64 add live layers on top of the clips (a bend, then `stop_pitch`, `turn_lean`,
`accel_stride`). Bending a body live and fixing the feet after is the starting idea that failed twice on the monitor
(method M1), and three new numbers in every plan pushing on each other is the warning sign "fewer rules" names.
**My pick (to confirm with step 4's numbers): turns, starts and stops become clips the game picks, as it already picks
a gait by speed.** One rule grown, no new live layer. **Neon's way stays beside it as option B** (63 and 64 as Neon
wrote them, in `docs/plans/motion-studio.md`): the user picks between the two once step 4's numbers and video are in.
4. **Measure first: the turning bench.** A film bench in phase 2's way (`until <facts> freeze`, one take per moment): a
   lioness and a cow walking a curve, a sharp turn at the trot, a start from standing to the gallop, a stop out of the
   gallop. Read from the recording: how fast they really turn (degrees a tick), how often and how long, and how far
   their planted feet slide in turns, starts and stops; part B's video of it for the user. My addition: a take of the
   hold, so BUGS 449 (the hunt film misses the hold) is filmed at last. **Then the user gets the numbers, the video and
   the pick before step 5.** The risk to look for: the game's paths turn sharply at block corners, so a turn may last
   too short a time for a turn clip to show; the numbers say.
5. **Turns (63), my pick: turn clips.** A gait may name turn clips (`gaits.walk.turn`: left and right, made with the
   motion kit, the spine bent into the curve over planted feet as the monitor's S-curve already is, at the turn rate
   each is made for). The game reads its own turn rate as it reads its speed and changes clip on the matching
   footfall, the gait change that exists; the checker and the pace report read the same rows. Proved on the lioness
   (the most filmed). **Option B, Neon's 63:** one shared rule in the framework's body code bending each animal's
   spine, neck and tail chain (from its body plan) into the arc of the turn, eased on `DrawClock` so films and play
   agree; the feet then checked in the bench for skating (the live bend's risk, M1). Its smallest form: the hips drawn
   lagging behind the shoulders.
6. **Starts and stops (64), my pick: clips that carry their own travel.** A `stop` out of the gallop (hind legs brought
   under, head up, a short skid) and a `start` (the first strides from standing), made as the strikes are (their
   travel in the clip with the kit's `travel`, `path_note`, `on_path`; the box follows the clip, `Strikes.Ride`'s way),
   and entered and left through the clip map (a gait gets ways in and out, as a posture has). The buffalo's heavy stop
   and the lion's springy one stay each animal's own clips (the engine's rule 5). Fliers: the eagle's `bank_left`,
   `bank_right` and `land_flare` are clips already, picked the same way once the eagle is in the game (not before).
   **Option B, Neon's 64:** an optional layer per body plan (limits `stop_pitch`, `turn_lean`, `accel_stride`) adding a
   small wind-up and settle on quick starts, sudden stops and sharp banked turns, for runners and fliers alike, eased on
   `DrawClock`, each animal's weight (the heavy buffalo, the springy lion, the banking eagle) from its own plan, no
   species rules in the code.
Checks: `clip_check.py` with `--switches`, the bench again (the slide in turns, starts and stops against step 4's
numbers), the course scenes and the `land` tests the lion and the buffalo touch.

#### Step 4: the deciding rule (written 2026-11-28, before the bench was filmed, so the numbers cannot bend it)
The night's scheduled session for this step stopped at its first file read (an approval prompt nobody answered), so
it was started by hand in the morning (the user: "Start the next step of the animal maker engine").
**What is measured** (from the recordings, the game the one truth; my picks for every line):
- **The heading** is the recorded body yaw, one moment a tick. **A turn** is a run of ticks where it changes 2 degrees a
  tick or more (one quieter tick inside the run allowed), 20 degrees or more in all; less is steering, not a turn. Its
  length in ticks and in **strides** of the gait clip it is in (a stride: one loop of that clip at the play speed it
  played); its angle; its top rate.
- **The feet:** the one feet rule (`tools/recording.py`): each planted foot's slide in model pixels a tick at the
  animal's drawn size. **Visible** is a middle slide of the planted feet over 0.5 px a tick (a pixel every two ticks,
  10 a second, which the eye catches at real speed) and at least twice the same gait's straight going.
- **A start** is from standing (under 0.01 blocks a tick) to 90% of the take's top speed; **a stop** from 90% of the top
  speed to standing. Their length in ticks and in strides of the gait at the top speed; the feet in them.
- **The paths:** each corner of the game's route (from `go`, and in the hunt the game's own routes): its angle and the
  ticks from one corner to the next.
**The rule:**
- **Turns.** If the planted feet slide visibly in turns: **A**, clips (a clip's feet are placed by hand and judged by the
  feet rule before the game; a live bend cannot fix feet, the monitor's M1 failed twice on exactly that). Its form by
  the length: a typical turn (the middle one) of a stride or more, turn clips the game picks by its turn rate (the
  plan's step 5 as written); shorter, **a turn as a move**: the clip carries its own turn over its length (as a strike
  carries its travel) and the game hands it the heading, so the turn lasts as long as the clip shows it. If the feet
  do not slide visibly: **B**'s smallest form (the hips lagging the shoulders) when turns are frequent in real play
  (more than one every 10 seconds of moving, in the hunt), else **none**.
- **Starts and stops.** If the speed goes from standing to full, or full to standing, in under half a stride, or the
  planted feet slide visibly in them: **A** (clips that carry their own travel: the clip sets the pace and the box
  follows it). If they already take a stride or more with the feet held: **none** (option B's wind-up would only
  decorate a start the legs already show).

#### Step 4, built (2026-11-28, branch `claude/motion-c4`)
**What was built:**
- **The turning bench** (`tools/film/turning_bench.film`, two scenes, `turn_lioness` and `turn_buffalo`): each walker
  sent with the film's `go` (the game's own route and move control, `HeavyTurn`'s 20 degrees a tick), one take a
  moment, stepped a tick a picture, recorded (`record on 1 all`): `corner_walk` round the end of a wall 3 blocks high (the
  route turns at block corners), `trot_out` and `trot_wheel` (the goal moved behind it at a trot, about 150 degrees, as a
  hunter wheels after a dodging calf), `gallop` (put facing its way, left to settle, then a gallop or the buffalo's
  charge from standing and its stop on reaching the goal). The paces are `gait_changes.film`'s.
- **`python tools/turn_report.py <scene> [...] [--animal name]`** reads every recording of a film and writes
  `turn_report.txt`: the heading's rate by clip, the straight going's feet, each turn (ticks, strides of its gait, angle,
  top rate, speed, its planted feet's slide by the one feet rule), the route's corners and the ticks between them,
  starts and stops; then each gait against the rule above. Gaits are the plan's `gaits` (the order's, then those used by
  name: the lioness's stalk); turns, starts and stops in clips that are not gaits (a posture placed at a kill) are left
  out and counted. Not judged (my picks): a stretch's first 3 ticks after ticks not recorded when the animal moved
  meanwhile (the drawing catching up, `recording.CATCH_UP`), 10 ticks after a teleport (the bench's `tp`: the lioness
  was drawn sliding 1.4 blocks in 3 ticks, 6 ticks after it). Self-test
  (`a_turn_a_start_and_a_stop_are_measured_and_steering_and_a_gap_are_not`): a made-up walk with one 60 degree turn
  (a quieter tick inside), steering of 10 degrees, a gap with a 40 degree jump across it, one start, one stop; its first
  run caught the tool reading the unknown speed after a gap as standing (a start that was not there).
- **The hold filmed at last (BUGS 449 fixed):** `tools/film/lion_hunt.film` waits with `until ... freeze` (the game
  frozen on its own side on the tick the facts read so) for the fight, the hold and the feast. Re-filmed: the rush (game
  ticks 2926 to 2986) and the hold (2985 to 3065) recorded tick by tick with nothing missing between; the first grip is
  lioness 3's leap-bite at 2926, the three lionesses hold till about 3030.
**The numbers** (`run-film/screenshots/turn_lioness/turn_report.txt`, `turn_buffalo/`, `lion_hunt/`; strides are of the
clip it was in, at the play speed it played; **measured again 2026-11-28 with R12-81 and R12-82 fixed**: the first
run took speed and turn rate per picture, not per tick of time, and counted strikes as gait starts and stops; its
numbers are in the review's R12-81. The turns hardly moved; the starts and stops did):
| | turns (every 10 s of moving) | the middle turn | the longest | planted feet in turns, against straight going (px a tick) |
|---|---|---|---|---|
| lioness, bench | 10 (5.3) | walk 7 ticks = 0.28 strides, trot 3 = 0.19, gallop 7 = 0.64 (one) | 115 degrees in 7 ticks (walk, 0.48 strides) | walk 2.41 / 0.02, trot 1.61 / 0.04, gallop 2.55 / 0.11 |
| buffalo cow, bench | 9 (3.4) | walk 4 ticks = 0.27, trot 3 = 0.24, charge 3 and 6 = 0.23 and 1.07 (two) | 111 degrees in 10 ticks (walk, 0.83 strides) | walk 2.54 / 0.03, trot 1.54 / 0.04, charge 2.42 / 0.05 |
| lionesses, the hunt (minds on, from the stalk) | 7 to 8 each (2.4 to 2.7) | stalk 3 to 4 ticks = 0.09 to 0.13 | 59 degrees in 6 ticks (stalk, 0.18) | stalk 1.06 to 3.01 / 0.00 to 0.01 |
| the calf, the hunt (dodging) | 5 (19.6) | 6 to 8 ticks = 0.22 to 0.91 | 106 degrees in 8 ticks (trot, 0.91) | 2.4 to 4.6 (no straight going recorded) |
- **How fast:** the heading turns at most 20.2 degrees a tick (both), `HeavyTurn`'s 20; a turn's top rate is mostly 7
  to 15. Every planted foot-tick inside a turn was over the feet rule's slide (0.15 px a tick). The middle turn lasts
  3 to 7 ticks; the longest 9 and 10.
- **The route's corners** (the heading of its travel): 20 to 80 degrees over 2 to 5 ticks; round the wall's end the
  lioness's route zigzags (+44, -46, -22 degrees within 6 ticks); from one corner to the next a middle of 17 ticks
  (lioness), as few as 2; the buffalo's two gaps 11 and 122. The plan's named risk is real: a corner is a turn of a
  fifth of a stride.
- **Starts and stops:** the lioness's walk start 4 ticks (0.17 strides, its feet 2.17 px a tick, its clips gallop >
  trot > walk: BUGS 486's gallop legs), her gallop start 6 ticks (0.57, feet 1.94, top 7.75), her gallop stop 8 ticks
  (0.81, feet 1.70); the buffalo's first start 4 ticks (0.22 strides of trot, clips charge > trot: 486 again, feet
  2.69), its walk start 4 ticks (0.23, feet 0.14), its charge start 7 ticks (1.26 strides of its charge clip played
  at 2.5, feet 1.45, top 4.38), its charge stop 8 ticks (1.42, feet 0.45, top 1.61), its walk stop 14 ticks (0.91,
  feet 0.26); in the hunt the lionesses' stalk starts 4 to 6 ticks (0.11 to 0.18), the calf's starts and stops 4 to
  16 ticks (0.32 to 2.06 strides), feet 1.7 to 4.1. Left out as not a gait's (R12-82): the elder's "gallop stop" of
  the first run (her `takedown_pin`), the cow's "walk start" (her `charge_headbutt` lunge), and the lionesses' stalks
  that stop in `ambush_freeze` (a freeze clip of its own; the corrected speeds see these stops, the first run did not).
- **Found on the way:** BUGS 486, a start from standing plays a faster gait's legs for its first ticks (the stride kept
  while standing).
**The pick, by the rule (to confirm with the user before step 5; the user, 2026-11-28: "Put that question in the neon handoff for their input", so asked of Neon on `docs/HANDOFF.md` too):**
- **Turns: A, a turn as a move.** The planted feet slide visibly in every turn of every gait, 20 to over 100 times the
  straight going's, so clips (a live bend cannot fix feet). The middle turn is 3 to 7 ticks, a tenth to a third of a
  stride, so not clips picked by the turn rate (they would barely start): the turn clip carries its own turn over its
  length and the game hands it the heading. **What it means for step 5 (my reading, to measure there first):** a turn
  then lasts about a stride instead of 3 to 7 ticks, so the body arcs where it pivots now; the route's corners (2 to
  5 ticks, some 2 ticks apart) must be followed by an animal that turns slower, and a slow turner can miss the route's
  next point and circle it (Minecraft's own trouble with slow turners). Step 5 builds it on the lioness and films the
  corner walk again before anything else.
- **Starts and stops: A, clips that carry their own travel.** The walk and stalk starts reach speed in under half a
  stride (0.11 to 0.23), and the gallop and charge starts and stops, 0.3 to 2.1 strides long, slide their planted feet
  visibly (1.45 to 2.44 px a tick); only the buffalo's walk and charge stops stay under the visible line. (Measured
  again after R12-81; the pick is the same.)
- **Neon's input (2026-11-28, `docs/HANDOFF.md`, "Ready for Claude"; merged from `neon/studio`):** starts and stops A, for the fast gaits only (`gallop_start`, `gallop_stop`, `charge_start`, `charge_stop`; its live `stop_pitch` and `accel_stride` dropped), walk and stalk ones skipped once BUGS 486 is fixed; turns a mix: A (turn moves) for sharp turns and wheels (about 60 to 75 degrees or more), and a small live curve with an inward lean (its `turn_curve`, `turn_lean`, one cap a plan) for gentler turns and the routes' zigzags, because a turn move on a 20 to 45 degree corner would circle the route's points; and what A needs in the makers: `on_path_stride` (each foot held at its touchdown through its stance), a yaw column in the path note, `turn_path`, `plant_world`, the checker and the video maker applying the yaw, one side authored and mirrored. It also saw BUGS 493 (`jump_smack` three times in a row). **My reading:** agreed on all of A and on the makers list (it is what A needs). Two corrections to the gentle-turn curve: it is foot-safe only on the neck, head and tail, because the legs hang from the spine (the lioness's front legs from `chest`, her hind legs from `hips` under `waist`), so a yaw bend along them swings the planted feet (M1 again); and it hides the stiff look but not the skid, while the bench's everyday 20 to 50 degree turns slide the feet 1.5 to 2.5 px a tick, as visibly as the wheels. So: (1) BUGS 486 fixed first; (2) step 5 builds the makers list and the lioness's turn moves for sharp turns, the game picking one by the route's angle (Neon's 60 to 75 degrees, one number in the plan, set by the bench); the bench re-filmed (wheel and corner walk: no circling); (3) gentle turns decided again with those numbers: the neck-and-tail curve alone, or turn moves for them too; (4) step 6 the gallop and charge starts and stops, the walk and stalk ones only if their feet still slide after 486. **Waiting for the user's yes.**
- **BUGS 486 fixed, the starts re-filmed (2026-11-28, branch `claude/lion-bugs-486-493-579055`; for step 6):** a start
  from standing now takes its real first move as its stride, and the bench's air fill (over Minecraft's block limit, so
  the walkers stood in the grass) is split in two. New numbers (`turn_report.py`, the re-filmed bench; **both columns
  measured again 2026-11-28 with R12-81 and R12-82 fixed**, the re-filmed recordings in the 486 session's worktree):
  | start | before (the stale stride) | after |
  |---|---|---|
  | lioness, walk | 4 ticks, 0.17 strides; clips gallop > trot > walk; feet 2.17 px a tick (top 4.51), 16 of 16 planted foot-ticks sliding | 4 ticks, 0.14 strides; clips walk; feet 2.77 (top 4.76), 16 of 17 sliding |
  | buffalo cow, walk (corner walk) | 4 ticks, 0.22 strides of trot; clips charge > trot; feet 2.69 (top 4.71), 17 of 17 | 4 ticks, 0.24 strides; clips walk; feet 3.80 (top 4.44), 14 of 18 sliding |
  | buffalo cow, walk (the other) | 4 ticks, 0.23; feet 0.14 | 6 ticks, 0.37; feet 0.10 (top 0.21), 4 of 18 |
  | lioness, gallop | 6 ticks, 0.57 strides; clips gallop; feet 1.94 (top 7.75) | 7 ticks, 0.67 strides of gallop; clips idle > trot > gallop; feet 1.29 (top 7.05) |
  | buffalo cow, charge | 7 ticks, 1.26 strides; clips charge; feet 1.45 (top 4.38) | 7 ticks, 1.16 strides; clips walk > trot > charge; feet 2.17 (top 4.85) |
  Stops: the lioness's gallop stop 7 ticks, 0.59 strides, feet 1.16 (top 4.89); the cow's charge stop 7 ticks, 1.18,
  feet 0.55; her walk stop 25 ticks (1.69, feet 0.27; the first run's second walk stop, 1 tick, was R12-81's). **What it
  says for step 6:** the walk starts now show walk legs from their first tick but still slide their planted feet
  visibly in two of three (2.8 and 3.8 px a tick over 4 ticks: the body speeds up faster than the legs' first steps), so
  walk starts are not settled by 486 alone; the gallop and charge starts now pass through the slower gaits as a real
  start does, still sliding (1.3 and 2.2). The re-filmed bench's turns tell the same as the first (3 to 10 ticks, 0.2 to
  0.5 strides, feet 1.2 to 3.5 px a tick against 0.02 to 0.1 straight). The stalk starts were not re-filmed (the
  hunt's are 4 to 6 ticks, judged in step 6). Also from the hunt (BUGS 493's fix):
  a lioness running in to grip a downed calf slides her feet up to 7.4 px a tick as she settles onto her spot.
- **Videos for the user's eye** (`references/replay/video/`, part B's `replay_video.py`, above and side, real speed
  then a quarter): `turn_lioness_corner_walk.mp4`, `turn_lioness_trot_wheel.mp4`, `turn_lioness_gallop_start_stop.mp4`,
  `turn_buffalo_corner_walk.mp4`, `turn_buffalo_trot_wheel.mp4`, `turn_buffalo_charge_start_stop.mp4`,
  `lion_hunt_rush_and_hold.mp4` (lioness 3, ticks 2920 to 3065), `feast_bench_lioness.mp4`. Claude judged the same
  moments as picture strips (`replay_strips.py`).

#### Step 5: turns as moves (2026-11-28, branch `claude/motion-c5`; the user: "Start the next upgrade of the animal maker engine", taken as the yes to step 4's pick; sharp walking turns built; gentle turns built as part 3, branch `claude/motion-gentle-turns`, waiting for the film)
The pick as read above: turn moves for sharp turns (A), the game picking one by the way it wants to go; gentle turns
decided again with the numbers once these are in. Built in two halves.
**Part 1, the clips and the checks (built):**
- **One way of making a turn: the gait walked round a curve** (`motion_kit.TurnPath`, `TurnSteps`, `arc_note`): the
  gait's own timing and feet; each foot that touches down is set where its place under the body will be at the middle of
  its stance on the curve (under its own shoulder or hip, the trunk bowed as it then is) and held there in the world till
  it lifts, a planted paw keeping its heading in the world while the body turns over it; a swing begun before the turn
  is turned toward its new place over what is left of it, and a foot already coming down (in the last half of its swing)
  lands where the straight gait put it. The head looks into the turn, the forequarters lead, the hips trail, so the trunk
  bows into the curve (my picks: the head 6 px of the way ahead, the neck 4, the chest 2.5, the hips 4 behind, the
  tail's pull 12), and each leg's elbow or knee is aimed in its own chest's or hips' frame. With no turn it gives the
  gait exactly (tested: every foot to 0.000 px); planted feet hold to 0.000 px in the world. **This is Neon's makers
  list in one helper** (`on_path_stride`, `turn_path`, `plant_world`, my pick: one rule instead of three), and **no
  mirroring**: a right turn is the same walk bent the other way, which keeps the walk's own foot order.
- **The note:** `arc root t dx dz yaw ...`, a row a game tick: the root's place from where the turn started (model px,
  forward -z) and its heading (degrees, + to the left). `anim_lab.Clip` adds it to the root, so `clip_check.py` and
  `clip_video.py` place a turn as the game will turn the animal; the game reads the heading's share.
- **The lioness's turns** (`tools/lion_anims.py`, the walk with `turn`): 90 degrees, the heading eased over **2 of her
  strides**, begun a quarter stride in (once her head has looked); about 1.9 blocks' radius at the middle. **Measured
  before picking 2:** over 1.1 and 1.5 strides her body swung up to 70 degrees round a paw within one stance and the
  inside elbow went 0.7 to 0.8 px into its own chest (flagged; neither aiming the elbow in the chest's frame nor setting
  the feet under the bowed shoulders moved it, so the turn's tightness was the cause); over 2 strides the worst is 0.3.
  A walking big cat turns this gradually; a tight turn is a trot's or a pivot on the spot (not built). **Eight clips**,
  `walk_turn_left_0`, `_25`, `_50`, `_75` and the same right: each made to be entered at its share of the walk's stride
  (0 the walk's start, the left hind's footfall), so each screen enters the one nearest where its own walk is (the legs
  jump an eighth of a stride at most, in the blend), each played on till the walk's start comes round with every foot
  set down after the turn (3 to 3.75 strides, 3.7 to 4.6 s at her walk), so the walk goes on from its start. The
  lioness's clip file grows from 11.2 to 13.6 MB.
- **The checks:** `clip_check.py` judges a turn's planted feet in the world (its arc added: each foot's slide while down,
  px a tick, the middle flagged over the feet rule's 0.15), with its self-test (`engine_selftest.py`: the real turn passes,
  the same clip with its arc taken away is flagged). **All eight pass:** nothing in the ground, no foot hanging, elbows and
  knees at most 0.3 px into the body, no pop or joint snap (the fastest 37 degrees in 0.05 s, the walk's own 27); planted
  feet in the world a middle of 0.008 to 0.013 px a tick. By the one feet rule on the offline video's recording
  (`clip_check.py --video`): the turn's planted feet a middle of 0.007 to 0.016 px a tick, the plain walk's 0.004 to 0.009
  measured the same way (the game's pivoting turns today: 1.5 to 2.5).
**Part 2, the game (built 2026-11-28; my picks, species-neutral in the framework):**
- **The plan names its turns** (`turns`: `from`, the one number, a turn this sharp or sharper is a move, Neon's 60 to
  75, my pick 60; per gait the angle its clips are made for and its clips each way with the share of the stride each
  starts at). `Clips` reads each turn clip's heading a tick from its arc note; `BodyPlans.turnsOf`, the framework's
  `Turns` (read, the way ahead, the server's `Move`, the screen's `Shown`), `TurnsTest`.
- **The server** (`LionEntity.handedHeading`, through `HeavyTurn.Handed`): walking on its route (its walk gait, no
  doing, on the ground), when the way ahead, judged as far on as the clip takes to turn (`Turns.turnsOver`, read from
  the clip), lies `from` or more off the heading it had before this tick's steering, with room on the route for the
  whole clip, it starts a turn: the heading handed tick by tick at the walk's play rate, the clip's share of its turn
  scaled to the turn wanted (at most `TURN_MOST` 135), after the screens' 2 tick blend (`TURN_IN`); its move control
  pushes the box on along it, so the box goes round the clip's curve. Once the turn is handed its route is planned again
  from where the curve took it; no new turn till the clip has played out; a turn is left when it trots, stops or does
  anything else (`DATA_TURN` tells the screens).
- **Each screen** enters the turn clip made to start nearest where its own walk will be once the 2 tick blend is over;
  out of a played-out turn in 1 tick (`TURN_OUT`; the clip ends on the walk's first frame).
- **The checks:** `clip_check.py --switches` checks each turn's way in (left at the game's moment: the entry's start
  less the blend) and out, the blends read from the Java (`checks.blends`: `"clips": "turns"`, `"out"`), a turn's arc
  left out of a blend (the game turns the animal, not a bone): all 16 pass (blend jumps 2.7 to 2.9 px against the
  clips' own 3.2 to 3.4). `body_plan.py check` checks the turns section; `turn_report.py` counts turn clips as their
  gait and says how many ticks of each turn were in them.
- **Measured offline before the game** (each foot's middle slide while down, px a tick; the feet rule's line 0.15): one
  90 degree clip scaled by the game to 22.5 degrees 0.08 to 0.27, 45: 0.07 to 0.18, 60: 0.06 to 0.13, 90: 0.01, 112.5:
  0.05 to 0.10, 135: 0.07 to 0.18. **The plain walk with its heading only eased the same way** (no turn clip): 22.5
  degrees 0.05 to 0.10, 45: 0.07 to 0.20, 60: 0.07 to 0.27, 90: 0.10 to 0.40, 135: 0.14 to 0.61.
- **In the game** (the turning bench filmed again, the lioness only, with two sharp walking turns in the open:
  `walk_open`, `walk_turn_right`, `walk_turn_left`). The film found two faults, fixed: the hook measured the way ahead
  after Minecraft's move control had already turned the body, so no turn ever started; then the first working turn
  turned 67 of the corner's 90 (judged only a stride on) and its curve left the route's first points behind, so the move
  control swung her 146 degrees back for one (the circling the plan feared). Now: **79 degrees right and 81 left as
  smooth curves over about two strides, the planted feet 0.12 and 0.16 px a tick (top 0.29, 0.30) while turning,
  against 0.85 to 4.3 for the move control's pivots**; no turn back. The corner walk: one turn clip (61 degrees) at the
  wall's end, the rest still pivots. The trot wheel and the turns that start as she speeds into a trot are left to the
  move control (the turn is left at once).
- **Left, and the next call (gentle turns):** after each turn clip the move control still corrects by 20 to 50 degrees
  in 3 to 7 ticks (feet 0.85 to 1.8 px a tick), and every gentle turn (the corner walk's 25 to 50 degree bends) pivots.
  The numbers put the cause in the move control's pivoting (up to 20 degrees a tick), not in a missing clip: the plain
  walk with its heading eased holds its feet near the line for bends under about 45 degrees. **My recommendation:** the
  walk steers smoothly, toward its route a turn's distance ahead, its heading never turning faster for the ground walked
  than its own turn clip does (one rule, its number read from the clip; it also takes the corrections after a clip),
  with Neon's small neck-and-tail curve for the look; the turn clips stay for the sharp turns. Then the trot's turns.

**Part 3, gentle turns (built 2026-11-28, branch `claude/motion-gentle-turns`; the user: "start the next upgrade of
the animal maker engine", taken as the yes to part 2's recommendation, then "dont run in game tests just yet wait for my
confimation but still complete the upgrade": built and checked offline, the game's films and tests not run).**
- **The starting idea, said in one sentence:** a walking animal follows its route as a curve no tighter than its own
  turn clip turns, instead of being spun at the route's corners. Real walkers do: a walking cat steers its body round a
  bend step by step; it spins on the spot only when it stops. The step 5 film put the jank in the move control's pivots
  (up to 20 degrees a tick over feet the walk clip planted straight), not in a missing clip.
- **The rule (one number, read from the clip; framework `Turns.steer`, `steerReach`, `steerTurn`, `tightest`):** while it
  walks on its route (the same "walking on" as a turn clip: its walk gait, no doing, on the ground), the walker aims at
  the point of its route `reach` blocks on (`Turns.ahead`, the way the turn clips' trigger already judged) and turns
  along the curve that reaches it (pure pursuit: 2 sin(off) / distance radians a block walked). `reach` is 2 over the
  turn clip's tightest curve (its heading's top change a tick over the ground its walk goes a tick: the lioness 2.77
  degrees a tick, 2.88 a px, so 39.8 px, 2.49 blocks), so the curve at its tightest, the point straight to one side, is
  exactly as tight as the clip ever turns; a gentle bend is walked as a curve her own turn would walk. Where the route
  bends tighter than that mid-route it turns at the clip's tightest and swings a little wide (the point it aims at runs
  on along the route, so it catches up); at the route's end, where a swing wide would circle the last point, the move
  control turns it as before. The turn clips still take the sudden turns (the way ahead 60 degrees or more off, a goal
  moved, a new route); after a clip has turned, the way on is steered too (the 20 to 50 degree corrections of part 2).
  A route's corner of about 105 degrees or less no longer starts a turn clip: steered from 2.49 blocks out, the way ahead
  at the clips' own reach (3 blocks) gets at most 18 degrees off on a 45 degree corner, 45 on a 90, 59 on a 105 (measured
  offline with the tool's twin); a sharper corner (120: 79 off) still starts one, as part 2 meant.
- **The look (Neon's neck-and-tail curve, kept to the pieces no leg hangs from; framework `Turns.Bow`, `Turns.Bowed`,
  `LionModel`):** the turn clips' own bow, moved from `tools/lion_anims.py` into the plan (`turns.bow`: how far along the
  curve each piece looks, px of the way: the head 6 ahead, the neck 4, the chest 2.5, the hips 4 behind, the tail's
  pieces 12, 20, 28, 36, 44 behind; the maker now reads it from there, the same numbers), drawn on a steered walk at the
  curve it walks (its drawn turn a tick over the ground it went, eased over 0.25 s, at most the clip's tightest). Only
  on the neck, head and tail: the chest, waist and hips carry the legs, and a leg hung from a bowed piece swings its
  planted foot (the monitor's live bend, M1, failed twice on that); which pieces carry legs is read from the model's own
  bones on the screen, so a wrong plan cannot bow a leg's piece. On the plain walk loop only: a turn clip bows itself.
  Lean: none (a walk turns too slowly to lean; the trot's turns, later, may).
- **Checked offline** (the hard rule's first half; `python tools/steer_check.py lioness`, the new tool: the walk clip
  walked round a route's corner a game tick at a time by the Java's rule's twin, its root moved and turned as the game
  moves the box, the model drawn 2.85 px behind the box as the game draws it, the bow on; planted feet in the world as
  `clip_check.py` judges a turn's): planted feet's middle slide over each bend, px a tick, against the move control's
  pivots before (tops, their middles diluted by long straight stretches):
  | corner | steered: middle (top) | strays from the route | pivoted before: top |
  |---|---|---|---|
  | 22.5 degrees | 0.05 to 0.07 (0.29) | 0.20 blocks | 0.9 to 1.6 |
  | 45 | 0.08 to 0.13 (0.33) | 0.38 | 2.1 to 3.6 |
  | 60 | 0.11 to 0.18 (0.39) | 0.49 | 2.3 to 3.7 |
  | 90 | 0.15 to 0.27 (0.60) | 0.61 | 3.0 to 6.5 |
  | 120 (steered only: in the game a corner this sharp starts a turn clip) | 0.05 to 0.07 (0.92; turned at the clip's tightest for a stretch) | 0.59 | 2.3 to 7.1 |
  Every corner under the step 4 rule's visible line (a middle of 0.5); the 60 and 90 degree corners' feet are over the
  feet rule's line for a sliding foot (0.15), so they creep a little, where the turn clips' feet would hold better
  (0.05 to 0.09 offline as the game draws them, BUGS 500). The bowed tail goes 0.69 to 0.90 px into the trunk against
  the straight walk's 0.61 (under the 1 px line). The route the tool walks is the exact polyline with the game's node
  taking (a point taken once within 2 blocks, once a tick), not the block grid; the corner cut (0.2 to 0.6 blocks
  inside) is about what Minecraft's own path following cuts (its 2-block rule aims across a corner too), so a walker
  rounding the end of a wall may rub it, as before.
- **Found on the way: BUGS 500.** The turn clips were walked round the model's origin, but the game turns the lioness
  about her box's middle, 2.85 px ahead of it (`drawAheadPx`): `steer_check.py lioness --clips` replays each turn clip
  three ways: on its own arc note 0.01 to 0.02 px a tick, handed to the box with no draw-ahead 0.02 to 0.03, drawn as
  the game draws it 0.05 to 0.09: most of the 0.12 to 0.16 part 2's film measured. The fix is the makers' (walk the curve
  with the box's middle), a session of its own.
- **BUGS 500 fixed offline (2026-11-28, branch `claude/bugs-500-turn-pivot-2f4a9b`; the film waits for the user's go).**
  `motion_kit.TurnPath` takes a `pivot`, the point along the body the game turns the animal about (the lioness's
  -2.85 px, her box's middle between her paws, read from `LionEntity.Measures` by `body_plan.drawn_ahead`): its curve is
  that point's path, the root's place (the arc note's) rigidly behind it. The eight clips made again: only their leg
  bones and the arc note's root place changed (up to 4.03 px), the heading column the same, so the Java is untouched.
  As the game draws her (`steer_check.py lioness --clips`) her planted feet slide 0.015 to 0.026 px a tick, were 0.049
  to 0.087; `clip_check.py --switches` passes all eight and the 16 ways in and out.
- **Tools:** `tools/steer_check.py` (and `--clips`), its self-tests (`engine_selftest.py`: the twin held to the Java's
  numbers, never turning tighter than the clip on corners of 22.5 to 120 degrees, the old pivot turning faster; a walk
  turned about the box slides its feet, a ten times gentler one far less); `turn_report.py` reports a "curving" line
  (each clip's planted feet while the heading turns 0.5 to 2 degrees a tick: a steered curve is neither a turn by step
  4's rule nor straight going; on part 2's film the walk's curving ticks, mostly in turn clips, 0.14 px a tick);
  `body_plan.py check` checks `turns.bow`. Java: `TurnsTest` (the reach, the curve, the tightest, the bow's gains).
- **Not done (waiting for the user's go to run the game):** the turning bench filmed again (`./gradlew runFilm
  -PfilmScene=tools/film/turning_bench.film`, then `python tools/turn_report.py run-film/screenshots/turn_lioness`:
  the corner walk's bends and the corrections after each turn clip should read as "curving" with feet near the offline
  numbers, no pivots of 20 degrees a tick in the walk, no circling), frame by frame from three sides for the bow's look
  (its left and right are reasoned from the head aim's sign in `LionModel`, not seen yet), the `land` tests the lion
  touches. Then the trot's turns.
- **The review's fixes, R12-89 to R12-93 (2026-11-28, branch `claude/turns-fix`; the user: "Yes, fix them here";
  `docs/reviews/full/round-12-animation-engine.md`, "Third look"):** part 2's start had a flaw in its starting idea: a
  turn clip started the first tick the way to one point 3.18 blocks on lay `from` degrees off and turned that much, but
  on a smooth approach that reading rises through 60, so every corner got about 60, stretched 1.5 times wider than made
  (R12-90). **The new start, said in one sentence:** the turn is the route's own way where a turn clip started now would
  come out, and the clip starts the tick its curve comes out on that way's line (framework `Turns.bendOf`, `curveEnd`,
  the way read over `Turns.LEG`, 2 blocks, my pick: it smooths the grid's one-block zigzags). Offline
  (`steer_check.py lioness`, its walk now the game's own): a 90 degree corner turned 89.2 degrees, started 2.18 blocks
  before it, 0.39 blocks off the route at most; 120 degrees: 120.0, 2.66 blocks, 0.52. Also: the route kept up with
  where she is (`Turns.keepUp`, R12-91: a passed point dropped once a later stretch is nearer; the turn's route re-plan
  gone); a turn and the steering held up to 6 ticks off the ground (`LionEntity.AIR_HOLD`, R12-92, my pick); a turn
  done the tick its heading is whole, row 55 not 73, then steered (R12-93); `steer_check.py`'s verdict each foot's worst
  tick at most 0.5 px (R12-89: the old pivot's 0.85 to 6.8, the steered bends' 0.12 to 0.37; at 90 degrees steering
  alone would be 0.60, but the game turns a clip there). Routes the reader found looping: one starting a block to her
  right 0.95 times its length, a 2-block U-turn 0.93. Not walked offline: a step down (flat ground only). The turning
  bench film still waits for the user's go.

### Not in phase 3
- **Part A's leftovers, new clips (for the animation rework):** the `cling` (a lioness on a walking cow's haunch), the
  drag (idea 42), forepaws holding the carcass; the looks bugs 466 (a let-go buffalo's tail flick), 467 (lions in each
  other at a carcass), the lioness's `hold_sink` and `hold_down` jaw 5.5 to 5.9 px over its spot on a lying cow (R12-7's
  flag), the cow's cheek in a throat holder's neck.
- **Part A's leftovers, small game fixes (for `docs/plans/lion.md`):** the carcass tilted to a slope, holders stepping
  clear as a dying cow rolls, a third lioness gripping mid-sink behind the cow's clock, a feeding spot kept through a
  save, the dead buffalo's head 4.5 px over the ground, the calf's mother standing over the carcass through the feast.
- **BUGS 378** (a calf's feet slide when it runs): the young clips, for the animation rework (phase 2 step 6 made
  their slots).
- **Phase 4** (the replay key 9, a recording turned into a test 10, the server's ghost 18, the tests 45 and 46; 43 and
  44 were built in part A): still on hold.
- **Phase 5, the studio and the user's eye** (new 2026-11-27, Neon's lane): 4, 48, 49, 50, and the overlays 17 and 19
  on the replay page.
- **At the end:** reviewers read the phase's code as in phase 2 (at most four, the agent budget), findings checked
  and fixed.

**Everything below is part A's record (steps 1 to 5, built 2026-11-26).**

## What the phase 0 films showed (the evidence, BUGS 373 to 377)
373 the holding lioness's jaws 0.4 to 1.0 blocks off the calf; 374 her planted feet skate while the calf lies still (her
box pushed toward a place each tick); 375 the strike carries her box 4 to 5 blocks while the leap clip stays in place;
376 a one-tick calm between one-shots (the grip, each feeding turn); 377 three lionesses standing through each other
round one calf. All five come from the hold being placed by hand round the prey's box, not on its drawn body.

## The picks (before building)
- **Riding, not a drawing shift (idea 34 over 35):** a holder rides its prey, as the crocodile carries its catch, and
  the prey places it each tick (`positionRider`). The server and every screen place it the same way from the same
  numbers, so the gap between jaws and hide cannot jitter with lag (each animal's position otherwise reaches a screen on
  its own schedule), and its box is never pushed, so its feet cannot skate while the prey stands still. A drawing shift
  would leave the server's box elsewhere (hits, the films' checks) and slide when large.
- **Spots in the body plan, found on the skin (idea 31, my change):** not empty marker bones in the model. A spot is a
  bone, a point inside the body and a direction out; `tools/spots.py` finds where a ray that way leaves the body's
  boxes, so a re-exported or reshaped model moves its spots with it, and nothing in the geo file has to be kept by hand.
- **Made once offline, played by the game (method M1):** `tools/spots.py` poses the prey's clips and writes where each
  spot is at every tick, and the holders' jaws at their bite, into `assets/<mod>/spots/<animal>.json` (never by hand;
  the build fails when a table is behind its clips). The game reads the table; it never poses a model itself.
- **Fewer rules:** the oval (1.9 by 0.6, the head 0.4 in), the five hold angles, "shaken off at 4 blocks" and the
  hit ticks in Java go; one table and one rule each for where a holder stands, whether a spot is free and when it lets go.

## The steps
1. **The hold on the prey's body (ideas 31, 32, 34, 43; BUGS 373, 374, 377, and 376 in the hold).** Built 2026-11-26,
   below.
2. **The pair seen offline (ideas 36, 39). Built 2026-11-26, below.** `clip_check.py <holder> --pair <prey>`: both posed
   together from the table: parts of one inside the other, the jaw against the skin at the bite (in the air or buried),
   several holders against each other; strips from three sides. Then the hunt film again with `pair_report.py`.
3. **Clips made against the partner (ideas 33, 37, 38). Built 2026-11-26 (the user: "Go to step 3"), below.** what step 1's numbers show is missing (below): a `cling`
   (forepaws on a standing buffalo's haunch, jaws on), the pin aimed at a lying calf's neck, the buffalo bucking under a
   holder and sinking to its knees; each made against the spot's place per size and checked with step 2. Here the pair
   file plays both clips on one clock.
4. **The strike carries itself (idea 41, BUGS 375). Built 2026-11-26 (the user: "Go to step 4"), below.** the leap's
   travel in its own clip (a path, as the block moves), aimed at the spot it will grip, so it lands there instead of
   gliding.
5. **Feeding on the carcass (idea 40, BUGS 376's other half). Built 2026-11-26 (the user: "start step 5"), below.**
   feeding spots on the carcass, the `feed` clips aimed at them, the feeding turns with no calm tick between.

## Step 1, built (2026-11-26)
- **Spots** (`buffalo.json`, section `spots`): `rump` (the haunch, from behind), `neck_left`, `neck_right` (the throat
  from the front sides), `flank_left`, `flank_right`; each found on the skin by its ray. The clips a held buffalo plays
  (`idle`, the lying down, the rest, the getting up, `death`) are posed tick by tick; a loop's spot is its middle place
  (the game cannot know a loop's phase at the speed it is drawn), a one-shot's the place at its tick.
- **Holds** (`lioness.json`, `lion.json`, `lion_cub.json`, section `holds`): the clips a holder grips with (`bite` on
  a standing buffalo, `takedown_pin` on a calf knocked down) and the tick each bites (moved here from `LionHunt`'s
  `BITE_HIT` and `PIN_HIT`: one place). The table keeps the jaw (the `carry` bone's point) at that tick.
- **`tools/spots.py`:** `write` (every plan with spots or holds, or the named), `--check` (the build's
  `checkSpotTables`: fails when a table is behind its plan, model or clips), `report <holder> <prey>` (where a holder
  stands for each spot at real sizes, how high its jaw is against the spot at the bite, which spots crowd each other).
- **The game** (`framework/.../entity/body/Spots`, shared and species-neutral; `BuffaloEntity.positionRider`,
  `LionHunt.hold`): the holder rides its prey from the strike's hit; each tick it stands where its jaw, at its bite's
  tick, meets its spot, facing in along the spot's direction, its feet on the ground there; it settles there over what
  is left of its strike clip (no new number: the clip's own length). Both sides work it out from the same table, the
  prey's clip tick (now tracked on the client too) and the spot the lion holds (synced). A spot is free while no other
  holder (of any pride) has it and there is room to stand there; it lets go when its place has no room (a tree, a
  drop): the old 4-block rule goes. Between two bites it starts the next at the last one's end, never a calm tick
  between (BUGS 376 in the hold).
- **Found on the way (the still test failed 3 of 3):** each pin knocked the lying calf 0.09 blocks away and 0.04 up
  (Minecraft's knockback on every hit), and its holder with it: part of what BUGS 374 measured. A holder's bite no
  longer shoves the prey it holds (it is held, not hit from afar).
- **Holders never stand in each other (BUGS 377) by where the spots lie, checked offline, not by a rule in the game:**
  I first built a game rule (a spot free only while a lion there keeps its trunk, shoulders to hips, a trunk's width
  clear of every other holder's); the report showed no two of the five spots ever crowd at real sizes (a lioness on a
  cow or on a calf), so the rule would never fire and was taken out (fewer rules). All holders ride the same prey, so
  their places against each other are exactly the table's: the offline report is exact. A new spot or a new pair is
  checked there (step 2 makes it part of `--pair`).
- **What the numbers say (`tools/spots.py report lioness buffalo`, a lioness 0.97 on a cow 0.9 and a calf 0.36):**
  - a standing cow bitten (`bite`, tick 7): her jaw 0.98 high, the spots 1.12: 0.13 under, near enough (all five).
  - a calf lying, pinned (`takedown_pin`, tick 4): her jaw 0.42 high, the spots 0.26: 0.16 over it. The pin's jaw goes
    lowest at ticks 5 and 6 (6 px), so it nearly touches a moment after the hit.
  - a calf standing bitten: 0.54 over it (she bites the air over its back); a cow lying bitten: 0.33 over. The game
    never does either today (a calf is knocked down at the strike; a cow is bitten standing), but a cow lying down
    while held would show it: for step 3.
  - where she stands: 2.85 behind a cow's middle at the rump, 2.3 out at a flank; round a calf 1.5 to 2.2 out.
- **Tests** (`land`, `LionHuntTests`): `aHolderRidesOnHerSpotHerJawOnItAndKeepsStill` (riding the calf as it goes down
  and lies: her jaw at the bite within 0.05 of its spot every tick, still within 0.01 a tick while it lies, her pins
  bite), `aSecondHolderTakesAFreeSpotClearOfTheFirst`, `aHolderWithNoRoomAtHerSpotLetsGo` (a wall at the rump: she lets
  go at once and stands on the ground, not on the cow's back); `aHeldCowPullsAwayNeverAtHerHolderAndHerBullComes` now
  rides.

## Step 2, built (2026-11-26, the user: "Go to step 2")
- **`python tools/clip_check.py <holder> --pair <prey> [hold clips] [--spots a,b] [--times s,...]`:** for every pair the
  prey's plan lists with the holder (`spots.pairs`: the hold clip, both sizes, the prey's clips then, each "once" or
  "loop"; the lioness's `bite` on a cow of 0.9 standing or dying, her `takedown_pin` on a calf of 0.36 going down,
  lying or dying), both animals posed together tick by tick exactly as the game places them: the prey's place from
  its spot table, the holder facing in, its jaw at its bite on the spot, its bites one after another with their blend.
  Each model is drawn where the game draws it, read from the Java (each plan's `checks.drawn_ahead`, a pattern read
  out of `BuffaloEntity` or `LionEntity`, as the blend is read from the controller); `tools/spots.py report` reads it
  the same way now (its own copy of the numbers is gone). Per prey clip and spot it prints, in sixteenths of a block:
  the jaw against the hide at each bite (true 3D distance to the prey's boxes; + in the air), its head and the prey in
  each other (the bite itself: reported), its body and the prey in each other (flagged over 1), and every holder
  against every other at a bite, heads and bodies apart (bodies flagged over 1). With `--times`, pictures from three
  sides (`pair_<holder>_<hold>_<prey>_<clip>_<spot>.png` and `..._all.png`, every holder at once): the spot a green
  dot, the jaw blue, a body part inside the other red. About a minute for the lioness's two pairs.
- **In the one command:** `tools/verify_animal.py` runs it as step "pairs" for an animal in any pair (holder or prey),
  after checking the spot tables are current.
- **What it found (the lioness on the buffalo; 10 flagged; all for step 3):**
  - **Rump and flanks: right.** The jaw meets the hide at every bite (within 0.1), on a standing cow and on a calf going
    down, lying and dying; only her muzzle sits in the hide (1.4 to 3.6, a bite). Step 1's report said her pin "hovers
    0.16 over" a lying calf's spot: that was height alone; the hide goes on up the neck's side, and her jaw is on it.
  - **A cow's throat (the neck spots): her jaw stops 1.5 short** (0.09 blocks): her muzzle meets the cow's own head
    and jaw first, the throat being under it. One try moving the spots back behind the head (75 degrees out, from 3 px
    farther back) brought her jaw to 0.7 but put her body 1.5 into the cow's, and on a calf the throat holder crowded
    the flank holder: taken back (the first try's numbers kept). A throat hold is a clip made against the spot (a head
    reaching up under the jaw), not a spot tuned by numbers: step 3.
  - **A dying cow falls into her holders** (their bodies 1.2 to 2.0 in hers): they keep their places as it goes down
    on its flank. The prey's own fall and the holders stepping off are step 3 (idea 38).
  - **A calf lying down: its neck holders' bodies 1.1 into it** for a moment of the lie-down (0.4 to 0.8 once it lies).
  - **Holders against each other:** bodies never meet; on a calf the two throat holders' heads meet (1.3) and the
    flank pair's (0.7), as several lionesses on one small calf would. Reported, not flagged.
- **Next:** the hunt film again (`tools/film/lion_hunt.film`, then `python tools/pair_report.py
  run-film/screenshots/lion_hunt`): the same numbers measured in the game, before step 3.

## Step 3 (started 2026-11-26, the user: "Go to step 3")
**What the numbers said first.** Before choosing clips I measured where a lioness stands for each spot on a standing cow
and on a cow lying down (`spots.py`'s placement, a lioness 0.97 on a cow 0.9): her place moves 0.00 to 0.03 blocks; only
the height of the spots changes (1.12 blocks standing, 0.65 lying). So a holder never needs to move while the cow goes
down: only her head and body go down with it. And `bite` on a cow lying puts her jaw on the hide but her body 1.1 to 2.5
px into the cow at the rump and the throat (the flanks are clear); the calf's pin is right already (step 2).

**The picks (mine; animals are fun first, inspired by real hunts: lionesses bring a buffalo down by their weight, one
clamps the throat):**
- **The cow brought down (idea 38):** held by two or more lionesses that have finished their strike, a grown buffalo
  goes down: `held_sink` (a struggle, the head tossed at them, then all four legs buckle together and it sinks onto its
  brisket; all its spots drop together, so one holder clip fits every spot), then `held_down` (on its brisket, heaving,
  tossing its horns, bellowing, a try to rise that fails). Fewer than two: it gets up (`rest_up`) and pulls away again
  (the bull driving one off frees it). The calf is knocked down at the strike, as now.
- **Dying lying down:** a buffalo that dies lying (held down, resting, a calf pinned) plays `death_down` (it rolls onto
  its flank from its brisket: the death's own fall, ending in the same last pose) instead of standing up first into
  `death`. Its holders let go as it dies (they are placed on its spots only while it lives).
- **Three new lioness clips, made against the buffalo's spots (idea 37):** `throat_hold` (a standing cow's throat: her
  jaw clamped at the spot's height, tugging), `hold_sink` (played with the cow's `held_sink` on one clock: her jaw goes
  down with the spots tick by tick, the blends' one-tick difference counted) and `hold_down` (a cow down: her jaw at the
  lying spots' height, body low and braced). The lion maker reads the buffalo's spot table and solves her body and
  neck so her jaw is at the spot's height, at the same reach ahead as her `bite`: so her place is the same for every
  hold clip, and she never slides while the cow goes down. The rump and flanks of a standing cow keep `bite`.
- **One table picks the hold clip:** the pairs in the buffalo's plan say which hold clip goes with which of its clips
  and spots, at which size; `spots.py` writes them into its table and the game reads them (the old rule "grown: bite,
  else pin" goes). A prey clip no pair names counts as its idle; of the pairs that fit, the one nearest the prey's size.
- **Not in this step:** the rearing `cling` on a standing cow's haunch (the cow now goes down as soon as a second lioness
  holds it, so a lone lioness on a walking cow is the only standing hold left); a third lioness gripping mid-sink plays
  `hold_sink` from its start, behind the cow's clock (a moment, said here, not patched).

### Step 3, built (2026-11-26)
- **The buffalo** (`tools/buffalo_anims.py`): `held_sink` (2.0 s: its head thrown back and hooking at the lions, a
  bellow, a stagger, then all four legs buckle together and it sinks onto its brisket), `held_down` (2.4 s loop: heaving,
  bellowing, a push up on its front knees that fails; its head held, a small swing only; its ears flat back; its tail
  clamped down over its right buttock) and `death_down` (the death's own fall from its brisket, the same last pose, so
  the carcass matches). Its rest pose maker takes a `trunk` hook so a trunk move comes before the legs are solved (the
  hooves stay put). The old clips are unchanged (checked: the same keyframes).
- **The lioness** (`tools/lion_anims.py` `make_holds`): `throat_hold` and `hold_down` (1.9 s loops) and `hold_sink`
  (41 ticks, one more than the cow's 40: the blends are 4 and 5 ticks, so both end on one tick). Each frame her neck's
  pitch and her body's shift ahead are solved (Newton, two unknowns) so her jaw is at the spots' height (the buffalo's
  spot table, at the pair's sizes) at her bite's reach; her paws stay put through every hold; her head tugs side to
  side under a pixel at her jaw, centred at each clip's bite tick. Her bite's tick and both blends are read where the
  game reads them (her plan's holds, the Java), not copied. Her jaw at each hold's bite: x 0, 32.65 px ahead in all
  four (bite, throat_hold, hold_sink, hold_down), so her place is the same whatever she plays.
- **The pairs drive the game** (`spots.pairs` in `buffalo.json`, written into its table by `tools/spots.py`, format 2;
  read by the framework's `Spots.holdClip`): a standing cow: `bite` at the haunch and flanks, `throat_hold` at the
  throat; going down: `hold_sink` ("together": both clips start on one tick); down or caught lying: `hold_down`; a
  calf: `takedown_pin`. The holds table now has each clip's length and whether it loops (a loop bites at its hit each
  time round). `LionHunt.holdClip` asks the table (the old "grown: bite, else pin" is gone); a lion with no pair there
  cannot hold.
- **The game** (`BuffaloEntity`, `LionEntity`, `LionHunt`, `BuffaloGoals`): a grown buffalo with two holders past
  their strike (`steadyHolders`, its passengers) plays `held_sink`, then `held_down`; fewer than two, `rest_up` (one
  rule in its own tick). While down, and getting up with a holder still on, it neither pulls nor turns (it would swing
  its holders round, or slide on its knees). It dies lying down
  with `death_down` (`clipName`: also a resting buffalo or a pinned calf). Its holders let go as it dies. A holder
  switches to the clip that goes with the prey's on the tick the prey's changes (riders tick after what they ride), so
  `hold_sink` plays on the cow's clock with nothing kept in step by hand.
- **The rump spot moved onto the left haunch** (`from` 5 px to its left): on the tail's root the cow's tail ran through
  the holder's head (2.0 to 2.5 px), as a real lioness bites the haunch beside the tail.
- **Measured (`clip_check.py lioness --pair buffalo`, 11 flagged, was 10):** every jaw on the hide at every bite (-0.4
  to +0.2 px), the throat too (step 2's 1.5 px short is gone); the haunch and the flanks clear of the cow standing, going
  down and down; no two holders touch. Left: at the throat the cow's cheek and ears press 1.2 to 1.8 px into the
  holder's neck and shoulders (standing, going down and down): real contact for a throat hold, and moving the throat
  spots already failed once (step 2), so it stays as it is until the film shows whether it looks wrong; a cow caught
  resting has its tail out behind (its rest clip) and 1.5 px in the haunch holder; the calf's throat holders 1.1 px (as
  in step 2). The new clips pass the clip checks (feet planted, nothing in the ground, every clip change smooth).
- **Not done here:** a third lioness gripping mid-sink plays `hold_sink` from its start, behind the cow's clock (said, not
  patched); the cling on a standing cow's haunch; holders stepping clear as the cow rolls over dying (they let go and
  stand; the one on its right side may have the cow's back over her paws for the last half second).
- **Tests** (`land`, `LionHuntTests`): `twoLionessesBringACowDownAndGoDownWithItOnItsClock` (it goes down under two;
  each tick both jaws on their spots within 0.05, both within 0.08 of their places, `hold_sink` exactly a tick ahead of
  `held_sink`, then `hold_down`; their clamps bite; one let go, the cow gets up) and
  `aBuffaloHeldDownDiesWhereItLiesAndItsHoldersLetGo` (a cow held down and a pinned calf die with `death_down`; all three
  holders off at once). Found on the way: her head's tug had her jaw 1 to 2 px to the side at the bite ticks, which
  moved her place 0.11 blocks when the cow went from sinking to lying (the test caught it): the tug is now centred there.
- **The full run** (6 servers, 36 minutes): 451 of 458 required passed; the 7 are termite, raid, crocodile and tilapia
  tests (BUGS 418: 5 passed alone 3 of 3, 2 failed alone 1 of 3); every `land` test passed, and again (42 of 42) after
  the last fix.
- **Next:** the hunt film (`tools/film/lion_hunt.film`), asked first; then step 4 (the strike carries itself).

## Step 4, built (2026-11-26, the user: "Go to step 4")
**The starting idea (one sentence):** a strike is a move made once offline with its clip (method M1): the clip holds its
own travel as a path, and the game places the lioness along that path from where she set off to her place on her
prey's spot, so the drawn leap and her box can never part (BUGS 375: the move control slid her box 4 to 5 blocks while
the clip leapt on the spot).
- **The clips** (`tools/lion_anims.py`, both lion forms): each strike has a `path root` note (one row a game tick, as the
  block moves), its speed the gallop clip's own (95 px a second at size 1), eased in and out (a smoothstep of the speed,
  so no jolt). Its feet are solved against the path: planted where they stand (a leg pushes back as the body goes), with
  the body in the air, planted where they land (a foreleg reaches forward for it). The joints in the air are the old
  clips' own.
  - `stalk_leap_bite`: still through its coil (from a creep), off at 0.26 s, a stop as it lands on its bite at 0.80 s:
    41.8 px (2.5 blocks for a lioness: the old `LEAP_FROM` by chance).
  - `jump_smack` is played out of a gallop, so its standing coil went (it stopped a running lioness dead): the clip now
    starts where the coil let go (0.20 s into the old 1.20 s, keys kept; 1.00 s, 20 ticks, its hit at tick 7, the apex
    swat), on the move from its first tick, landing at 0.58 s: 53.2 px, 72.2 with the blend (4.4 blocks).
  - Checked offline (`clip_check.py lioness|lion stalk_leap_bite jump_smack --switches`, and each paw's height and
    slide in the world tick by tick): nothing in the ground, no foot hanging, turns under 90, the 14 clip changes clean;
    a planted paw slides at most 1 to 2 px in a tick, as it lands (the old clips' own landing shuffle).
- **The table** (`tools/spots.py`, format 3): a holder's plan lists its strikes and the tick each hits (moved here from
  `LionHunt`'s `LEAP_HIT` and `SMACK_HIT`: one place); its spot table gets each strike's reach (px at size 1) and its
  share of it a tick from the strike's start, the blend included: through the blend it goes at its path's starting
  speed (the leap waits, the smack keeps running). So the game reads one row a tick with no blend rule of its own. The
  blend is read from the Java and is in the fingerprint.
- **The game** (`Spots.Strike`, `LionHunt.strikeSpot`, `setOff`, `ride`):
  - **One rule when to strike, for both:** the free spot nearest her, her place there, where that will be when she
    lands (the prey going on as it goes now), within the strike's reach at her size. `LEAP_FROM` (2.5 head gap) and
    `TOUCH` (the smack once touching) are gone.
  - **She rides from the strike's start:** placed each tick the strike's share of the way from where she set off to her
    place at the spot, her heading turning with it, on the server and on every screen alike (a screen that learns of the
    strike a tick late carries on from where it draws her). So she stands through the coil, flies, and lands on her
    place however the prey moved (it homes in: a strike always lands unless cut).
  - **From the hit she grips** (its first bite; a calf knocked down); before it she is on her way and does not slow the
    prey. The leap's hit is its landing; the smack's is its swat in the air, two thirds of the way.
  - **A block in her way:** her box placed into a block, she lets go (the same rule as no room at her spot), and the
    clip plays out where she is.
  - The leap from the stalk starts the fight at once (her mates rush in 0.8 s sooner than before).
- **Tests** (`land`): `aLeapCarriesItselfOntoItsSpotAndBites` (one out of reach does not set off; one in reach stands
  through the coil, never faster in a tick than the leap's fastest tick, lands with her jaw on the calf's spot within
  0.05 the tick the travel ends, having gone no farther than its reach; no grip before the hit; at the hit a bite, the
  calf down and held) and `aSmackOutOfAGallopLandsOnAWalkingCow` (on the move from its first tick, never back, her jaw on
  the walking cow's spot within 0.05 as she lands, grips from the hit). Measured: the smack 4.05 blocks in 16 ticks onto
  a cow that walked 1.29 meanwhile.
- **Not done here (said, not patched):** the 4-tick blend out of the gallop shows a still pose sliding at gallop speed
  for 0.2 s (every clip change while moving does); her paw at the smack's hit is not checked against the hide offline
  (`--pair` checks holds only); a strike's jaw at its hit is not in the table. The film (`tools/film/lion_hunt.film`,
  asked first) is the judge.
- **Shared for every animal (2026-11-26, the user: "Yes, share them"):** the ways of building a strike went into the
  engine's shared pieces, the lion keeping only its own numbers: the motion kit (`tools/motion_kit.py`) has `travel`
  (the speed eased in and out), `path_note` (the clip's note) and `on_path` (a foot target kept planted while the body
  goes), with how to make a strike in its comment; the framework has `entity/body/Strikes` (`inReach`, the one rule when
  to strike, and `Ride`, the striker placed along the strike's share from where it set off to its place, on every
  side alike); `tools/spots.py` and `Spots.Strike` already were. The lion's clips proved the same keyframes after the
  move; `land` 44 of 44. A new hunter needs: its strike clips made with the kit, `strikes` in its plan, and its own code
  choosing the strike and the spot.
- **The hunt film's causes (2026-11-26, `claude/motion-phase3-film`, BUGS 421, 422):** the jaw gap was the drawing, not the game: a rider is drawn turned to its mount's heading (GeckoLib), fixed in `LionRenderer`; the stretched leap was step 4's homing with no limit: a strike now aims at take-off and never steers in the air, gripping at its hit only within `Strikes.GRIP` (0.6 blocks at size 1) of its aim, else missing (`Strikes.Ride.target`, shared). Any future animal that holds by riding its prey needs the renderer's override too.
- **Next:** the hunt film, then step 5 (feeding on the carcass).
- **Next (then):** the hunt film, then step 5 (feeding on the carcass).

## Step 5, built (2026-11-26, branch `claude/motion-phase3-step5`)
- **What a player sees:** lions no longer stand round the kill dipping their heads by turns. Each walks to a feeding
  spot on the carcass (haunch first, then loin, ribs, shoulder: real lions open a carcass at the hindquarters and
  belly), lies down there, and feeds lying: jaws in the meat, tugging with the head tilted, a piece torn free, the head
  lifted to chew, back in. The male takes the best spot when he comes; a lioness lying there growls, gets up and takes
  the next free one. Full, it gets up and lies down a few blocks off as before.
- **The carcass's pose** is in the buffalo's spot table as a still pose, `carcass` (the death clip's last frame;
  `spots.poses` in `buffalo.json`, `tools/spots.py` format 4): a spot with `"pose": "carcass"` is found by a ray on the
  lying body. Four spots for a cow (`feed_haunch`, `feed_loin`, `feed_ribs`, `feed_shoulder`), four for a calf
  (`calf_haunch`, `calf_back`, `calf_shoulder`, `calf_belly`; set higher up its small body so they are as high in the
  world as a cow's: a lying lion cannot get its jaw down to a third of a calf's height, so one clip serves both). Six
  pairs (three lion forms times cow and calf) name the spots in order, the best first; the cub has no `calf_shoulder`
  (its body was 1.3 px inside the calf there).
- **The dead buffalo now lies on the ground** (`tools/buffalo_anims.py`, `make_death`): its last frame hovered 3.4 px
  over it; the fall now ends with its lowest part at 0. The lioness's `hold_sink` and `hold_down` follow the lower body
  (remade; her jaws on the hide within 0.2 px).
- **The clip** `feed` (3 s loop, bite tick 12, in each form's `holds.clips`; `tools/lion_anims.py`, `make_feeds`):
  lying exactly as `rest` (so `rest_down` goes into it and `rest_up` out of it), its neck's pitch solved once so its
  jaw at the bite is at the spot's height (male 7.20 px, lioness 7.42, cub 7.74; its body is not shifted: a first
  version shifted it and the male's hind legs jumped 99 degrees going into it). New commands
  `python tools/lion_models.py clips` and `python tools/buffalo_models.py clips` write the clip files only (`game`
  rewrites the body plan and loses its hand-added parts).
- **The game** (`LionHunt.feast`, `feedLying`; `RemainsEntity.spotAt`; `Spots.pairFor`; the lion's new doing `FEED`):
  a lion at the carcass (within `atCarcass`) takes the best spot of its pair that is free for it: no pride mate of
  its own kind or of a kind before it in the feast order (males, lionesses, cubs) has it, and its place there has room.
  It keeps it until one before it takes it (then: a growl, up, the next free spot; none free: it waits watching). It
  walks to its place, turns to face, and within `AT_PLACE` (0.25 block) lies down, eased the rest of the way over
  `rest_down` (`Strikes.Ride`); then `feed` with no calm tick (BUGS 376 fixed in full). A meat bite falls on the clip's
  bite tick once `BITE_EVERY` has passed. Lying at its spot nothing shoves it (`LionEntity.isPushable`, `doPush`). A clip in a spot
  table's holds plays at its own pace, not `loopRate()` (the server counts its bite in ticks). Gone: the oval of
  hand-set places, `placeIndex`, feeding with `drink` and `takedown_pin`.
- **Measured offline** (`clip_check.py <form> --pair buffalo feed`): every jaw on the hide at every bite (0.0 px) for
  all three forms on cow and calf. Flagged and left, said plainly: the male's body is 1.1 to 1.8 px in the carcass at
  every spot (the same at three different reaches, so it is his mane round his head, not his chest); neighbours lie
  pressed together (bodies 1 to 2 px in each other for lionesses, 2 to 3 for males: lions do feed flank to flank, but
  the film must judge it). The blends `rest_down`→`feed`, `rest`→`feed`, `feed`→`rest_up` are in the three plans'
  switches, none flagged.
- **Game test** (`atDuskAHungryPrideTakesACalfAndFeeds`, more checks in the same scene): every feeding lion that lay
  down onto its place is within 0.05 of it, no two feed at one spot, feeding only ever ends in getting up, and at
  least two fed lying on a place. `land` 45 of 45 (after the merge with `claude/review-round-12`).
- **A feeder shoved off its place (found by the test, measured):** a lioness lying at her spot was 0.05 blocks off it,
  moving at 0.027 a tick, the dead calf's mother standing 1.4 blocks away: a cow pushes a lion that is not holding, and
  a push moves both. A lying feeder is now out of pushing both ways (`LionEntity.isPushable` and `doPush`). My first
  guard (overriding `push`) covered only the cow's own push, not the lion's push back onto itself, and failed 3 of 3
  after the merge with the film session's fixes.
- **Not done:** the carcass tilted to a slope (idea 40's other part; it lies level as before); the dead buffalo's head
  hangs about 4.5 px over the ground; forepaws holding the carcass; a feeding spot through a save (a reloaded feeder
  gets up, picks a spot and lies down again); the film (another session was filming; films never run side by side).
- **Seen in the last hunt film and not looked into:** a cow standing at the carcass among the feeding lions. (The
  film's 1.4 to 1.8 block jaw gap was found and fixed meanwhile by the film's own session: riders drawn at the
  mount's heading.)
- **Next:** the hunt film (it now shows the feast too), then phase 1 (the replay page).
- **The hunt film with the feast (2026-11-26, the user: "Yes, film it"; two new takes in `tools/film/lion_hunt.film`,
  `feed` and `feed_late`):** the lions do lie down at the carcass and feed lying, and the full ones get up and lie
  down a few blocks off. Three things spoil it, none fixed yet: the dead calf's mother stands right over the carcass
  through the whole feast, hiding it, the lions lying round her feet (the scene keeps her grazing at her place 2 blocks
  from the kill; what a herd does in play after a kill is not checked); round a calf's small carcass three grown
  lions lie in a heap, their bodies well inside each other (the offline check's 2 to 3 px was for neighbours only, not
  for everyone at once round so small a body); the cameras stand too far and the new takes come too late (the
  lionesses were full and up again by `feed`). Lying down and the feed loop themselves could not be judged frame by
  frame for those reasons.
