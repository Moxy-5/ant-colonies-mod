Round 18, reader 1: the acacias (tree shapes, trunk rings, limb blocks). Read in full: all of `tree/acacia`, the Acacia* and wood/litter blocks, `AcaciaBlocks`, `AcaciaLimbModel`, `AcaciaTrunkCutModel`, `TrunkLook` (list at the end). S = `savanna/src/main/java/com/antcolonies/savanna`, R = `savanna/src/main/resources/data`.

### 1 (B, proven): chopping an umbrella thorn or camel thorn gives nothing at all, and an axe is no faster than a hand
**In play:** A player in survival cuts a savanna acacia and gets no log, no stick, no seedling, from living or dead wood, limbs or leaves. New land grows only these acacias, so the camel thorn wood set (planks, doors, signs and so on) cannot be made from a tree, and the savanna's plain Minecraft trees are switched off too (`no_vanilla_savanna_trees.json`).
**Where:** `S/registry/AcaciaBlocks.java:51-66`; `R/antcolonies/loot_table/blocks/` (no file for any `*_trunk`, `*_dead_trunk`, `*_limb`, `*_canopy`, `*_root`, `umbrella_thorn_leaves_rim`); `R/minecraft/tags/block/mineable/axe.json`.
**Proof:** None of these blocks sets another loot table or overrides `getDrops` (`GrownLimbBlock` and `LeadwoodLimbBlock` do, `AcaciaLimbBlock` and `AcaciaTrunkBlock` do not), there is no loot modifier in the data and no event hands out drops. Vanilla `BlockBehaviour.getDrops:301-309` asks for the table, and `ReloadableServerRegistries:145-151` answers a missing one with the empty table. New land's kinds: `GiantTreeStructure.java:53`. The old blocks that do drop (`camel_thorn_log`, `camel_thorn_leaves` with its seedling) are no longer grown. The axe tag lists the river trees' and leadwood's limbs, not the acacias' blocks. The plan put it off, "Left for later steps: ... items and drops" (`docs/plans/acacia-remake.md:77`), and no later step did it; it is in neither bug list.
**Fix:** Loot tables: trunk gives the kind's own log, dead trunk a bleached log, limbs a log or sticks by their cubes (`CubeWoodBlock.woodOrSticks` is ready), leaves what `camel_thorn_leaves` and `umbrella_thorn_leaves` give; add the wood blocks to `mineable/axe`. It changes play: these trees give wood.

### 2 (B, the route reading proven, how often it is seen likely): animals plan their routes straight through trees made of cubes
**In play:** An animal heading for something behind a shepherd's tree, corkwood, rock fig, river tree, dead leadwood (standing or lying) or a very young acacia walks into the trunk and pushes against it until its route times out, then may do it again.
**Where:** `S/block/CubeWoodBlock.java:28-69` (no `isPathfindable`), used by `GrownLimbBlock`, `LeadwoodLimbBlock`, `AcaciaLimbBlock`.
**Proof:** Vanilla `WalkNodeEvaluator.getPathTypeFromState:541-546` calls a block a wall only if `isPathfindable(LAND)` is false. The default (`BlockBehaviour.isPathfindable:160-163`) asks for the collision shape in an empty world, where there is no block entity, so `CubeWoodBlock.getShape:52` answers its small `FALLBACK` box: "not a full block", so OPEN, even for a block whose 64 cubes are all there. On the ground it then reads WALKABLE (`getPathTypeStatic:452-461`), and nothing checks the real shape for an OPEN or WALKABLE square (`findAcceptedNode:239` only for doors and fences). The mod's own route finder `TrueFloors.floor:59-65` looks only at pieces lower than a block, so a trunk passes there too. These trees are cubes down to the ground (`GrownLimbBlock.java:15-18`). `HollowLogBlock:83`, `BoulderBlock:101` and others do override it for this reason.
**Fix:** In `CubeWoodBlock`: `isPathfindable` returns false (the state cannot know its cubes). Routes then go round, also round a block with only a thin twig in it. No change to looks. A leaf rim (`umbrella_thorn_leaves_rim`) reads open the same way but hangs high, so it does not matter.

### 3 (B, proven): a very young acacia chopped at its stem leaves its little crown hanging in the air
**In play:** The player cuts the thin stem of a young acacia. The crown stays floating, for up to about 4 game days, and then the tree grows a new trunk through the gap as if nothing had happened. (The tree book means a little tree cut through to go at once: "a little tree: what is left of it goes".)
**Where:** `S/tree/Forest.java:1569-1609` (`cutThrough`); `S/tree/acacia/AcaciaPlacer.java:216-241`; `S/tree/acacia/AcaciaTree.java:248`.
**Proof:** `cutThrough` counts only blocks at the foot that hold the tree up (`now.holds()[i]`, line 1583) and answers `foot > 0 && ...`. `AcaciaPlacer.shape` sets `holds` only on whole trunk blocks (line 218); limb blocks get false (line 240). Up to age 0.20 there are no whole trunk blocks (`blockTrunkTopT = age <= 0.20 ? 0`), the stem is limb cubes. So `foot` is 0 and the answer is always "not cut". The other way down, `bringDownLoose` (`Forest.java:654`), is only for `fallsByBoughs()` kinds, which the acacias are not. `growing` leaves the hole while the stem block's state is unchanged (`TreePlacer.java:1373-1384`), and past 0.20 puts trunk in it (the old block was a limb, so the "a chop stays open" rule at 1390 does not apply). Ages 0.06 to 0.20 last about 4 days (`TreeLife.ageAt`), and roughly a third of new land's little trees stand in them (`GiantTreeStructure.java:134`).
**Fix:** In `cutThrough`, when a new acacia's shape has no holding block at its foot, count its limb blocks at y 0 instead. Changes play only as meant: the little tree goes when cut.

### 4 (C, proven): thorns, pods and wisps stay floating when the leaf over them is taken away
**In play:** The player breaks an acacia's outer leaves and the hanging thorns, pods or leaf wisps under them stay in the air.
**Where:** `S/block/AcaciaHangingBlock.java:16-33`.
**Proof:** The block has no `canSurvive` and no `updateShape`, so nothing removes it when its leaf goes. The rock fig's `HangingLeafBlock:27-36`, a subclass, has both. The tree book clears them only when the tree itself changes or goes.
**Fix:** The same two methods in `AcaciaHangingBlock`, accepting `AcaciaLeavesBlock` and `AcaciaLimbBlock` above. Leave out the check as the tree book places them, or make sure the leaf is put first (`AcaciaPlacer.shape` already adds leaves before hanging). Looks only.

## Checked and sound

- **Block entities:** both types list every block that makes them (`SavannaBlockEntities:33-44`). A trunk has one only while cut. Living to dead, charred and rot-marked keep it (`AcaciaTrunkBlock.onRemove`, and `LevelChunk.setBlockState:286-301` reuses it); any other block drops it.
- **Saved and sent:** cut sides, weathering, rings, cubes and the dead forest's seed are all saved, loaded and sent to players; a change resends them. A half-cut trunk comes back as it was.
- **New land:** cubes and laid rings go into the block entity of the chunk being made; `level == null` is guarded.
- **Pistons** cannot push trunk or limb blocks (`PistonBaseBlock` refuses blocks that can have a block entity). A blast goes through `onRemove` like a chop.
- **No recursion in cutting:** `woodGone` marks at most 6 neighbours, and the marking is trunk to trunk, so it does not start another. The search for lying wood is capped (600 blocks, 12 away) and asks `LandReady`. A hush always ends in a `finally`.
- **Unloaded land in a fall:** `fellNow` checks every chunk of the standing, shed and lying shapes first.
- **Caches:** skeletons, shapes, collision shapes and models are locked or synchronized, bounded or weak, and hold nothing of a world (keyed by seed, cubes or state), so nothing leaks into the next world.
- **Client models** read only the chunk builder's own copy of the world, and cope with a missing block entity.
- **Shape makers:** no loop without an end, no random bound of 0; branch, ring and line sums guard against dividing by 0.
- **Litter, twigs, leaf litter, rubbed log, hollow log:** placing, dropping (a thick carpet gives 2) and support are right.
- **The log full of "Tried to load a block entity"** for uncut trunks is known (BUGS 684), not reported again. `AcaciaGrove` is a test tool, not judged.

## Files read in full

`tree/acacia`: AcaciaGrove, AcaciaPlacer, AcaciaSkeleton, AcaciaTiles, AcaciaTree, JsMath, LimbCubes, LyingWood, TrunkCuts, TrunkRings. `block`: AcaciaDeadTrunkBlock, AcaciaHangingBlock, AcaciaLeavesBlock, AcaciaLimbBlock, AcaciaLimbBlockEntity, AcaciaRootBlock, AcaciaTrunkBlock, AcaciaTrunkBlockEntity, CubeWoodBlock, GrownLimbBlock, HangingLeafBlock, LitterBlock, LeafLitterBlock, TwigsBlock, RubbedLogBlock, HollowLogBlock. `registry/AcaciaBlocks`. `client`: AcaciaLimbModel, AcaciaTrunkCutModel, TrunkLook.
In part, to prove findings: `tree/Forest`, `tree/TreeFall`, `worldgen/TreePlacer`, `tree/TreeHoles`, `tree/TreeLife`, `tree/cube/CubeChop`, `tree/TreeFire`, the framework's `TrueFloors` and `LandReady`.
