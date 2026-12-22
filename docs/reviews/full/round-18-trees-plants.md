# Round 18: the trees, plants and new blocks (reading round, 2026-12-21)

**What was read (about 16,500 lines):** the acacias with their cut-able trunks and limb blocks; the shepherd's trees,
mopanes, steppe and river trees, leadwoods and the holes in trunks; the small plants, bushes, lilies, bones and other new
blocks. The parts of the tree book (`tree/Forest`, read in round 7) that drive them were read again where they changed.

**How it was read.** Opus readers side by side, each with its own files, read-only, every line; the brief they shared asked
for crashes, freezes, unloaded land, things lost on save, numbers that run away, animals stuck or unable to breed, server
code touching the screen's classes, and cost per tick. Vanilla facts were read in the NeoForge 21.1.256 sources. **The lead
(Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced them** (each
walked line by line where it says proven; nothing was run unless it says so).

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

15 findings: 3 A, 5 B, 7 C. The readers' own files: `round-18-readers/`.

## Grade A

### R18-1 (A, proven, checked): chopping an umbrella thorn or camel thorn gives nothing at all, and an axe is no faster than a hand

**Status (2026-12-21): fixed (the user said yes; test `aNewAcaciaGivesWoodWhenChopped`):** a trunk block gives a log of its kind, a dead one a bleached log, a burnt one a charred log; a bough gives a log where at least a third of the block is wood, else sticks, a root step a stick; the leaves give what the older acacia leaves give (shears: leaves; by hand now and then a seedling or a stick). An axe cuts the wood faster, a hoe the leaves.

**Call made (2026-12-21):** yes, give wood.

**In play (2026-12-21):** A. A player in survival cuts a savanna acacia and gets no log, no stick, no seedling, from living or dead wood, limbs or leaves. New land grows only these acacias, so the camel thorn wood set (planks, doors, signs and so on) cannot be made from a tree, and the savanna's plain Minecraft trees are switched off too (`no_vanilla_savanna_trees.json`).

**Where:** `S/registry/AcaciaBlocks.java:51-66`; `R/antcolonies/loot_table/blocks/` (no file for any `*_trunk`, `*_dead_trunk`, `*_limb`, `*_canopy`, `*_root`, `umbrella_thorn_leaves_rim`); `R/minecraft/tags/block/mineable/axe.json`.

**Proof:** None of these blocks sets another loot table or overrides `getDrops` (`GrownLimbBlock` and `LeadwoodLimbBlock` do, `AcaciaLimbBlock` and `AcaciaTrunkBlock` do not), there is no loot modifier in the data and no event hands out drops. Vanilla `BlockBehaviour.getDrops:301-309` asks for the table, and `ReloadableServerRegistries:145-151` answers a missing one with the empty table. New land's kinds: `GiantTreeStructure.java:53`. The old blocks that do drop (`camel_thorn_log`, `camel_thorn_leaves` with its seedling) are no longer grown. The axe tag lists the river trees' and leadwood's limbs, not the acacias' blocks. The plan put it off, "Left for later steps: ... items and drops" (`docs/plans/acacia-remake.md:77`), and no later step did it; it is in neither bug list.

**Fix:** Loot tables: trunk gives the kind's own log, dead trunk a bleached log, limbs a log or sticks by their cubes (`CubeWoodBlock.woodOrSticks` is ready), leaves what `camel_thorn_leaves` and `umbrella_thorn_leaves` give; add the wood blocks to `mineable/axe`. It changes play: these trees give wood.

**Lead's check:** raised from B: in survival the savanna's own trees give no wood at all. No loot table for any of the new acacias' blocks, nothing in code hands out drops. The plan left it for a later step that never came.

### R18-2 (A, proven, checked): the first chop through a small tree's trunk shatters it instead of felling it, and a whole log appears out of nothing later

**Status (2026-12-21): fixed (9e068aebb; test `aShepherdsTreeCutBeforeItsShapeIsReadyFallsWhole`): the look at a cut tree waits until its shape is worked out, then it falls whole.**

**In play (2026-12-21):** A. after loading a world (before the next dawn), cut the one-block trunk of a mopane, shepherd's tree, corkwood, fig, river tree or a dead pole leadwood: a second later all its wood and leaves burst into items, no fall. At the next dawn, or at the next wood block chopped within 12 blocks, the tree that is gone creaks and a complete log is laid there: the wood twice.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/tree/Forest.java:651-656`, `822-825`, `829-853`, `1022-1052`

**Proof:** `brokenAt` marks the tree (674); `second` takes the mark off (651) and calls `update` → `bring`, which returns false at 823-825 because the shape is not in the 256-shape cache yet (`TreePlacer.placedSoon` 421-440 answers null the first time). The mark is not put back, so 654 is true and `bringDownLoose` runs with `t.placedShape()` (worked out at once): everything above the cut is no longer joined to the ground and is broken with drops (`CubeChop` 45-64, `MopaneChop` 37-52). The cut-through look is never made that second; the record still says "standing". At the next look `cutThrough` is true, `fellNow` → `topple` → `landed` → `TreePlacer.growing` puts the full lying shape into every open cell (1387, 1414). Not in the cache: always after a restart (`Forest.forgetAll` 192; an up-to-date tree asks for no shape until dawn, 652), with over 256 trees round the player, and always for a leadwood's first chop (`DeadForestFeature.wake`/`enter` make the shape past the cache). Tests miss it: they set `shapesAtOnce`.

**Fix:** in `second`, take the mark off only when `soon(...)` for the placed shape is ready (else leave it and look again next second). No change to how the game is meant to play.

### R18-3 (A, proven, checked): build on the spot of a cleared new-land tree and the tree comes back as a ghost that falls on the house

**Status (2026-12-21): fixed (9374a9da0; checks added to `missedDaysCountBranchesOnceNewLandTreesAreKeptAndMoundsStopAFall`): a tree comes back into the book from its chunk's record only when tree's wood, a seedling, a bee hollow or a tree hole stands at its foot. Left: a player's own log of the same kind set on the very spot still counts as the tree. Checked over about 6,000 worked-out trees of all 13 kinds: every foot the old rule kept, the new one keeps.**

**In play (2026-12-21):** A. fell a tree the world made, clear log and stump, put any block that is not grass-like (floor, wall, chest, torch, flower, crop) exactly where its foot stood. After leaving and coming back (or a restart), at the next dawn a creak is heard and a whole log is laid through the yard or the rooms; soft blocks (glass, wool, torches) in its way are smashed and whoever stands there takes 15 hearts. Clear it and it happens again.

**Where:** `tree/Forest.java:153-159`, `166-169`, `440-453`; `tree/TreeFall.java:483-524`

**Proof:** once nothing of the log is left the record is removed (`lookForLog` 737). The chunk keeps its `GiantTreePiece` for good, so each load of it queues the tree again (`chunkLoaded` 447-449). `takeIn` leaves it out only if the foot is open or holds a fallen branch or litter (`gone`); any other block counts as "the tree still stands", so it is added LIVING (or dead) at full age. Next dawn `bring` → `cutThrough`: none of its wood is there → true → `fellNow` → `topple` → `landed` → `place`: `clearWhereItLies` breaks soft blocks, `growing` puts the log in all open cells, `crushUnder` deals 30. True for the cube trees and mopanes (`CubeChop.through`, `MopaneChop.through`) and for the giant acacias (1577-1602). (`LandReady` is `getChunkNow`, true for a chunk just loaded.)

**Fix:** in `takeIn`, for a found tree, ask that the block at its foot is the tree's own (`TreePlacer.same` with the foot block of its shape, a bee hollow or hole or burnt wood allowed) instead of "not gone". No change to play.

(To 2, the same path, likely: it needs no player for a rot-killed acacia. Its log crumbles stump last (`HeartRot.crumbleColumn` 325-365) and can leave a `PULP_HEAP` on the foot itself; that block is not replaceable and sinks away over up to about 16 days, while the record ends at once (`Forest` 1090). A chunk load in those days takes the whole tree back. The same fix covers it.)

## Grade B

### R18-4 (B, the route reading proven, how often it is seen likely): animals plan their routes straight through trees made of cubes

**Status (2026-12-21): fixed (8c0b81599; a check in `aShepherdsTreeCutThroughFallsAndABoughComesDownAlone`): wood of cubes is a wall to a route; a root no higher than half a block is still stepped over.**

**In play (2026-12-21):** B. An animal heading for something behind a shepherd's tree, corkwood, rock fig, river tree, dead leadwood (standing or lying) or a very young acacia walks into the trunk and pushes against it until its route times out, then may do it again.

**Where:** `S/block/CubeWoodBlock.java:28-69` (no `isPathfindable`), used by `GrownLimbBlock`, `LeadwoodLimbBlock`, `AcaciaLimbBlock`.

**Proof:** Vanilla `WalkNodeEvaluator.getPathTypeFromState:541-546` calls a block a wall only if `isPathfindable(LAND)` is false. The default (`BlockBehaviour.isPathfindable:160-163`) asks for the collision shape in an empty world, where there is no block entity, so `CubeWoodBlock.getShape:52` answers its small `FALLBACK` box: "not a full block", so OPEN, even for a block whose 64 cubes are all there. On the ground it then reads WALKABLE (`getPathTypeStatic:452-461`), and nothing checks the real shape for an OPEN or WALKABLE square (`findAcceptedNode:239` only for doors and fences). The mod's own route finder `TrueFloors.floor:59-65` looks only at pieces lower than a block, so a trunk passes there too. These trees are cubes down to the ground (`GrownLimbBlock.java:15-18`). `HollowLogBlock:83`, `BoulderBlock:101` and others do override it for this reason.

**Fix:** In `CubeWoodBlock`: `isPathfindable` returns false (the state cannot know its cubes). Routes then go round, also round a block with only a thin twig in it. No change to looks. A leaf rim (`umbrella_thorn_leaves_rim`) reads open the same way but hangs high, so it does not matter.

### R18-5 (B, proven): a very young acacia chopped at its stem leaves its little crown hanging in the air

**Status (2026-12-21): fixed (8c0b81599; checks in `boneMealGrowsLittleTreesButNotPastYoung`): its limb cubes on the ground are its foot, and with them cut the rest goes.**

**In play (2026-12-21):** B. The player cuts the thin stem of a young acacia. The crown stays floating, for up to about 4 game days, and then the tree grows a new trunk through the gap as if nothing had happened. (The tree book means a little tree cut through to go at once: "a little tree: what is left of it goes".)

**Where:** `S/tree/Forest.java:1569-1609` (`cutThrough`); `S/tree/acacia/AcaciaPlacer.java:216-241`; `S/tree/acacia/AcaciaTree.java:248`.

**Proof:** `cutThrough` counts only blocks at the foot that hold the tree up (`now.holds()[i]`, line 1583) and answers `foot > 0 && ...`. `AcaciaPlacer.shape` sets `holds` only on whole trunk blocks (line 218); limb blocks get false (line 240). Up to age 0.20 there are no whole trunk blocks (`blockTrunkTopT = age <= 0.20 ? 0`), the stem is limb cubes. So `foot` is 0 and the answer is always "not cut". The other way down, `bringDownLoose` (`Forest.java:654`), is only for `fallsByBoughs()` kinds, which the acacias are not. `growing` leaves the hole while the stem block's state is unchanged (`TreePlacer.java:1373-1384`), and past 0.20 puts trunk in it (the old block was a limb, so the "a chop stays open" rule at 1390 does not apply). Ages 0.06 to 0.20 last about 4 days (`TreeLife.ageAt`), and roughly a third of new land's little trees stand in them (`GiantTreeStructure.java:134`).

**Fix:** In `cutThrough`, when a new acacia's shape has no holding block at its foot, count its limb blocks at y 0 instead. Changes play only as meant: the little tree goes when cut.

### R18-6 (B, proven): a seedling planted where a felled tree stood never grows

**Status (2026-12-21): fixed (8c0b81599; a check in `boneMealGrowsLittleTreesButNotPastYoung`): the seedling takes the felled tree's place in the tree book.**

**Call made (2026-12-21):** "fix the medium bugs", said the user of these findings: the old log is forgotten the moment a seedling is planted on its spot, and what is left of it lies there till it is cleared.

**In play (2026-12-21):** B. fell a tree, clear the stump and plant a seedling on that very spot (the natural thing to do) while any of its log still lies about, or before the log's daily look. It stays a seedling for good, bone meal does nothing, nothing says why. The same when a seedling is broken and another kind is planted on the spot before the next dawn.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/tree/Forest.java:461-475`, `712-738`, `1645-1649`; `block/TreeSeedlingBlock.java:31-52`

**Proof:** `addSeedling` goes through `add`, which gives back the record already on that foot and throws the new one away; the caller does not look. A felled tree's record (`fell`, FALLEN) lives until none of its log is left, looked at once a day, so for days or weeks. When it ends, the seedling block is in no book: the block has no growth of its own and nothing takes it in later. `boneMeal` passes over trees not living. Later, for a tree of new land, the seedling is a "not gone" block at the foot: finding 2's ghost falls there.

**Fix:** in `addSeedling` with `inWorld` true (the player has just put a seedling block there, so nothing else stands on that foot), `remove` a record already there before `add`. The old log then only lies there, without weathering away by itself; to keep that, the log would need its own key. Tell the user of that choice.

### R18-7 (B, proven): boughs chopped off before the tree falls are back on the fallen log, so their wood comes twice

**Status (2026-12-21): fixed (8c0b81599; checks in the shepherd's tree's, leadwood's, steppe trees' and mopane's tests): the log is laid without the wood no longer on the tree.**

**In play (2026-12-21):** B. chop the boughs and the top of a shepherd's tree, corkwood, fig, river tree, mopane or leadwood first (they drop their wood), then cut the trunk: it falls without them, but the log that lands has every bough again, to be chopped a second time.

**Where:** `tree/Forest.java:1028-1050`; `worldgen/TreePlacer.java:1330-1418`

**Proof:** `fellNow` lays `TreePlacer.placed(..., FALLEN)`, worked out from the seed alone. In `growing` a cell of the new shape that is open is filled whatever became of the block it came from (only a cell with the same state in both shapes is passed over, 1359). Nothing carries over which boughs are gone. The drawn fall does leave them out (`docs/plans/dry-savanna.md`, "Shared code"), so the log and the fall do not agree. The trunk holds the tree up to 0.62 of its height (`CubeTree.HOLDS`), so everything over that can be taken first.

**Fix:** before `topple`, note which boughs of the standing shape are missing (`CubeChop.boughs` groups them) and drop those from the lying shape; for that the lying shape must know which bough a cell came from. If that is too much, a cheaper pick: when more than about a third of the standing wood is gone, let it break up (`bringDownLoose` and `die`, as over a cliff's edge). The cheaper one changes play a little: such a tree leaves no log.

### R18-8 (B, proven): The seeds of the flats' three plants put down a grown plant at once, and the creative list's grown plant puts down a sprout

**Status (2026-12-21): fixed (0bc27a3a1; checks in `aloesSansevieriaAndBerriesGrow`).**

**In play (2026-12-21):** B. a carrion starfish seed, a balloon milkweed seed or a samphire sprig stands there full grown the moment it is planted; the growing up is never seen. The samphire's sprigs double for nothing: plant one, pick it (1 back), break the young one left (1 more). The creative item that should set down a grown plant gives a tiny sprout.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/flats/FlatsPlantBlock.java:130`; `savanna/src/main/java/com/antcolonies/savanna/registry/SavannaItems.java:116-121`, `165-167`

**Proof:** line 130 plants a grown one if the item in hand is `asItem()`, else a sprout. `Block.asItem()` (vanilla `Block.java:520`) reads the block-to-item map, and every `BlockItem` writes itself there as it is registered (`NeoForgeRegistryCallbacks.ItemCallbacks.onAdd`, `BlockItem.registerBlocks:203`, a plain `put`: the last one wins). The seeds are `ItemNameBlockItem`s of the same block (166), which do not override that, and are registered after the block items (119-121 after 116-118, in order: `DeferredRegister` keeps a linked map). So `asItem()` is the seed. Doubling: a grown samphire starts at "sage", which is picked for a sprig and left "young" (`FlatsPlant.java:54-56`), and a broken young one gives a sprig (`FlatsPlantBlock.java:169`). No test plants these three (`SteppeFloraTests` 202 does the aloe and the sansevieria, which have one item each and are right).

**Fix:** ask for the seed instead: a grown one if the item is not `plant.seed()`, or if the plant's seed is its own block item (aloe, sansevieria). Changes play as it was meant: seeds grow from a sprout.

## Grade C

### R18-9 (C, proven): thorns, pods and wisps stay floating when the leaf over them is taken away

**Status (2026-12-21): fixed (34710c748): they go with their leaf.**

**In play (2026-12-21):** C. The player breaks an acacia's outer leaves and the hanging thorns, pods or leaf wisps under them stay in the air.

**Where:** `S/block/AcaciaHangingBlock.java:16-33`.

**Proof:** The block has no `canSurvive` and no `updateShape`, so nothing removes it when its leaf goes. The rock fig's `HangingLeafBlock:27-36`, a subclass, has both. The tree book clears them only when the tree itself changes or goes.

**Fix:** The same two methods in `AcaciaHangingBlock`, accepting `AcaciaLeavesBlock` and `AcaciaLimbBlock` above. Leave out the check as the tree book places them, or make sure the leaf is put first (`AcaciaPlacer.shape` already adds leaves before hanging). Looks only.

### R18-10 (C, likely): a small rock fig or waterberry at the edge of loaded land can load the next chunk while the game waits

**Status (2026-12-21): fixed (82a73fbd8): the look for loaded land is 5 blocks wider.**

**In play (2026-12-21):** C. a rare short stop as a young fig grows at the edge of the loaded land.

**Where:** `tree/cube/RockRoots.java:41`, `65-79`; `tree/steppe/SteppeTreePlacer.java:124-126`; the check is `loaded(level, next.box(...))` in `Forest`

**Proof:** the roots look and are placed up to 4 to 5 blocks out from the trunk, but the check before growth only covers the tree's own box, which is narrower than that while it is small. `level.getBlockState` over an unloaded chunk loads it on the spot.

**Fix:** widen the checked box by `OUT + 1` sideways for kinds with rock roots. No change to play.

### R18-11 (C, likely): the roots of a felled fig or waterberry hang on the cliff for good

**Status (2026-12-21): open: looked at again and left alone: a dead fig's roots do stay on rock.**

**In play (2026-12-21):** C. the tree is gone, its roots still run down the rock with nothing over them.

**Where:** `tree/steppe/SteppeTreePlacer.java:124-126`; `tree/cube/RockRoots.java`; `Forest.fellNow`, `die`

**Proof:** the roots are put in beside the shape, not as part of it, and falling, dying and breaking up only go through the shape's cells. They can be chopped by hand; nothing else takes them away. May be fine as it is (a dead fig's roots do stay on rock).

**Fix:** none needed unless it bothers the user; else take the same root cells away in `die` and after the fall.

### R18-12 (C, proven): Shears on the upper half of tall pink grass (and tall gold grass) give nothing

**Status (2026-12-21): fixed (34710c748): shears work on the upper half.**

**In play (2026-12-21):** C. cutting tall rose plume grass with shears gives the grass only when the lower block is hit. Hit at the plumes, the half in front of a standing player's eyes, the whole plant is gone and nothing drops.

**Where:** `savanna/src/main/resources/data/antcolonies/loot_table/blocks/tall_rose_plume_grass.json`, `tall_dry_grass.json` (both ask `half=lower`)

**Proof:** a player breaking the upper half drops that half's loot with the tool in hand (`DoublePlantBlock.playerWillDestroy:105`): `half=upper`, so nothing. The lower half then goes by the neighbour rule with no tool, so the shears condition fails. Vanilla's tall grass has a second pool for the upper half (`BlockLootSubProvider.createDoublePlantWithSeedDrops`).

**Fix:** drop the `half=lower` condition. The other half always goes without a tool, so it can never give a second one; creative drops nothing. No other change.

### R18-13 (C, proven): A rain plant dug up awake and planted again in the same spot can stay half awake for up to two days

**Status (2026-12-21): fixed (34710c748): it wakes on time.**

**In play (2026-12-21):** C. dig up a green resurrection bush (or a blooming fireball lily), set it back in the same block and pour water on it: it stays at its middle look, not green in a quarter of a minute, till the old plant's time is up.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/steppe/RainPlantBlock.java:140-146`, `149-156`

**Proof:** an awake plant has a scheduled tick 24000 to 48000 ticks ahead (143-144). Breaking the block does not take the tick away. Waking again asks for one 160 to 240 ticks ahead, but Minecraft keeps one tick per block and place and drops the new one (`LevelChunkTicks.schedule:60-64`, `ScheduledTick.UNIQUE_TICK_HASH`). The plant moves on only when the old tick comes.

**Fix:** keep random ticks on for the waking stage too, and let a random tick move a waking plant on; or clear the place's tick in `onRemove`. No change to play otherwise.

### R18-14 (C, proven; may be meant): A sprout or young plant broken by hand gives nothing, so a misplaced seed is lost

**Status (2026-12-21): fixed (34710c748): a young one gives its seed back.**

**In play (2026-12-21):** C. plant a river lily corm, an impala lily seed or any woodland seed or rhizome in the wrong spot and break it again: the item is gone. Every crop and sapling of Minecraft gives it back, and so do the mod's own horned melon, lotus, tsamma melon and flats plants.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/lily/LilyYoungBlock.java` (no `getDrops`); `registry/LilyBlocks.java:35,37,50,52`, `registry/WoodlandPlantBlocks.java:59,61,68,70` (`noLootTable`)

**Proof:** no loot table and no `getDrops` of its own means an empty list (`BlockBehaviour.getDrops`). Only the raisin bush's young is written down as breaking to nothing, and that one has no seed item. A flower burned back to a sprout loses its seed the same way.

**Fix:** `LilyYoungBlock.getDrops` gives one `grown().seedItem()`. Small change to play (a young plant can be moved).

### R18-15 (C, proven): In creative, the middle mouse button on a bush or lily gives nothing when it points at any block but its root

**Status (2026-12-21): fixed (34710c748): the middle button works on every part.**

**In play (2026-12-21):** C. pick-block on a woodland bush, black thorn, impala lily and the like does nothing from almost every side, though pointing at the plant outlines the whole of it.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/bush/PlantGuardBlock.java` (no `getCloneItemStack`)

**Proof:** a bush's root is wrapped by 17 guards, so the look meets a guard first; the guard answers with vanilla's `new ItemStack(this)` (`Block.java:447`), and a guard has no item. The roots answer with their seed (`WoodlandBushBlock.java:244` and others).

**Fix:** the guard passes the question to its plant's root state. No change to play in survival.

## Dropped after the lead's check

- Reader 2, 5: an explosion in the dead forest does the same heavy search once for every block it breaks. The same as R17's finding on explosions in the dead forest, kept there

## Found sound (no finding)

From `1-acacias.md`:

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

From `2-other-trees.md`:

- Chopping one block never searches the world: a chop only marks trees whose shape holds that place, and the work is over the tree's own cells.
- A player's own building of the same wood is not felled as a tree: only cells of a tree in the book count.
- Creative mode, a cancelled break, fire and explosions all go the same way to the tree book.
- Loops that pick a number for a wished form (`growing`) always end; the way of a root is bounded.
- Shape caches are bounded, synchronized and cleared when the server stops.
- Tree holes: a record goes with its block, both halves are paired, waiting records are few; the hole states are valid. (`TreeHoles.pending` can keep a few entries of land never seen again; harmless.)
- A tree caught falling by a save is laid down after the load. Grown shepherd's trees, figs and the like do not grow again and again; bone meal stops at the end of the young look.
- Leaves never decay, by design; drapes and mistletoe drop when what they hang on goes; berries ripen again only on leaves of the tree, not on leaves placed by hand.
- Drops: every limb and leaf kind has its drop, never null; crossing leadwood boughs each lose only their own cubes.
- The river trees' data is read from the mod's own file and works on a dedicated server; no client class in shared code.
- Groves of mopanes and river trees keep their spacing, and the search for the better of two spots always ends.

From `3-plants.md`:

- Plants of several blocks (root and guards): broken at the root or at a guard, in survival and creative, pushed by a piston, flooded, blown up, burned or resprouting: all blocks go, the drops come once. The root is already air when its guards ask, so there is no loop and no doubling.
- Every shape file: all sizes, forms and stages are there, every guard lies within the block state's range (no crash on placing), the flame lily's climbing form has room beside its bush.
- Every block state of the 81 blocks checked has one variant and its model (the only gaps are sprout and young states of a form that is never set), every block has its loot table or its own drops, and a name.
- Rain does fall on the rocky steppe and the red thornveld: the biome files say no, but `savanna_rain` (`RainModifier`) turns it on for every savanna land. So the resurrection bush, the fireball lily and the truffles do wake and swell. (`steppe_river` is left out: already in `round-17-readers/3-drylands.md`, finding 1.)
- The lotus: opens and shuts by the day clock within a minute after `/time set`; one laid in new land in flower gets its first look scheduled; it goes, with its rhizome, when the water under its root goes.
- Seasons: the shared source always answers "rains", so nothing rests for ever.
- Growth: only into air or what gives way, never into blocks a player set; nothing here spreads or seeds itself; random ticks only read blocks up to 4 away, so no far land is loaded. Bone meal on the two grasses that take it stops when grown.
- Bushes that hide insects store no insect: the roost is only a place, so none can be lost or doubled by breaking the bush.
- The buffalo's ribs, front and rear, are two separate blocks with their own drops: one left alone is meant.
- Desert rose with Silk Touch keeps its size; the salt lick's drops follow its wear.
