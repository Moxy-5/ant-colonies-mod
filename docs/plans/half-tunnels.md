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
