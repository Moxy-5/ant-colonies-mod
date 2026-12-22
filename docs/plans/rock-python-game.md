# The African rock python in the game (planned and built 2026-12-02)

The user, 2026-12-02: "lets add the rock python to the game neon designed it fully already they wont have any prey yet just
putting them in the game with there animations". Its model, two looks and 21 clips are Neon's (`docs/handoff/african_rock_python.md`,
approved `v10`). Animals are fun first: every number here is my pick, inspired by the real rock python (*Python sebae*),
no source checking.

## What a player sees (my picks)

- **Its size (Neon's card):** a young one 4 blocks long (one world spawn in six), grown ones 7.2 to 9.2 blocks (5.6 to 8.8 till 2026-12-21) (females
  longer, as in real pythons), and one grown spawn in fifteen an old river giant of 10 to 12 blocks in its own darker look.
- **Its day (a cold-blooded ambusher):** from 7:00 to 10:00 it basks coiled in the open sun (`coil_rest`); from 10:00 to
  16:00 it lies up coiled in shade (under a tree's crown or in tall grass); from 16:00 through the night it is out: it
  slithers (`slither`, about 2 blocks a second when grown) 12 to 24 blocks to an ambush spot, often by the water, creeping
  the last few blocks (`slither_prowl`), flicks its tongue as it stops (`tongue_flick`, tasting the air) and lies coiled
  in ambush for one to four minutes. No prey yet, so the ambush only waits; then it moves on. It swims across rivers at the
  surface (`swim`), head and crown out.
- **Waking:** after a long rest (a minute or more) it uncoils (`coil_out`) and yawns, setting its jaws (`gape_yawn`), before
  it moves off.
- **Threats (players, lions, crocodiles):** something coming within 10 blocks (a crouching player 5) and it stops and
  flicks its tongue at it; within 5 (crouching 3) it warns: out on the ground the open hiss (`alert_hiss`, its feint lunge),
  coiled the coiled fortress (`alert_turret`, straight up out of its coil). Within about 2 blocks of its head, or hit by
  something in reach, it strikes (`strike_lunge`): a bite on the clip's own tick 10 if the foe is still in reach (4 damage
  when grown, by its size). After its second strike, or a foe that stays near for 10 seconds, or hit from afar, it gives up
  and flees fast (`slither_fast`, 3 blocks a second), to water if any is within 16 blocks. A foe gone past 7 blocks for 3
  seconds and it relaxes (`alert_hiss_out`, `alert_turret_out`).
- **Its death:** the `death` clip, then gone two seconds later; 0 to 2 leather (my pick, its skin).
- **Not yet:** prey and the constriction clips (`constrict_in`, `constrict`, `constrict_out`; with the warthog, the user's
  pick for its prey), eggs and young of its own.

## The Minecraft side (the starting idea: the head leads, the body follows its track)

A real snake goes where its head goes and every part of its body follows the same track. An 8-block body cannot be one
box or one stiff model in Minecraft (it would swing round like a stick at every turn and go through hills), so:

- **Its box is its head** (0.6 wide, 0.45 tall when grown, by its size; a step up of a block): routes, collisions and water
  are the head's. The model is drawn behind it, the head's middle on the box (`RockPythonEntity.HEAD_PX`).
- **Since 2026-12-02 night the body lies on a rail instead** (`docs/plans/python-rail.md`, built into the game: `SnakeRail`, `RailedSnake`, `client/RailedBody`); what follows is how it was drawn before, kept for the record.
- **The body follows the head's track** (the framework's `TailDrag`, new track mode): each joint of the body behind the
  forebody lies on the way the forebody went, a body's length back along it, and on the ground under it (over a step it
  drapes from the edge; in water it floats along the surface). The clips ride on top: going straight on flat ground the
  body is exactly the clip. The drag has the body in the clips that keep the forebody where it stands (idle, the
  slithers, swim, tongue flick, yawn, hiss, death); the clips that gather the body (the coils, the turret, the strike)
  have it themselves, and the body lies straight behind the head after them as they end.
- **Coiled (the coils and the turret) it is drawn where it coiled:** Neon's coil gathers the body round the model's middle,
  3.5 blocks behind the head. The coil's place and heading are synced (`coilSpot`), its box moved onto the coil's middle
  while coiled and back to its head's place as it uncoils; the drawing holds the coil's place until the box is back.
- **Hit boxes along the body** (`HitChain`, placed along the head's track on the server; coiled, round the coil).
- **Its own spawning group** (`ANTCOLONIES_ROCK_PYTHON`, cap 1 round a player (2 till 2026-12-21), one at a time, never within 48 blocks of
  another python), in big savannas (the quiet-savanna gate), on grass, dirt or sand at the ground's top; kept within 96 blocks
  of a player, removed past 128.

## Steps

1. **The python itself:** `RockPythonEntity` (doings, clips, gaits, its body's track and hit boxes, its coil place),
   `RockPythonMind` (its day, its warnings and strikes, fleeing), `client/RockPythonModel` (the track, the coil place, the
   head turned to what it watches), `client/RockPythonRenderer` (its two looks), registration, spawn egg, life file, loot;
   the framework's `TailDrag` track mode with its unit test. Game tests (`land`): it coils to rest, warns and strikes a
   player, flees after strikes, its slither pace, swims a river.
2. **Spawning by itself:** the spawning check list (`CLAUDE.md`): its group, its spawn rule, the gate, the world's own checks
   in a game test, its row in `docs/LIVING-THINGS.md`.
3. **Checks:** `clip_check.py` offline with the new switch (coil to turret), frame films of every clip and of the body
   following its track round turns and over a step (`tools/film/rock_python_frames.film`).

Later: the warthog as prey (constriction, the yawn after a meal), eggs in old termite mounds and burrows (real rock pythons
lay in them), the mud coat.

## As built (2026-12-02, `claude/rock-python`)

Steps 1 to 3 built. Measured in the game tests (`RockPythonTests`, `land`): its slither 1.95 to 1.96 blocks a second (the
plan's 2), its creep 1.46 to 1.48 (1.5), its last hit box 6.5 to 6.75 blocks behind its head on the move; basking, its
fortress at 5.1 to 5.2 blocks from a player walking up and its retreat at 1.8; struck twice by a player stepping in front of
it (two bites of 4), then off 8 blocks; afloat at 2.3 blocks a second, its crown 0.28 under the surface, out on the bank in
8 s; the world would spawn it at one height in a column's six over grass, sand, coarse dirt and under leaves.

Found and fixed on the way:
- A flight straight out of its coil jumped 17.3 px at the tail (`clip_check.py`): it unwinds with `coil_out` first.
- After its second strike, a foe still in reach was struck again forever (the strike was checked before the giving up):
  strikes stop at 2.
- A flight's spot was one random spot up to 20 blocks away, at times 3 blocks off, so it stopped near its foe: now the
  farthest of 8 tries, at least 14 from its foe when one is found (`FLEE_FAR`, `FLEE_TRIES`).
- A led python (the film camera) takes the film's speed as its pace (1 its slither).

Its body on the move (`tools/film/rock_python_moves.film`, 2026-12-02; the user saw its back half and tail in the ground
going up the step in the films):
- Steering: the shared pure pursuit (`Turns.steer`, `STEER_REACH` 2 blocks a size) and route points behind its head count
  as passed (`passBehind`): it had orbited a corner its head swung past.
- The track: no `MAX_SIDE` hold in track mode (the tail flickered at a tight bend); only going on lays track (held while it
  lies still, `holdTrack`; going back over it takes it back off: the film's two drawings a frame zigzagged it and the
  tail's tip flicked).
- The clip's side to side wave goes into the drag before its heights (`TailDrag.sway`): turned on afterwards, climbing a
  block its back half sank up to 0.9 into the ground and its parts cut the block's corner. The user's call: keep the look
  (the travelling wave), not a body lying only on its track.
- Each bone keeps its back up (`DraggedTail.upright`; it had twisted 20 to 32 degrees after a step).
- Over a block's edge ahead its body bends round the corner a body's thickness from it (`TailDrag.least`).
- The film's parts inside blocks 209 to 2 (0.07, a moment each). Left: the lurch as its head pops up a block (BUGS 551).

