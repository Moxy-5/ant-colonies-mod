# The rock python's body: the rail (a rethink, tried offline 2026-12-02; not in the game yet)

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

## The offline tools (all in `tools/`, nothing in the game changed)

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
| Inclines, at a slant | 156 | 0.0% | 0.01 | 45° | 0.3% | 69% | 2.2 |
| Caves | 21 | 0.9% | 0.09 | 66° | 1.2% | 69% | 4.6 |
| Inclines with turns | 27 | 0.1% | 0.07 | 61° | 0.2% | 75% | 4.3 |
| Water | 6 | 0.0% | 0.01 | 36° | 0.03% | 89% | 0.7 |
| Random hills | 60 | 0.0% | 0.01 | 52° | 0.09% | 73% | 3.0 |
| Random rough ground | 60 | 0.3% | 0.09 | 76° | 1.0% | 74% | 5.6 |
| Random terraces and cliffs | 60 | 0.04% | 0.07 | 68° | 0.3% | 75% | 5.6 |
| Random caves | 60 | 1.1% | 0.21 | 67° | 0.4% | 81% | 6.2 |
| Random winding tunnels | 59 | 4.0% | 0.14 | 72° | 3.1% | 51% | 4.9 |
| Random river banks | 60 | 0.0% | 0.02 | 60° | 0.1% | 90% | 3.6 |
| **Everything** | **647** | **0.7%** | **0.21** | **76°** | **0.7%** | **71%** | **6.2** |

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

## Into the game (not started; four steps, each with its own checks)

1. **The rail in Java, in the framework** (a neutral body part beside `TailDrag`, for any long animal): the track, the
   two smoothings, the rope sum, the drawn line. A unit test replays cases written out by `snake_rail.js` and must match
   it joint for joint, so the offline page stays the truth.
2. **The python on the rail:** `client/RockPythonModel` places the body bones from it (and flattens them by scale under
   a low roof) in the clips where `TailDrag` has the body today; the head box's front moved to the snout
   (`RockPythonEntity.HEAD_PX`); the hit boxes (`HitChain`) laid along the same track; the hand-over to and from the
   coils and the strike as today.
3. **The head box's moves:** the test's stand-in needed three things the game's python does not have yet: stepping up
   only where its route climbs (an unplanned hop up a block beside its way threw the front of the body a block),
   looking closer ahead when it bumps (the plain pure pursuit jammed in tight twisting places), and the route's next
   points and heights sent to the client for the look-ahead.
4. **Proof in the game:** an obstacle course film (`tools/film/`) of the test's hardest named grounds, frame by frame
   from three sides, its `checks.txt` parts-in-blocks and jumps beside the offline numbers; the `land` tests.

Cost to check in step 1: the rope sum is a few hundred numbers near the head each tick and each python on screen has
its own; with a cap of 2 pythons round a player that is small, but it is measured before step 2, not guessed.
