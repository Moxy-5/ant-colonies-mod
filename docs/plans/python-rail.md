# The rock python's body: the rail (a rethink, tried offline 2026-12-02; built into the game the same day)

The user, 2026-12-02, a snake nerd: the python's body "breaks often in Minecraft": "clipping into blocks curving weirdly and
breaking its especially bad going over 1 block gaps that go up and down ... or just in general when going up and down in
quick succession"; asked for a rethink "to make the model smooth and as realistic as a large Minecraft snake can get".
Then: "an offline page sounds perfect but we gotta thoroughly stress test it ... as close as possible solving the
jankiness without messing up the model to where it looks to rigid ... all the ways a minecraft incline or cave could be
built and test it".

Animals are fun first: every number here is my pick, inspired by how a big python really moves, no source checking.

## Why a rethink and not another fix

Today's body (`TailDrag`'s track mode, `docs/plans/rock-python-game.md`) had five fixes in a day and still breaks (BUGS
551). What it assumes, in one sentence: **every joint finds its own height from the ground right under it, with the clip's
pose and wave added on top.** A real snake does not work that way: its body is one heavy, stiff rope lying on the ground.
It cannot follow a block's square edge, it bridges a small gap, it rounds over a corner, and each part of it goes where
the part ahead went. Reading the ground joint by joint gives a body that copies every block step (so it kinks, and jumps
when a joint crosses an edge), and adding the wave afterwards pushes parts sideways into blocks the heights never knew
about. So the failures come from the starting idea itself.

## The new starting idea: the body is one rail laid in the world

The head leads; behind it the game lays **one line through the world**, and every part of the body is simply put on that
line by how far back from the nose it is. The line is worked out as a whole, never joint by joint:

1. **The track:** the way the head's box went, a point every 1/16 block.
2. **Sideways:** the track smoothed like a stiff rope (the box's little jogs and wall slides ironed out, never further
   than the level room beside the track), and the slither's wave laid square to that line. The wave stays fixed in the
   world, so the body slides through its own curves as a real snake does. It is squeezed where there is no level room
   beside it (a 1-wide tunnel, a ledge, a block's edge) and where the line already turns hard.
3. **Height:** a heavy stiff rope lying between the floor and the roof, both with their block edges rounded (0.6 block).
   It sags into dips, bridges a 1-block gap, rounds over an edge, drapes down a drop, and presses itself flatter (to 0.6
   of its height) under a low roof. It is worked out afresh only near the head; 1.5 blocks behind the head the line is
   firm and the body just slides along it, so nothing behind can twitch.
4. **Placing the body:** the 29 body pieces are set along the line from the nose back, by length along the line itself
   (so the body never stretches going up or down).

Three more things the test found it needs:

- **The line moves at a walking pace** (at most 0.2 block a tick for a grown one): when the head box does something
  sudden (pops up a block, slides along a wall) the body eases there instead of jumping. This is BUGS 551's cure.
- **It looks ahead:** the line ahead of the head is laid along the route's own next points and heights, so the neck is
  already rising before the box steps up.
- **The head box's front is the tip of the snout** (4.8 model pixels ahead of the head's joint). Today the box sits on
  the head's middle, so the snout goes 0.2 to 0.3 block into any wall the box touches.

The clips still play on top where they own the body (the coils, the turret, the strike, death); the rail replaces the
body's place only where `TailDrag` has it today (idle, the slithers, swim, tongue flick, yawn, hiss).

## The offline tools (all in `tools/`; the rule is tried here first, then copied into the game)

- `snake_rail.js`: the rule itself, with a small stand-in Minecraft world (blocks, slabs, water), a stand-in head box that
  walks a route as the game's does (pure pursuit, slides along walls, steps up a block), and the measures.
- `snake_rail_scenes.js`: 96 named grounds and 6 kinds of random ground.
- `snake_rail_stress.js`: runs them all and prints the table.
  `node tools/snake_rail_stress.js --random 60 --stiff 0.4,0.7,1.0 --json references/python_rail_stress.json`
  (about 8 minutes; `--only <text>` for some grounds, `--set key=value` to try a setting).
- `snake_rail_page.py` builds **`references/python_rail_viewer.html`** (works with no internet): the game's own python
  model crossing any of the grounds, with play, slow motion, tick by tick, four views, sliders for stiffness, wave,
  rounding and sideways smoothing, a time line marking every bad moment, and the stress table with its worst cases to
  click. Check it with `python tools/viewer_shot.py references/python_rail_viewer.html --hash "scene=gap1:straight&t=90&cam=side"`.

## The stress test

**Grounds (96 named):** 26 inclines, each crossed straight on, at a slant and on the diagonal: one block up, one down,
stairs up and down, gentle stairs, uneven stairs, slab stairs, a half block up and down, gaps of 1, 2 and 3 blocks (and a
half-deep one), gaps in a row, a block in the way, a 2-block bump, bumps in a row, saw teeth, up and down with no rhythm,
a ridge, a valley, a step-gap-step, drops of 2 and 3, big steps down, a wide pit, and the whole course in one go. Seven
caves: tunnels 1 wide and 1 high (straight, stepped, winding, winding and climbing), a low cave with an uneven floor and
roof, a hole under a lip, an overhang. Nine inclines with turns: stairs with a turn, a spiral stair, a hillside U-turn,
along a hillside, slanting past block corners, a 1-wide ledge, a 1-wide bridge, a gap in a wall, between pillars. Two
river banks. **Random grounds (60 of each kind):** hills, rough ground (pits and bumps a block apart), terraces and
cliffs, caves (low roof, pillars), winding stepped tunnels, river banks.

**Every named ground at three sizes** (a young one 4 blocks, a grown one 8, an old giant 12), the random ones at one size
each by turns, the three gaits (slither, creep, flee) by turns. 647 runs.

**What is measured, every tick:** parts inside a block (from half a model pixel, 0.03 block, deep) and how deep; the
bend at every joint (the sharpest, and the share past 30 degrees); how much of the body lies on the ground and how high
it hangs (the "too rigid" side); jumps (a joint whose speed changes by more than the snake's own pace in one tick);
wobble behind the firm point; the head box jamming.

### The numbers (stiffness 0.7, my pick; the same in every later run)

| Ground | Runs | Frames with a part in a block | Deepest (blocks) | Sharpest body bend | Joints past 30° | Body on the ground | Biggest jump (× its pace) |
|---|---|---|---|---|---|---|---|
| Inclines, straight on | 78 | 0.0% | 0.02 | 35° | 0.016% | 65% | 1.6 |
| Inclines, at a slant | 156 | 0.0% | 0.01 | 45° | 0.3% | 68% | 2.2 |
| Caves | 21 | 0.9% | 0.09 | 66° | 1.2% | 69% | 4.6 |
| Inclines with turns | 27 | 0.2% | 0.09 | 61° | 0.3% | 69% | 4.3 |
| Water | 6 | 0.0% | 0.01 | 36° | 0.03% | 86% | 0.7 |
| Random hills | 60 | 0.0% | 0.01 | 52° | 0.05% | 73% | 3.0 |
| Random rough ground | 60 | 0.3% | 0.09 | 76° | 1.0% | 74% | 5.6 |
| Random terraces and cliffs | 60 | 0.04% | 0.07 | 68° | 0.3% | 75% | 5.6 |
| Random caves | 60 | 1.1% | 0.21 | 67° | 0.4% | 81% | 6.3 |
| Random winding tunnels | 59 | 4.0% | 0.14 | 72° | 3.1% | 51% | 4.9 |
| Random river banks | 60 | 0.0% | 0.02 | 60° | 0.09% | 88% | 3.6 |
| **Everything** | **647** | **0.7%** | **0.21** | **76°** | **0.7%** | **71%** | **6.3** |

(Run again 2026-12-03 with the wave's new ease and the spiral stair crawled to its top, both below: the same within a
few tenths; the "inclines with turns" row now holds the stair's second lap.)

No head box jammed, the rope's sums never failed, one random ground had no way across and was skipped. For scale: today's
body in the game's own moves film had 209 parts in blocks before the day's fixes, on flat ground with one step.

### Stiffness: jank against rigid

| Stiffness | Joints past 30° | Frames with a jump | Biggest jump on straight inclines | Body on the ground | In the winding tunnels |
|---|---|---|---|---|---|
| 0.4 (floppy) | 1.2% | 2.2% | 4.4 | 74% | 57% |
| **0.7 (my pick)** | 0.7% | 1.5% | 1.6 | 71% | 51% |
| 1.0 (stiff) | 0.7% | 1.4% | 2.6 | 67% | 45% |

Floppy drapes into every dip but kinks and jumps on plain steps; stiff gains nothing over 0.7 and floats more. The
clips inside blocks do not change with stiffness: they come from where the body has no room, not from how it bends.

### What fits and what does not

- **Fits:** every plain incline, at any angle: nothing in a block, no kinks, the jumps that are left are under 2 paces
  for a tick. The user's own case (1-block gaps and ups and downs in quick succession) is the cleanest group. Rivers and
  hills too.
- **Old giants in low caves (deepest 0.21 block):** a 12-block giant is 1.1 blocks thick where a cave is 1 high. It
  flattens to 0.6 of that, but at a low spot with a bump under it there is no room left. A giant in a 1-high cave does
  not happen with today's spawning (ground level in big savannas); it can if one is led or pushed in.
- **Winding 1-wide stepped tunnels (4% of frames, 0.14 deep, 3% of joints past 30°):** a square 1-wide corner forces a
  sharp bend on a body 0.5 to 1.1 wide, and its side just cuts the inner corner. Honest limit: a Minecraft 1-wide
  corner is tighter than a big snake can turn.
- **Rough random ground (jumps up to 5.6 paces, 3.8% of frames):** pits and bumps a block apart everywhere is harder
  than real land; the head box hops and slides, and the body's easing shows as a quick catch-up.
- **The neck's worst bends (70 to 85°)** are single frames where the head box is shoved sideways by a wall.
- **Not covered:** a block put down or dug out under a snake that is lying there (the firm part of the line never
  reads the world again); the coils and the strike handing over to the rail; the real game's head box (the stand-in is
  mine, built to move as Minecraft's does).

## Tried and dropped (so nobody tries them a third time)

- **Shoving the body sideways off blocks after the line is laid:** failed twice (at slanted edges it shoved the wrong
  way; with signed rooms the sideways rope swung 1.3 blocks and broke the sums). Replaced by knowing the room beforehand:
  the level room beside the track, taken in by half a body width, bounds the smoothing and the wave.
- **Sideways smoothing as one offset square to the track:** folded on itself at a right-angle corner (bends of 131°).
  Replaced by smoothing the track in X and in Z apart, pinned at the head.
- **A blind look-ahead straight on from the head:** jumps of 9 to 19 paces at every turn. Replaced by the route's own
  next points and heights.

## Into the game (built 2026-12-02 on `claude/python-rail`, the user: "Yes, build it in")

The four steps as built. The offline page stays the truth for the rule; the game's body is the same sums.

1. **The rail in Java, in the framework** (`entity/body/SnakeRail`, species-neutral, for any long animal): the offline
   rule copied line for line. `SnakeRailTest` replays six grounds written out by the offline rule itself
   (`node tools/snake_rail_golden.js` writes `framework/src/test/resources/snake_rail/cases.json`: up and down, a gap
   on the diagonal at half size in the flight's wave, the winding stepped tunnel and the low cave at one and a half
   size, the river bank, the spiral stair; 930 ticks) and every joint must lie within a hundred-thousandth of a block
   of the offline one. **Change the rule in `tools/snake_rail.js` first, look at it on the page, then copy the change
   into `SnakeRail` and write the cases again.**
2. **The python on the rail:**
   - `entity/body/BlockColumns` reads Minecraft's blocks for the rail: each column's solid spans from the blocks' own
     collision shapes (slabs, stairs, snow at their real heights), its water's surface; read once a tick.
   - `entity/body/RailedSnake`, one for each python on each screen: ticked by the python's own tick on the screen's
     side (`RockPythonEntity.tickRail`), it keeps the last two ticks' joints, and the model draws between them. It
     lays the line anew when the python is first seen (in its slither's wave, not as a stick), when it grows, when its
     head jumps (a teleport), and straight behind the head after a clip gathered the body (a coil, the turret, a strike).
   - `client/RailedBody` lays the model's 29 bones on the rail's 30 joints: the forebody bone is put on its joint, the
     neck and head are aimed forward from it and the body and tail back from it, each bone at its own joint in the
     world (no error adds up along the body), its back kept up. Under a low roof each bone is scaled flatter.
   - **The clips on the rail:** the rail has the body where `TailDrag` had it (calm and the gaits, swim, tongue, yawn,
     hiss, death), handed over in 6 ticks. A bone keeps its clip's nod and roll; its clip's side to side turn is left
     out (the rail lays the wave itself, fixed in the world, so the body slides through its own curves), but the neck
     and head keep theirs while the snake is not crawling (the hiss's S neck, the idle's looking about; eased over 8
     ticks). The clips' own speed no longer moves the body, so the body cannot skid.
   - The head box's front is the snout's tip: `RockPythonEntity.HEAD_PX` 56 to 59.2; the hit boxes 0.2 farther back.
   - The hit boxes stay on the server's own track of the head (`placeBeads`), as before.
3. **The head box's moves** (`RockPythonEntity`):
   - It steps up a whole block only where its route itself climbs within 1.5 blocks (`maxUpStep`, `CLIMBS_WITHIN`);
     anywhere else 0.6 (slabs, snow). Minecraft still plans routes up whole blocks.
   - Held up by a block it steers for a nearer point (`PythonMoveControl.near`: times 0.7 at each bump, never under
     0.2, back by 0.02 a tick); at the least it goes straight for its route's next point.
   - The route's next 8 points are sent to every screen (`DATA_WAY`), and `entity/body/SnakeWay` steers along them
     with the move control's own sums for the rail's look ahead.
4. **Proof in the game:** `node tools/snake_rail_film.js` writes the obstacle course's film scenes from the offline
   test's own grounds (`tools/film/python_course/`, eleven grounds: the user's cases first); `python
   tools/snake_rail_game.py run-film/screenshots/python_course_<ground>` measures the filmed body in the world (the
   film's own "jump" notes are measured against the head's box, which hops a block at a step, so they do not fit a
   body laid in the world). Numbers below.

Left in place on purpose: `TailDrag`'s track mode and its tests (nothing uses it now; taken out once the user has
seen the rail in play).

### What the game shows: the whole course filmed (2026-12-03, the user: "Yes, run the film")

All eleven grounds in the real game, a grown python, three cameras, a picture every 5 ticks, its body recorded
(`./gradlew runFilm -PfilmScene=tools/film/python_course`, about 9 minutes; `python tools/snake_rail_game.py
run-film/screenshots/python_course_*`). **Nothing drawn inside a block on any ground** (the film's own check: every
box of the model against the blocks, every picture).

| Ground | Parts in blocks | Sharpest body bend | Neck | Joints past 30° | Biggest jump (× its pace) |
|---|---|---|---|---|---|
| A 1-block gap | 0 | 24° | 19° | 0% | 0.6 |
| A row of gaps, at a slant | 0 | 37° | 27° | 0.5% | 0.8 |
| Ups and downs, straight | 0 | 31° | 34° | 0.05% | 1.1 |
| Ups and downs, on the diagonal, fleeing | 0 | 33° | 27° | 0.2% | 1.2 |
| Saw teeth | 0 | 27° | 31° | 0% | 1.6 |
| The long course | 0 | 30° | 30° | 0% | 1.5 |
| Slab stairs, at a slant | 0 | 35° | 23° | 0.25% | 0.9 |
| The spiral stair, both laps | 0 | 46° | 40° | 0.9% | 2.0 |
| The low cave | 0 | 29° | 35° | 0% | 1.0 |
| The winding stepped tunnel | 0 | 47° | 46° | 1.0% | 2.7 |
| The river bank | 0 | 36° | 31° | 0.3% | 1.0 |

- **The rail's cost:** about 0.26 to 0.38 of a thousandth of a second a tick for one python (one tick of 13.5 at the
  very first use, Java warming up). A tick is 50, and a savanna holds two pythons at most: nothing.
- **What the first whole-course film showed, and what was done (all the same day):**
  - **A kink in the tail at every change of gait** (35 to 47 degrees in the film, 32 offline from the slither to the
    flight): the wave's width was eased evenly along the track, so a change that began at a crest left a corner there.
    **The wave now grows or shrinks only as it crosses its middle line, not at all at a crest** (`waveEase` times
    1 less the wave's own height squared; offline first, then `SnakeRail.next`, the cases written again). Offline the
    same change bends 20 degrees; the film's body bends fell from 30 to 47 degrees to 24 to 37 on the plain grounds.
  - **The spiral stair (6 parts in blocks, a 144 degree bend) was the film scene's own fault, not the rail's:** the
    scene took each point's height from the offline box nearest on the map, which on a stair is one lap under, and
    sent the python off the top. The cause under it: the offline stand-in for the head's box was "there" when it
    first passed over the stair's last point, one lap under, so the stair had only ever been tried for its first
    lap. The stand-in now arrives only on its route's last stretch (`SnakeWay` the same), the scene writer takes
    heights in the route's own order, and a found way is sent as a point every 10 blocks, not block by block (the
    python stopped at each). The stair's second lap is now in the stress test (the table above) and in the film.
  - **The winding tunnel (72 "parts", every one the head, jaw or tongue, up to a quarter block deep; the body never):**
    lying still in a tunnel one block wide it turned its head 41 degrees to look at something, into the wall. That
    is the model's look (`RockPythonModel.look`, up to 50 degrees, older than the rail). **The look is now limited by
    the room beside the head, which the rail already measures** (`SnakeRail.roomAtHead`: the level room beside the
    track there, less how far the line lies to that side; the head turns at most as far as its snout's swing, 0.8
    block, fits). In the open nothing changes.
- **`land` tests (4 servers, 2026-12-02):** every python test passes; the two that fail are the eagle's, BUGS 539. Not
  run again on 2026-12-03: that day's changes are all on the drawing side, which the game tests' servers do not run;
  `SnakeRailTest` (in `./gradlew build`) holds the Java rule to the offline one.
- **A film steps the game, and the head's box then moves in fits on the screen** (two blocks' worth in three ticks,
  then none): the python's gait in a film flickers between its slither and its fast slither. In play the box moves
  evenly. It is the film's own doing, older than the rail; the bends above include it.

### Honest limits (carried over from the offline test, plus the game's own)

- An old giant in a 1-high cave, and square 1-wide tunnel corners: a part can still cut a block (offline 0.21 and 0.14
  deep at worst).
- A block put down or dug out under a python that is lying there: the firm part of the line is not read again until
  it crawls on.
- After a coil, the turret or a strike the body is laid out straight behind the head, as before the rail: in a tight
  bend that straight line can pass through a block until it crawls on.
- The spiral stair and the winding tunnel are the two grounds where the body bends past 45 degrees for a moment (a
  1-wide square corner on a stair is tighter than a big snake turns): no part in a block, but a sharp look for a tick.
- The offline floating depth was 0.09 block; the game's waterline is 0.28 (`SURFACE_PX`). The offline default is 0.28
  now and the water grounds were run again: still nothing in a block.
