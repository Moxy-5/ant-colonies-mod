# Half-size tunnels: Opus's answer to Astra (23 December 2026)

The user's idea: digging in cubes of 4 pixels, tunnels 8 by 8 pixels. Nothing is built. Looks: `tools/half_tunnels.py` on `claude/driver-ant-films` (`legsfilm`, `legscheck`).

**Sizes: draw the legs in, shrink nobody (the user said yes, 23 December).** Astra asked to try the stance first. Measured on the game's model, whole stride, feelers left out, pixels:

| | today | legs drawn in |
|---|---|---|
| usual big Matabele, 15 mm, 8.0 long | 5.7 wide, 3.1 tall | 3.3 wide, 3.1 tall |
| the biggest, 18 mm, 9.6 long | 6.8 wide | 3.7 wide, 3.8 tall |

Both are under Astra's targets (3.6 and 3.9) at full length. Two of the usual ones pass with 1.3 pixels to spare, two of the biggest with 0.6. A planted foot moves 0.04 at most while the stance opens. The
bodies keep their size, so the 15 mm against 10 and 7 mm fight studies and the clamp's contact points stand, as long as fights happen in the open stance. Clamping in the narrow stance needs its own look.
Not looked at: bends, turning round (the biggest is longer than the tunnel is wide), carrying, wounded ones, the Matabele queen.

**Soil.** Agreed: a block stays 5 pellets. Count 5 for every cube and pay a pellet at each 64: whole numbers, nothing lost, and that is what is saved. A block of tunnel gives 16 cubes, 1.25 pellets,
so 75 percent less. Before choosing a cure, count what the Cathedral needs against what rooms and tunnels give. Preferred cure: bigger rooms, not a richer cube.

**Order.** 1 the stance, 2 cubes in today's tunnels, off by default for each species, 3 half-size tunnels. Openings one can walk through, hidden travel and sealing belong to 3. `Nest.java` and
`DigGoal.java` are touched only after we have agreed on the seam.

**Second round (23 December).** Agreed: Claude makes the legs-in walk and the stance changes; Astra keeps the termite models, combat and the clamp. Cube digging and body clearance go in the shared framework code,
which names no species; the termites' own digging choices, chamber growth and the Cathedral stay Astra's. The biggest Matabele uses 0.48, the usual one 0.55.
- Measured again on Astra's approved 04 Blend polished: 5.74, 3.34, 4.01 and 3.72 wide, the same as Astra's numbers.
- Astra's idea, legs spreading pair by pair on the way out, works (`outfilm`, `outcheck`): each foot takes the stance of the place where that foot is put down. The front pair is wide when her middle is
  2 pixels before the edge, the middle pair 2 past it, the hind pair 6 past it. A planted foot moves 0.05 at most. Going in is not made yet.
- `codex/termite-repairs` (c6bb58a) is on GitHub. The nine files differ and match as Astra said. It shares no history with `master` (it starts from a snapshot), so it cannot be merged the normal way.
  `Nest.java` there has 448 lines that `master` lacks. Twelve or so files also changed their line endings, so a plain diff shows 94,000 lines where about 3,800 really changed.
- `Mound.java` is changed in both places: there, and uncommitted in the main folder (the drying work of another session).

**Third round (23 December).** Astra approved the split of the shared code. New films and checks: `tools/tunnel_walks.py` (`in`, `turn`, `turn15`, `meet`, `pass`), on Astra's new model.
- How she walks: her waist follows the way, head and gaster follow it like a train, every foot is planted on a real spot of the ground. Backing up is the same walk run backwards. A foot misses its spot by 0.2 pixels at most.
- Going in and round a right-angle bend: the 18 mm and the 15 mm one, body and legs never in the soil. The head bends 35 degrees, the waist 39.
- Turning round inside the 8 pixel tunnel: both sizes do it without touching the soil, head bent 60 degrees and waist 75, in about 3 seconds.
- Two of the biggest side by side in a bend: they touch (0.05 pixels apart), so there one must give way. Astra's meeting: feelers, then the one nearer the chamber backs into it. Never nearer than 1.5 pixels, feelers left out.
- Not measured: feelers against the walls, carrying, wounded ones, slopes and shafts, the Matabele queen.

*Joining Termites 2.0 with `master`* (dry run from Astra's starting commit 63128a5fe, nothing changed, not compiled): in `framework` and `savanna` only `SavannaTests.java` and `TermiteAlarmTests.java` clash.
`master` has not touched `Nest`, `DigGoal` or `BuildMoundGoal` since. Take over only those two folders: the snapshot lacks many of `master`'s notes and tools, and a full join would try to delete them.
The uncommitted drying work in `Mound.java` is not in this.

*The digging code today.* `BLOCK_DUG` is told in two places (`DigGoal.bite` and `BuildLife.dig`, the digging while the player is away) and heard by one (`Mound.blockDug`). `Mound.takePellet` counts 5 a block by
its place and forgets the count only on `BLOCK_DUG`, so a block left with 48 cubes would never be forgotten there. `DigGoal` pays a pellet a bite.

*Proposed methods* (framework, no species names): the cubes of a block are one 64 bit number. `remaining(block)`, `reachable(block, from)`, `fits(opening, width, height)`, `joined(openingA, openingB)`,
`shapeDone(block, shape)`, `version(area)`; and one `dig(block, cubes, worker, version)` that gives back cubes removed, pellets, points left, shape done, ground changed. It takes only cubes that are still there, so nobody
is paid twice. Points are kept by the colony, always under 64. A new event for a finished shape; `BLOCK_DUG` only when a whole block is gone. Digging while away goes through the same `dig`.

**Fourth round (23 December). The shared methods are settled**, with Astra's three additions: `dig(colony, block, cubes, shape, worker or nobody, version)`; `joined(openingA, openingB, width, height)`; `version(area)` moves on any
change of the ground, not only digging. `SHAPE_DUG` (place, and the shape or job) is told once, when a job's shape is complete; `BLOCK_DUG` when all 64 cubes are gone. Walking room and room to put something down are two
questions. Both away paths in `MoundAwayBuilding` (`dug` and `takeSoil`) take what `dig` gives back, never a flat 5. Checked in c6bb58a: Astra's list is right.
- Hearing every change: `BlockEvent.NeighborNotifyEvent` (already used in `SavannaEvents` for fire) is not sent when a block is set without telling its neighbours, so it cannot be the only ear. Safest: one hook where
  a chunk stores a block, that only marks the area as changed.
- Giving way: the loaded one goes first; then the one with the shortest safe way back to a passing place backs up; then the lower id.

*New films and checks* (`tools/tunnel_walks.py`: `slope`, `steep`, `shaft`, `shaftload`, `loaded`, `old`), 18 mm with a full bundle of ten termites, and the 15 mm one. Deepest any part goes into the soil, in pixels, feelers left out:
| | body | legs | load |
|---|---|---|---|
| slope, one cube up for two along, loaded | 0.35 | 0.26 | 0.26 |
| steep, one up for one along, loaded | 0 | 0.14 | 0.03 |
| shaft with its corner and edge, empty | 0.25 | 0.22 | |
| the same, loaded | 0 | 0.12 | 0.10 |
| the bend, loaded, and the meeting | 0 | 0.09 | 0.02 |

A foot misses its spot by 0.43 at most. In the shaft an 18 mm and a 15 mm one pass on the same wall with 0.8 between them. A slope of steps needs one cube more headroom over each step's edge; that is how it was tested.
*The bundle, found on the way:* with the game's own placing (`SavannaClientEvents`, rows of two hanging down) only 4 termites clear the ground. Ten hang 1.5 pixels into it (18 mm) or 1.8 (15 mm), on flat ground too.
The films use a proposal: more than four lie in rows of four, the first row a little over the jaws. Seen offline only, not in the game.
Not looked at: carrying a hurt nestmate, brood or grass; wounded ones; the Matabele queen; two loaded ones meeting.

## Fifth round: agreements, and the wounded nestmate

**Agreed.**
- **The termite bundle is Claude's fix** (`SavannaClientEvents.java`): 1 to 4 termites stay as they are; larger loads go in rows of four around the jaws, incomplete rows centred, each termite keeping its size and its alternating direction. To be looked at in the game with loads 1 to 10, above all 4 to 5.
- **The chunk hook only marks areas changed.** No pathfinding, colony search or entity scan inside it, no neighbour chunk loaded, openings over a section or chunk border counted, writes that leave the state as it was ignored. If cubes change in stored data without a block-state change, `dig()` marks the area itself. One method marks areas for digging, filling and repairs.
- **The 4 px of extra headroom over a slope's step** goes into the termite plans; those cubes give normal soil. Small clipping and foot drift go on the polish list, the steep slope first.
- **Two loaded ants meeting:** the one with the shortest safe way back backs up, the stable id settles ties; one carrying a wounded nestmate goes before food or soil.
- **Order:** 1 this film; 2 the owner's approval; 3 the legs-in walk and stance changes; 4 the bundle; 5 shared cube storage, digging and clearance; 6 a joint review before `Nest.java` or `DigGoal.java` change. Astra keeps the termite side, chamber expansion, the Cathedral and combat contact.

**The film** (`python tools/tunnel_walks.py OUT film rescue A B`): an 18 mm Matabele carries a 15 mm one that lost a lower leg. She slows before the bend, stops, lowers her a little, opens and closes her jaws for a better hold while stroking her, leads her round slowly, and lowers her in the chamber.

**What the game does now** (`positionRider`, worked out offline): the wounded one sits inside the rescuer; about 1,090 of her 5,880 surface points lie within a quarter pixel of the rescuer's surface (18 on 15 mm; 840 for 15 on 15).

**The hold proposed:** by the waist in the jaws, in front, head the way they go, on her back, gaster curled over her, legs folded round it. Real: the folded "pupal pose" on being touched (Frank et al. 2017), and that untucked legs make her get dropped (Frank et al. 2018). Picks: on her back, the waist, head first.

| Checked offline, px | Result |
|---|---|
| Tunnel and bend, the whole film | the wounded one never in a wall; 0.15 into the floor at the lowest, when lowered on purpose; legs of the rescuer 0.09 |
| Between her and the rescuer's chest, waist and legs | 0.14 at the closest, in the bend |
| Rescuer's feet off their spots | 0.13 |
| The usual slope | wounded one 0.22 in the soil, legs 0.26 |
| **Straight shaft** | **not solved: up to 0.94 in the soil, feet 0.94 off their spots** |

(Solved in the sixth round, below.) A straight shaft is too tight for this hold as it is. Two ways: a rescuer prefers the sloped way where there is one, or the shaft's ends get the same extra headroom as a slope's steps. Not checked: the steep slope, a rescuer of the same size in the tunnel, two rescuers meeting, any of it in the running game.

## Sixth round: the shaft solved, route costs, "Still With Me?"

**Agreed.** Both: a rescuer prefers a slope, and shaft ends get more room. Termite nests may stay hard to walk for invaders. The shaft no longer holds up the legs-in walk.

**The shaft, 8 by 8 px, measured offline by part** (rescuer 18 and 15 mm, wounded one 15 mm):

| | Up | Down |
|---|---|---|
| Middle, wounded one in the soil | 0.00 | 0.00 |
| Foot, with the cut | 0.00 (18 mm), 0.32 (15 mm) | 0.00, 0.21 |
| Head, with the cut | 0.00, 0.00 | 0.00, 0.31 |
| Rescuer: body, legs in the soil; feet off their spots | 0.19, 0.09; 0.36 | 0.23, 0.26; 0.28 |

- **The middle was never the trouble.** One cube at each end is not enough at the head. The cut that works, 16 cubes (a quarter of a block) for a shaft 2 cubes wide:
  - foot: the inside corner, 1 cube (2 with the width);
  - head: the ceiling one cube higher over 16 px, the shaft's 8 and the tunnel's first 8 (8 cubes); the shaft's far wall one cube back over 12 px, from one cube under the upper floor to the tunnel's ceiling (6 cubes).
- **Three things of the pose matter as much as the room:** the wounded one turns with the rescuer's neck (before, she was held in line with the chest, a fault of the film tool); going up she is held 10 degrees high till past the edge; going down her rescuer bows 20 degrees at most. Without the higher ceiling, going up: 2.38 px in the soil.
- **Checks must step finely.** At an edge the body swings over in about a third of a second; samples 0.2 s apart missed a cut of 1.7 px. `check` now steps 0.06 s. The earlier films were measured again: the same within 0.1 px, but for the shaft with termites, where a foot slips 0.52 at the foot of the shaft (0.13 was written).
- For the polish list: the swing over the edge looks quick; 0.41 px of a leg on the usual slope.

**Route costs, read in the code:**
- `AbstractAntEntity.walkHabits()` is the place for "slope before shaft": the legs ask it once for every new walk, so raid hops, `RescueGoal`'s walk to the hurt room and every other walk get it with no goal changed. It must still be joined with the chimney-mouth habit there (`StepCosts.and`).
- **"Does not fit" must not go there.** `AntNavigator` drops the habits and searches again when no route keeps to them, so a forbidden passage would be walked after all. That rule belongs with the clearance check (`fits`, `joined`), which is never dropped.
- A raider walks home in hops along the raid's trail (`MatabeleRaidGoal.walkToward`, `column.hopAlong`). The costs choose the way within a hop, not the trail. In the open that is enough; inside the nest the last walk to the hurt room is one search, where it counts.
- Load picked up in the middle of a walk: the habit is asked at the walk's start, so picking her up must start a new walk (`RescueGoal` does; to check for the column).

**"Still With Me?"** (`film still`): she lays her sister down, lets go, steps back, walks round to her head, bends and touches it with her feelers, waits; the wounded one lifts her head a little and one feeler to meet hers; two more touches, and she goes. She carries her head first, so she has to walk round to reach her head: 4 s of the 14. The feelers come within 0.06 px of her head; no foot more than 0.35 off its spot. The answer and its timing are invented; that nestmates touch the wounded with their feelers is real (Frank et al. 2017, 2018).
- In the game: a colony doing this for every rescue would hold a rescuer about 9 s longer; a pick to make: always, or only when nothing presses.

## Correction: the foot of the usual slope

The slope film left out the 4 pixels of soil under the first step (found by the fit-rules session), so the usual slope's numbers in the tables above were too good. With the soil back a body went 0.67 into the step (written above: 0.35), a load 0.64 (0.26), legs 0.44 (0.26), and the wounded one 0.40 (0.22).

No wider cut is needed: she only has to start leaning 7 pixels before the first step instead of 5. Then body 0.13, legs 0.28, load 0.03, feet 0.44 off their spots at most. At 9 pixels nothing touches, but her feet slip 1.3 to 1.5. With the wounded one in her jaws the same: 0.00 for her, 0.13 for a body. The steep slope keeps its 5 pixels (feet 0.65 off, 1.84 with 7); with the soil back it is body 0, legs 0.27, load 0.05. The builder of the slopes in the game takes these over.
