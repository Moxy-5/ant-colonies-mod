# Half-size tunnels and digging by cubes: the plan

The user's idea: ants and termites take blocks apart cube by cube (4 pixels) and live in tunnels 8 by 8 pixels. Nobody is shrunk: the Matabeles draw their legs in. What Claude and Astra agreed, with every number:
`docs/reviews/half-tunnels-answer-to-astra.md`. Films: `tools/tunnel_walks.py`. Waits for the user's go on this plan.

## What we know from the code
- The walking code (`nav`) and the insect drawing (`InsectModel`, `AntRenderer`) are the same on `master` and on Astra's branch, so work there joins cleanly. `Nest` (450 lines) and `DigGoal` (100) differ: joint review first.
- Walking knows one floor, wall or ceiling a block, and narrow channels through a block (`Channel`, `Foothold.inChannel`). Half-size tunnels should grow out of the channels, not be a second system.

## The pieces
| | Piece | Touches | Needs |
|---|---|---|---|
| 1 | Legs-in walk: how much is worked out from the room beside her, leg pair by leg pair | `framework` client | nothing |
| 2 | Termite bundle: over four, rows of four round the jaws | `SavannaClientEvents` | nothing |
| 3 | The cube block: 64 cubes kept, saved, drawn, collided with; `dig()`, soil points | new files | the design |
| 4 | Room rules: `fits`, `joined`, `reachable`, on cubes alone | new files | the design |
| 5 | Walking through cube tunnels, and marking changed ground | `nav`, one chunk hook | 3, 4 |
| 6 | The rescue: the hold, slope before shaft, "Still With Me?" | `positionRider`, `walkHabits`, `RescueGoal`, clips | 1 (the shaft part: 5) |
| 7 | The colonies really dig this way | `Nest`, `DigGoal` | all, Astra's branch joined, joint review |

Cubes stay off for every species until 7.

## The waves and the helpers
- **Now, six linked sessions with ten helpers:** the legs-in walk; the bundle, the rescue hold and "Still With Me?"; the cube block; the "does she fit?" rules; a scout who plans the walking on paper; a rehearsal of joining Astra's branch. The starting session checks each result before joining the branches.
- **Then the walking,** by one builder with one bug hunter, after `half-tunnels-walking.md` (the scout's plan). It asks its own rule, whether an 8 by 8 pixel place is free, and not `fits` or `joined`: those say no to wide loads on slopes and yes in shafts. On the usual slope she starts leaning 7 pixels before the first step.
- **Then, with Astra:** her branch joined, a joint review, and the nest and digging (piece 7) by one builder and one reviewer. `Nest` has one writer at a time. To settle before colonies live in the tunnels: insects cannot fight in them with today's code.
- Claude (this session) writes the briefs, looks at every result, joins the branches and answers for the whole. One writer for each set of files; each builder in its own copy.

## Checks
Pieces 3 and 4 are tested by plain unit tests. Game tests: a cube block survives save and load; an insect walks a half-size tunnel with a bend, a slope and a shaft; a rescue ends in the hurt room. Speed is measured with 100 insects.

## Changed, 22 December: driver ants first
The user: the driver ants get the cubes and the small tunnels first, then Astra takes this code over for the termites and the Matabele. So piece 7 is no longer the next step: see "New order" in `driver-ants.md`.

## The cube block
Piece 3, built 22 December 2026 on `claude/cube-block-b1ca90`: `framework`, package `com.antcolonies.cubes`, block `colonyframework:cut_soil`. Two designs were made apart, then one critic attacked both.

**The choice.** One block for every soil. Its **block entity** (data stored with a block) keeps the soil and the 64 cubes. Its **block state** only says which of the six sides are still whole.
- *Why not only states:* 64 cubes have more shapes than states can number. *Why not a list kept with the chunk:* it saves about 0.6 MB for 5,000 blocks, but `/clone` and building files would lose the cubes, players would get them after the chunk, and old cubes could stay under a new block.
- *Why the six sides in the state:* Minecraft decides by the state alone which faces hide each other, and works out light on a thread that cannot read block entities. Without them: holes in the picture, daylight in the nest.
- *Never mark it `dynamicShape`* (as the savanna's cube trees are): that switches off our `PlainGround` speed-up for the whole section it lies in.
- *Drawn into the chunk's picture*, from the soil's own model cut to size, so any soil works and no frame pays for it. Inside the cut: the picture of the soil's underside.

**The doors.** `CubeDig.dig` digs for a colony, pays and tells. `CutSoils.ground` is the ground for the cube rules, `remaining` and `soilAt` for one block. `GroundVersions.mark` is the one marking method; `GroundVersions` says where the chunk hook goes. Which soils: the tag `cuttable`, today all of `diggable`.

**Rules for whoever builds on it.**
- The answer of `dig` is the truth, the news a help: before handing out work ask `CubeJob.done`, and close a finished job there. A shape whose last cube a blast took tells nobody.
- An old version does not stop a dig, it is only said. Take over the new number only when nobody else changed the ground.
- Points are saved with the colony, cubes with the chunk. After a crash they can be a few minutes apart, as mound soil is today.

**What the critic found**, all cured: a route worked out while land was missing stayed "true" once it loaded; stone counted as dug; the first picture of a loaded chunk could stay whole dirt; most bites would not have been seen; soil made of itself crashed the game; daylight at full strength through holes that do not meet. The first pictures showed one more: single sky pixels in cut walls, where joined faces meet; every face is now drawn 1/2048 of a block larger (`CutSoilModel.HAIR`), and in 99 pictures none was left.

**The measured cost** (22 December 2026, i9-10900KF and RTX 3080, a flat test world, medians of 5 rounds taken in turns, 1,000 cut blocks against 1,000 ordinary ones):

| | ordinary | cut |
|---|---|---|
| Graphics card, a frame, standing in the open | 0.052 ms | 0.063 ms |
| Graphics card, a frame, as tunnels in a hill (against whole-block tunnels) | 0.052 ms | 0.056 ms, inside the noise |
| Drawing the 8 sections anew, in the open, on the background thread | 19 ms | 33 ms |
| The same as tunnels in a hill | 29 ms | 29 ms |
| Saving, main thread, in the open | 0.5 ms | 1.1 ms |
| Loading the block entities, main thread | 0 | 1.3 ms |
| Zipped on disk | 5 KB | 17 KB |
| One dig, one a tick | 0.03 ms | 0.02 to 0.04 ms, the first bite of a block 0.06 to 0.1 ms |

- The worst pattern there is (all checkerboards of lone cubes) costs 0.30 ms a frame and 115 ms to draw anew.
- **To watch in piece 5:** asking whether an ant-size box is free takes 1.4 millionths of a second in a cut tunnel against 0.26 in a whole-block one. Ants that walk by their own cube rules should not ask Minecraft often.
- **Open:** in a first short run frames of 28 to 115 ms came during bites; 200 seconds each of digs and bites in turns did not show it again (2 frames over 17 ms with bites, 1 with ordinary digs).

**Known and left:** no shadow under an animal on a cut top (as on slabs); a painting stays on a side dug away; an arrow can hang in a dug wall; animals step a little clumsily on a bitten top; a building file turned round does not turn the cubes; cut faces have no soft corner shadow, so a bright cut floor can meet a darker ordinary wall.

**Before piece 7:** mound soils are not `cuttable` (`Mound.isMoundBlock` would call a cut one missing, and it would stop drying); `Nest.isSoil` and `isDugOut`, `NestLayout`, `ForagingHoles` and the pellet's look know no cut soil; cut turf gives its neighbours no ragged edge (`GroundEdgeModel`).

**Trying it:** `/antcolonies cubes bite 2`, `straight 6`, `slope 4`, `steep 3`, `shaft 2`, `info`, at the block looked at.
