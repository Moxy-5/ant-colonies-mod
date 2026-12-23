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
- Hearing every change: `BlockEvent.NeighborNotifyEvent` (already used in `SavannaEvents` for the chimney) is not sent when a block is set without telling its neighbours, so it cannot be the only ear. Safest: one hook where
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
