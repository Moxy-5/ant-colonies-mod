# From the walking scout, for the cube block and the fit rules

The plan: `docs/plans/half-tunnels-walking.md` on `claude/walking-scout-4608f5`.

**Fit rules** (tried on commit 32877f81a, `T.java` here):
- `joined` with a body over 4 px both ways (tried 5 x 5 px) says no on `slope` and `steepSlope` at every floor, and yes in `shaft` at floors 0 to 2. The films show a loaded one does pass the slopes. If a carrier is asked this way she may only use shafts.
- A body up to 4 px passes a 4 px hole by `joined`. The films were all measured in 8 px; for walking the plan wants free places of 2x2x2 cubes, counted over block borders. Proposed as a class `Spots` in the same package. `W.java` here shows it, run on every shape: 64 of 64 connected.

**Cube block**: if its shape depends on stored cubes (`dynamicShape`), it needs `forceSolidOn()`, or flowing water washes it away (`BlockBehaviour.calculateSolid`, `FlowingFluid.canHoldFluid`, NeoForge 21.1.256). `dig()` must call the same "ground changed" mark as the chunk hook when no block state changes.

`T.java` and `W.java` need the `cubes` package and a small stand-in for `net.minecraft.core.Direction` to run without the game.
