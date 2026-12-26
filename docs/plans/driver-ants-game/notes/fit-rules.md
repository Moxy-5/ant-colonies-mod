# fit-rules: how to use the cube rules (branch claude/fit-rules-3ab1eb, framework package com.antcolonies.cubes)
**Give them the ground:** `CubeGround ground = (x, y, z) -> ...`: the block's 64 cubes, set bit = soil. Air 0, any other whole block -1, not loaded -1 (and never load a chunk). Coordinates are plain block coordinates; borders of sections and chunks are nothing special.

**For the walking code**
- `CubeRules.openings(ground, x, y, z, side)`: each separate hole through a side. Make these the nodes, not "the side": two holes in one side are two ways.
- `CubeRules.joined(ground, a, b, width, height)`: can the body go from the one to the other. For bodies up to 4 px each way (all drawn-in ants) answers chain: A-B and B-C means A-C. Ask with the width she has with her legs drawn in. For wider bodies ask only the two ends, and not every tick (15 to 60 times slower).
- Both are hard noes. Put them where a neighbour is refused, NOT in `walkHabits` / `StepCosts`: `AntNavigator` drops those and searches again.
- They do not ask for a foothold, nor for the body's length.
**For the digging code**
- `reachable(ground, x, y, z, from, stand)`: the cubes she can bite from where she stands. `CubeShape` = the cubes of a job; `shape.cubesAt(dx, dy, dz)` for one block; `shapeDone(ground, x, y, z, shape)`.
- Standing inside the block she digs: `reachableInside(ground, x, y, z, stand)`.
- Stone and blocks that are not loaded are "full of cubes" too: check first that the block is soil she may dig.
- The cubes to bite next = `reachable & shape's cubes in that block`.
- A piece's `floor` is 0 to 3 cubes of soil under it. Slope: next piece at floor + 2 a block; steep and shaft: + 4 a block (a whole block higher, same floor).
- A shaft's upper ceiling reaches 4 px into the NEXT block on the head side; a way with floor 2 or 3 reaches into the block above. So a shape can touch 2 or more blocks: always go through all of `shape.blocks()`.
**Room to put something down** is `roomToPutDown`: another question, never use it for walking or the other way round.

**A measured number to correct (found by the bug hunt, run again by me, 0.06 s steps):** in the film of the slope, `stairs()` in `tools/tunnel_walks.py` digs the lower tunnel 4 px too far (to z 20, the first step begins at 24), so the soil under the first step was missing from the check. With that soil there, deepest in the soil in px, filmed / real:
| | body | legs | load |
|---|---|---|---|
| usual slope, ten termites | 0.29 / 0.49 | 0.41 / 0.48 | 0.29 / 0.66 |
| usual slope, wounded nestmate | 0.00 / 0.48 | 0.36 / 0.39 | 0.00 / 0.02 |
All at the foot of the slope. Fixes for whoever has the film tool: `(0, 8, 4, 12, 24, 72)` as the first free box. The slope shape in the code has the step whole, as it should; whether its foot gets a wider cut like the shaft's is open.
