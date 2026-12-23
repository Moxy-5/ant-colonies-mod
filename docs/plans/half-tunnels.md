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
