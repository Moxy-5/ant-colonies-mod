# Driver ants into the game: the handoff

Written 23 December 2026 by the session that led the driver ants until now, for the sessions that take over. It stands alone: the old chat is not needed.
**Read this page, then only the files your own part names.** The rules of the project are in `CLAUDE.md`, and they win over this page.

## Where it stands, in five lines

- The user chose the models (made by Astra), and ten animations exist as films. **No driver ant is in the game.**
- The block that can be dug away cube by cube is built and tested, and its lag check is good: 1,000 cut blocks cost next to nothing to draw. No insect has walked on one yet.
- The rules for "does she fit" are finished. The walking in small tunnels is planned on paper, not built.
- **Order, decided by the user on 22 December: driver ants get the cubes and the small tunnels first. Astra then takes the finished code for the termites and the Matabele and adjusts it.** Astra is back about 27 December.
- Four sessions work now, side by side (parts 1 to 4 below). A fifth joins them. Then comes the home, then raids and moving, planned with the user.

## What the user wants

- "Clean cute animation, it's the little things genuinely", imagination "but not too much where it gets cartoonish". Fun in Minecraft first, then faithful.
- A smaller project than Termites 2.0. **100 to 120 ants when grown**; 2,000 was "way too much". No ants that are only drawn: everything near a player is real.
- **Bigger ants break off more soil than small ones** (their own idea). Tunnels half a block wide and half a block tall. **Nobody is shrunk.**
- Colony life first. What they do to the player comes later, with the user.
- They have not said yet what they think of the ten films. They were told they can still turn one down.
- No coding experience: plain words, short, what to summon and what to look at. Show films as players in the chat. They want to be asked before a new big step starts.

## Decided, do not reopen

| | |
|---|---|
| Scale | 1 block is 16 pixels is 30 mm of ant |
| Cubes | 4 pixels, 64 to a block, one 64 bit number: bit = x + 4 z + 16 y, set = soil still there (`CubeMask`) |
| Pay | 5 points a cube, 64 a pellet, the rest (under 64) kept by the colony |
| Digging | **the swipe** (the user's idea, film approved 23 December): one bite, then a flurry of the front legs; whole cubes go from the wall and only crumbs fly. Others carry the loose soil out while the digger stays at the wall. Section "How they dig" |
| News | `SHAPE_DUG` when a job's shape is done, `BLOCK_DUG` only when all 64 are gone |
| Tunnels | 8 by 8 pixels; slopes 1 up for 2 along, steep 1 for 1, shafts; the shapes are in `CubeShape` |
| Fit | "does not fit" is a hard no in the route search, never a preference in `walkHabits` (those are dropped and searched again) |
| Walking | she needs a free place of 2 x 2 x 2 cubes, counted over block borders (`Spots`, to be built). **Never ask `CubeRules.joined` for walking:** it says no to wide loads on slopes and yes in shafts |
| Meeting | feelers first; a carrier of a wounded one goes first, then a loaded one, then the one with the longer way back; lower id on a tie |
| Legs | feet that are down do not slide |

## Measured: who fits

Walking, legs out, in block pixels (16 to a block), from the chosen models and `tools/driver_ants_walk.py`:

| | wide | tall | long | body alone, wide | her walk, blocks a second |
|---|---|---|---|---|---|
| small | 1.6 | 0.6 | 1.9 | 0.3 | 0.18 |
| medium | 2.7 | 1.0 | 3.2 | 0.8 | 0.22 |
| soldier | 4.4 | 1.7 | 6.0 | 1.9 | 0.16 |
| queen | 7.9 | 4.5 | 22.4 | 5.1 | 0.14 |

- Small, medium and soldier walk through 8 by 8 with their legs out, and pass each other. They do not need the legs-in walk; one line in a body plan turns it on if it is ever wanted.
- **The queen cannot use a small tunnel:** 22 pixels long, she gets round no bend, and she fills the width. Her way in and her room must be at least a whole block wide and tall, with wide turns. Not measured in a bend.
- One cube (4 pixels) is longer than a medium worker. So whole cubes never fly and are never carried: they break into crumbs (see "How they dig").
- Film speeds are slow for the game (a tunnel of ten blocks takes 45 seconds). The game's speeds are not decided. If you change them, the stride must follow, or feet slide.

## Facts that shape the design

From `docs/research/driver-ants.md`, where the sources are:

- **A new colony is an old one that splits:** queen and workers arrive together. There is no lone founding queen who digs. So a colony starts with a queen and a band of workers.
- Nests are mostly at the foot of a tree, with roots laid bare; queen 20 to 50 cm down. Much soil is brought up. They stay for days or weeks, then move.
- Eggs, grubs and pupae of every age lie side by side. Small workers do most of the digging; the soldiers' jaws are wrong for it, so soldiers guard.
  The user's own rule is "bigger ants dig more". Settled with them on 22 December: a medium clears more a swipe than a small one, and a soldier only now and then cracks out a chunk with her jaws. See "How they dig".
- They are blind: feelers and touch lead them. Two colonies turn away from each other.
- There are no true castes, one run of sizes: sizes should overlap, and an ant keeps her size for life.

## How they dig: the swipe

The user's idea of 22 December, because biting soil out a mouthful at a time was too slow for them. They saw the film on 23 December: "Its perfect!". **A game clip should match it.**
It takes the place of the old bite, pull and carry as the normal way to dig. Cubes, tunnels and pay stay as they are.

- Film, tool and note are on the branch `driver-ants-swipe`: `docs/plans/driver-ants-ten/swipe.md` has every time, place and piece.
- **The digger** feels the wall, bites once, strikes with her front legs on four standing feet. The cubes go 1.30 seconds after the bite; the crumbs land in a loose pile behind her. She stays at the wall.
- **The carrier** packs a load from the pile, backs off, turns and carries it out. Digging does not wait for her.
- **Cubes a swipe:** small 1, medium 2 (one above the other, at one moment), a soldier now and then a chunk of 4 with her jaws. Only the medium one is filmed.
- **Pace:** a bite about every 5 seconds. A block of small tunnel is 16 cubes, so about 40 seconds for one medium digger.
- **Loads:** 64 points a pellet at 5 a cube is about 13 cubes a load, so a block of small tunnel is a little over one load. `CubeDig.dig` takes several cubes in one call and needs no change.
  With the heap five blocks away, a carrier at the film's pace is gone about 45 seconds, so one medium digger keeps one or two carriers busy. Worked out, not tried.
- **The aim:** the first rooms done within one Minecraft day (20 minutes).
- **The old jaw pull** (`digging.md`) stays as a rare moment for hard soil or roots.
- **Honest about it:** the swipe is borrowed from Saharan silver ants. For African driver ants only carrying in the jaws was found.
- Paces and cubes a swipe are Claude's picks and may change if they play badly. **Not known:** how many crumbs the game can draw when many dig at once, and how much of it shows on so small an ant.

**What the shared colony code cannot do yet:** a colony cannot move (`Colony.center` is final); there is no pupa stage; nothing hunts wild animals for a colony; another colony's insect counts as a foe
(`Fights.isFoe`), so keep driver ants far from termite mounds and Matabele nests. The bees move house with a book of their own (`bee/HiveBook`): the pattern to look at for moving day.

## Whose files are whose

- **Astra's, not to be changed:** everything of the termites and the Matabele, and `Nest.java`, `DigGoal.java`, `Mound.java`, `RaidDefence.java` in the shared code. Read them.
- The driver ants go round them: a digging goal of their own on `CubeDig.dig`, and finished rooms handed over with `Nest.settle(site, rooms)`, as `MatabeleNest` does.
- `framework` names no species; the compiler checks it. Put anything of use to termites later there, without a name.
- `C:\Ant Mod` holds another session's unfinished mound-drying work (about 15 changed files, `Mound.java`, `MoundDrying.java`, `SavannaMod.java`, `SavannaBlocks.java` and more). Never commit or change it.
- `Blockbench/Driver-ants/` in `C:\Ant Mod` holds Astra's original models. They are in no git branch. Do not touch them; our copies are in `Blockbench/Driver-ant-films/models/`.

## Every branch, all on GitHub

| Branch | What | State |
|---|---|---|
| `claude/driver-ant-films` | this page, the plans, the models, the animation kit | start here |
| `claude/cube-block-b1ca90` | the cube block, `CubeDig`, the fit rules inside it | done (9e6b65446): tests and lag check good; its notes and numbers are in its own `docs/plans/half-tunnels.md`, "The cube block" |
| `claude/fit-rules-3ab1eb` | the fit rules, final | done; the cube block's branch has all but a changed comment |
| `claude/walking-scout-4608f5` | the walking plan | done; the plan is copied to `docs/plans/half-tunnels-walking.md` here |
| `claude/ants-walks-597fe8`, `ants-standing-1a3e5d`, `ants-greeting-07f001`, `ants-guard-d05e87`, `ants-baby-81b689`, `ants-feeding-cd46d4`, `ants-queen-18d0a3`, `ants-digging-16fda5`, `ants-bite-024793`, `ants-hurt-138c9d` (all `claude/`) | the ten films: a tool, a note and an mp4 each, no other file | done, not merged |
| `claude/legs-in-02c7c5`, `claude/bundle-rescue-399d6c` | Matabele: legs drawn in; termite bundle, rescue, "Still With Me?" | done; **wait for Astra**, not for the game now |
| `driver-ants-swipe` | the swipe dig: tool, note and film | done, approved by the user, not merged |
| `claude/join-rehearsal-874254` | trial of joining Termites 2.0 with `master` | **never merge**; its report holds the steps and the questions for Astra |

What each session wanted others to know is in `notes/` beside this page.

## The four parts, side by side

Common to all four:

- Work in your own copy, never in `C:\Ant Mod` itself. If you are in `C:\Ant Mod`, make one: `git worktree add .claude/worktrees/<name> -b <your branch> origin/<start>`.
- Push to the branch name given for your part, exactly: the others look for it. Do not merge into `master` or into each other. To use a file of another part: `git fetch`, then `git checkout origin/<branch> -- <file>`, and say so in your report.
- Only the files your part names. Two sessions never write the same file. If you need something from another part, leave a line in your report instead.
- Two helpers each, once, after a first working version: one judges what the player sees, one hunts faults without being told what you think of it (for part 4: one attacks the plan, one checks the facts).
- One Gradle build or test server at a time in each session, never `./gradlew --stop` (it stops the others' builds). Stop and say so if the disk has under 2 GB free (it filled up on 22 December). Commands of about a minute, independent parts side by side.
- Facts about real ants: Exa search first, then Google in the side browser. Mark what is read and what is your pick.
- End by looking at your own work, committing, pushing, and telling the user in a few plain sentences: what changed, how to see it, what was not checked, your branch.

**Names all parts use.** Living ants: `driver_ant_small`, `driver_ant_medium`, `driver_ant_soldier`, `driver_ant_queen`. For each: `geo/entity/<name>.geo.json`, `animations/entity/<name>.animation.json`,
`textures/entity/<name>.png`, `body_plans/<name>.json`. Young: `driver_ant_egg`, `driver_ant_grub`, `driver_ant_pupa`. Test category: `driver_ants`.

### Part 1. The ants in the game
Branch `driver-ants-bodies`, from `claude/driver-ant-films`.
- Turn the chosen models into game models with a script (`tools/driver_ant_models.py`), so they can be remade: small, medium, soldier, queen, egg, grub, pupa, pale new adult. A simpler far model for the soldier (279 boxes) and the medium one (128).
- They share the Matabele's bone names but have **no `carry` bone**: add one at the jaws. In these files `leg_l`, `antenna_l`, `mandible_l` lie on the ant's right as she walks; `tools/driver_ants.py` turns that round in one place (`SIDE`).
  Check a left turn and a lost leg in the game. The pale soldier's file has two belly cubes hanging on the jaw (`gaster_back_22`, `_23`); mend as in our soldier.
- Entities, sizes with overlap kept for life, spawn eggs, renderers, body plans, English names. The pattern: `MatabeleEntity`, `InsectSizes`, `SavannaEntities`, `SavannaClientEvents`; put the driver ants in classes of their own and add only single lines to those shared lists.
- Without a colony they walk about, stand, climb, flinch, die. Turn off Minecraft's own tipping over at death for them, or they fall twice.
- They do not fight Matabele or termites, and are not fought, for now.
- Clips come from part 2, which pushes the walks, `idle`, the turns and `death` first. Until then use a stand-in, and never edit the animation files yourself.
- Tests: one spawns, saves and loads; one walks up a wall. Measure the drawing cost of 100 mixed ants next to 100 Matabele.
- Done: the user can place each one from a spawn egg and watch her walk.

### Part 2. The ten films as game clips
Branch `driver-ants-clips`, from `claude/driver-ant-films`.
- Bring in the ten films' tools, only these two files of each branch: `git checkout origin/claude/ants-<...> -- tools/driver_ants_<name>.py docs/plans/driver-ants-ten/<name>.md`.
  And the swipe dig, which came later: `git checkout origin/driver-ants-swipe -- tools/driver_ants_swipe.py docs/plans/driver-ants-ten/swipe.md`.
- One script, `tools/driver_ant_clips.py`, writes the four animation files (and the grub's). Read how `tools/matabele_anims.py` does it, and `docs/ANIMATION-GUIDE.md`. You own the animation files and `tools/driver_ant_clips.py`, nothing in `src/main/java`.
- **First, and pushed at once, because part 1 waits for it:** `walk_slow`, `walk`, `walk_fast`, `idle`, `turn_l`, `turn_r`, `death` for small, medium, soldier; `walk`, `idle`, `death` for the queen. The shared code reads each walk's stride and speeds from the clip's timeline (`stride`, `swap`, `speeds`; see `matabele_minor.animation.json`), and also looks for walks with a lost leg.
- Then the pieces: clean a feeler, feel about, greet (long and short), guard (rear up, hold, ask, come down), lift, carry alone, carry as a pair, set down, feed and be fed, beg, lay an egg, **the swipe dig** (the pieces are listed in `swipe.md`, digger and carrier), the old jaw pull as the rare one (feel, bite, pull, give, carry, drop, wipe), bite and hold, limp.
  The swipe comes first of these: it is how they dig. Small and soldier have no film of it; make theirs from the medium one and show them to the user.
- The films move real points in space; a clip only turns bones. Whatever needs two bodies to meet (greeting, pair carrying, feeding, and the digger with the carrier across the pile) needs a list for the builder: who stands where, which way, at which second. Write it as `docs/plans/driver-ants-game/clips.md`, with each clip's **reason to play** (each film's note names one; never a random roll).
- The queen's belly waves use bone scaling, which was never tried in GeckoLib. Her seven belly joints are not in the shared pose kit.
- The approved walk stays as it is. Do not restyle the films.
- Done: `python tools/clip_check.py` is clean for them, and the user gets one film of the clips drawn as the game draws them.

### Part 3. Walking in the small tunnels
Branch `driver-ants-tunnels`, from `claude/cube-block-b1ca90` (it holds the cube block and the rules).
- The plan: `git show origin/claude/driver-ant-films:docs/plans/half-tunnels-walking.md`. Do its steps 1 to 5: `Spots`, straight and bend, the drawing, doors, slopes and shafts. Meeting (6) and marks (7) only if all of that is good.
- **Look at step 2 in the running tests before step 3:** does the body follow the line at the game's pace, does she get in and out.
- Its biggest risk is the drawn body and the real position drifting apart in bends. On the usual slope she starts leaning 7 pixels before the first step, on the steep one 5.
- Astra changed `AntNavigator` in two spots, a short reach down a wall (around lines 1370 to 1400), and `AbstractAntEntity` in twelve (around 3400 to 3445). Stay out of those lines, so that joining stays easy.
- Until the driver ants exist, test with a Matabele minor (3 pixels wide). The small driver ant is far smaller (0.6 tall): check that nothing divides by, or rounds away, so small a body.
- The way through must work for any insect at most 4 pixels wide and tall in its narrowest stance; the soldier is 4.4 wide with her legs out, so give her a tunnel width of her own in her body plan.
- **Measure the walkers' cost:** asking Minecraft whether a box is free takes 1.4 microseconds in a cut tunnel and 0.26 in one of whole blocks. Small for one insect; try it with 100.
- Until the chunk hook is there (step 7), a block that a player places or breaks does not move the ground's version (`GroundVersions.mark`).
- If the cube block itself has a fault, say so rather than mend it here.
- Tests, category `legs`: in by a door, round a bend, up a slope and a shaft, out again; saved and loaded inside a shaft; a tunnel filled ahead of her.
- Done: a test command lays a bank of soil with a tunnel through it, and the user can watch an insect walk it from end to end.

### Part 4. The home, on paper
Branch `driver-ants-home`, from `claude/driver-ant-films`. No game code. One plan, `docs/plans/driver-ants-game/home.md`, and pictures.
- **Where and what:** the foot of which trees, how a place is chosen, what happens on a slope, at water, under a village. Entrances, small tunnels, the queen's wide way and room, brood rooms, food, the heap outside that grows by the same cubes.
  Give sizes in blocks and pixels, and how many cubes the whole nest is.
- **Who digs what, and how long it takes** for 20 ants and for 100: use the numbers in "How they dig" (cubes a swipe by size, loads, one or two carriers to a digger), Minecraft's 20-minute day. Say where the loose piles lie, how many diggers fit at one wall, and what happens to a pile when no carrier comes. It should be visible work, not over in a minute and not a week.
- **The start:** a queen and a band of workers arrive at a tree. How this fits `Colony`, `Population` and `Nest.settle` (read `MatabeleNest`, `MatabeleColonies`, `BuildLife`, `AwayKit`): `settle` was made for rooms that are there already. Say what it does with rooms still to be dug.
- **Life in it:** eggs, grubs, a pupa stage (new), pale new adults that darken; feeding; growth to 100 to 120. What they eat before there are raids. What happens away from the player, after days, and to a player who digs into it.
- **Later, without closing the door:** moving day, the living curtain of ants, the raid.
- What needs a change in Astra's files, if anything: list it, do not design around it in secret.
- Pictures: a cut through the nest from the side and from above, true to scale, with ants in it (`tools/half_tunnels.py` and `tools/coat_film.py` draw cubes and ants).
- End with the build cut into pieces that can be tried one at a time, and at most two questions for the user, each with your recommendation.
- Done: the user sees the pictures and can say yes or no.

## After the four: the joining session

Paste: *"Read `docs/plans/driver-ants-game/README.md` on origin/claude/driver-ant-films, the part 'After the four', and do it."*

1. Check that the four branches are pushed and read their reports. The cube block's lag is measured and good. One thing to keep an eye on when many ants dig: a few slow frames (28 to 115 ms) in one short run, not seen again in a longer one.
2. Make one branch from `master`, join `claude/driver-ant-films`, `driver-ants-tunnels`, `driver-ants-bodies`, `driver-ants-clips`, `driver-ants-home`. `docs/plans/half-tunnels.md` was added to at its end on two of them: keep both. Look where shared lists were touched twice: `SavannaEntities`, `SavannaClientEvents`, `SavannaTests`, language files.
3. Put them together: the soldier's tunnel width, driver ants in the test tunnel, the clips behind their reasons.
4. `./gradlew build`; the categories `driver_ants` and `legs`; look at films yourself.
5. **Ask the user before it goes into `master`**, and check first that nothing in it touches the unfinished files in `C:\Ant Mod`.
6. Then the home, by its plan, one writer for one set of files.

## Loose ends, so that nobody trips over them

- `tools/coat_film.py` leaves its browser folders behind in the temp folder (7 GB on 22 December): `Stage` does not always clean up. Worth a small fix by whoever has the film tools open.
- A Matabele rescuer who is attacked fights with the wounded one still in her jaws. For Astra, with the rescue.
- Insects cannot fight inside small tunnels with today's code (`standsToFight` wants floor and solid ground). Settle it before colonies live in them.
- Mound soils cannot be cut by cubes yet; the termites need that. The cube block's own notes are in `docs/plans/half-tunnels.md` **on its branch**.
- Questions for Astra about joining Termites 2.0 are in `docs/reviews/joining-termites-2-rehearsal.md` on `claude/join-rehearsal-874254`.
- What the leader learned the hard way: a check that measures nothing prints nothing, so look for the number, not for silence. The films first left out four pixels of soil and looked too good. Look at frames of a film yourself before you call it done.
