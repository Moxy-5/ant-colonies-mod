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
- **Wave 1, four helpers:** builder A piece 1, builder B piece 2 then the rescue hold and "Still With Me?" (6), designer C the cube design (3, 4, 5: how kept, drawn, lit, walked, and what it costs with hundreds of blocks), critic D tries to
  break that design. The user can try the legs-in walk, the bundle and the rescue after this wave.
- **Wave 2, five helpers:** builders for 3, 4 and 5 (5 starts on 3's and 4's agreed method names), a reviewer who hunts bugs in all of it, a tester who measures speed and save and load.
- **Wave 3, with Astra:** her branch joined first, then piece 7 by one builder and one reviewer. `Nest` has one writer at a time.
- Claude (this session) writes the briefs, looks at every result, joins the branches and answers for the whole. One writer for each set of files; each builder in its own copy.

## Checks
Pieces 3 and 4 are tested by plain unit tests. Game tests: a cube block survives save and load; an insect walks a half-size tunnel with a bend, a slope and a shaft; a rescue ends in the hurt room. Speed is measured with 100 insects.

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

**What the critic found**, all cured: a route worked out while land was missing stayed "true" once it loaded; stone counted as dug; the first picture of a loaded chunk could stay whole dirt; most bites would not have been seen; soil made of itself crashed the game; daylight at full strength through holes that do not meet.

**Known and left:** no shadow under an animal on a cut top (as on slabs); a painting stays on a side dug away; an arrow can hang in a dug wall; animals step a little clumsily on a bitten top; a building file turned round does not turn the cubes.

**Before piece 7:** mound soils are not `cuttable` (`Mound.isMoundBlock` would call a cut one missing, and it would stop drying); `Nest.isSoil` and `isDugOut`, `NestLayout`, `ForagingHoles` and the pellet's look know no cut soil; cut turf gives its neighbours no ragged edge (`GroundEdgeModel`).

**Trying it:** `/antcolonies cubes bite 2`, `straight 6`, `slope 4`, `steep 3`, `shaft 2`, `info`, at the block looked at.
