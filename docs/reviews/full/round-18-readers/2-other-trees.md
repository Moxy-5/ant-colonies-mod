Read: the other trees and the holes in trunks (tree/cube, shepherd, mopane, steppe, river, leadwood, TreeHoles, their blocks and registries), and the parts of `Forest`, `TreePlacer`, `TreeFall`, `GiantTreePiece`, `DeadForestFeature` that drive them.

### 1 (A, proven): the first chop through a small tree's trunk shatters it instead of felling it, and a whole log appears out of nothing later
**In play:** after loading a world (before the next dawn), cut the one-block trunk of a mopane, shepherd's tree, corkwood, fig, river tree or a dead pole leadwood: a second later all its wood and leaves burst into items, no fall. At the next dawn, or at the next wood block chopped within 12 blocks, the tree that is gone creaks and a complete log is laid there: the wood twice.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/tree/Forest.java:651-656`, `822-825`, `829-853`, `1022-1052`
**Proof:** `brokenAt` marks the tree (674); `second` takes the mark off (651) and calls `update` → `bring`, which returns false at 823-825 because the shape is not in the 256-shape cache yet (`TreePlacer.placedSoon` 421-440 answers null the first time). The mark is not put back, so 654 is true and `bringDownLoose` runs with `t.placedShape()` (worked out at once): everything above the cut is no longer joined to the ground and is broken with drops (`CubeChop` 45-64, `MopaneChop` 37-52). The cut-through look is never made that second; the record still says "standing". At the next look `cutThrough` is true, `fellNow` → `topple` → `landed` → `TreePlacer.growing` puts the full lying shape into every open cell (1387, 1414). Not in the cache: always after a restart (`Forest.forgetAll` 192; an up-to-date tree asks for no shape until dawn, 652), with over 256 trees round the player, and always for a leadwood's first chop (`DeadForestFeature.wake`/`enter` make the shape past the cache). Tests miss it: they set `shapesAtOnce`.
**Fix:** in `second`, take the mark off only when `soon(...)` for the placed shape is ready (else leave it and look again next second). No change to how the game is meant to play.

### 2 (A, proven): build on the spot of a cleared new-land tree and the tree comes back as a ghost that falls on the house
**In play:** fell a tree the world made, clear log and stump, put any block that is not grass-like (floor, wall, chest, torch, flower, crop) exactly where its foot stood. After leaving and coming back (or a restart), at the next dawn a creak is heard and a whole log is laid through the yard or the rooms; soft blocks (glass, wool, torches) in its way are smashed and whoever stands there takes 15 hearts. Clear it and it happens again.
**Where:** `tree/Forest.java:153-159`, `166-169`, `440-453`; `tree/TreeFall.java:483-524`
**Proof:** once nothing of the log is left the record is removed (`lookForLog` 737). The chunk keeps its `GiantTreePiece` for good, so each load of it queues the tree again (`chunkLoaded` 447-449). `takeIn` leaves it out only if the foot is open or holds a fallen branch or litter (`gone`); any other block counts as "the tree still stands", so it is added LIVING (or dead) at full age. Next dawn `bring` → `cutThrough`: none of its wood is there → true → `fellNow` → `topple` → `landed` → `place`: `clearWhereItLies` breaks soft blocks, `growing` puts the log in all open cells, `crushUnder` deals 30. True for the cube trees and mopanes (`CubeChop.through`, `MopaneChop.through`) and for the giant acacias (1577-1602). (`LandReady` is `getChunkNow`, true for a chunk just loaded.)
**Fix:** in `takeIn`, for a found tree, ask that the block at its foot is the tree's own (`TreePlacer.same` with the foot block of its shape, a bee hollow or hole or burnt wood allowed) instead of "not gone". No change to play.

(To 2, the same path, likely: it needs no player for a rot-killed acacia. Its log crumbles stump last (`HeartRot.crumbleColumn` 325-365) and can leave a `PULP_HEAP` on the foot itself; that block is not replaceable and sinks away over up to about 16 days, while the record ends at once (`Forest` 1090). A chunk load in those days takes the whole tree back. The same fix covers it.)

### 3 (B, proven): a seedling planted where a felled tree stood never grows
**In play:** fell a tree, clear the stump and plant a seedling on that very spot (the natural thing to do) while any of its log still lies about, or before the log's daily look. It stays a seedling for good, bone meal does nothing, nothing says why. The same when a seedling is broken and another kind is planted on the spot before the next dawn.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/tree/Forest.java:461-475`, `712-738`, `1645-1649`; `block/TreeSeedlingBlock.java:31-52`
**Proof:** `addSeedling` goes through `add`, which gives back the record already on that foot and throws the new one away; the caller does not look. A felled tree's record (`fell`, FALLEN) lives until none of its log is left, looked at once a day, so for days or weeks. When it ends, the seedling block is in no book: the block has no growth of its own and nothing takes it in later. `boneMeal` passes over trees not living. Later, for a tree of new land, the seedling is a "not gone" block at the foot: finding 2's ghost falls there.
**Fix:** in `addSeedling` with `inWorld` true (the player has just put a seedling block there, so nothing else stands on that foot), `remove` a record already there before `add`. The old log then only lies there, without weathering away by itself; to keep that, the log would need its own key. Tell the user of that choice.

### 4 (B, proven): boughs chopped off before the tree falls are back on the fallen log, so their wood comes twice
**In play:** chop the boughs and the top of a shepherd's tree, corkwood, fig, river tree, mopane or leadwood first (they drop their wood), then cut the trunk: it falls without them, but the log that lands has every bough again, to be chopped a second time.
**Where:** `tree/Forest.java:1028-1050`; `worldgen/TreePlacer.java:1330-1418`
**Proof:** `fellNow` lays `TreePlacer.placed(..., FALLEN)`, worked out from the seed alone. In `growing` a cell of the new shape that is open is filled whatever became of the block it came from (only a cell with the same state in both shapes is passed over, 1359). Nothing carries over which boughs are gone. The drawn fall does leave them out (`docs/plans/dry-savanna.md`, "Shared code"), so the log and the fall do not agree. The trunk holds the tree up to 0.62 of its height (`CubeTree.HOLDS`), so everything over that can be taken first.
**Fix:** before `topple`, note which boughs of the standing shape are missing (`CubeChop.boughs` groups them) and drop those from the lying shape; for that the lying shape must know which bough a cell came from. If that is too much, a cheaper pick: when more than about a third of the standing wood is gone, let it break up (`bringDownLoose` and `die`, as over a cliff's edge). The cheaper one changes play a little: such a tree leaves no log.

### 5 (C, likely): an explosion in the dead forest does the same heavy search once for every block it breaks
**In play:** a creeper or TNT among the leadwoods can give a short stop of the game.
**Where:** `block/LeadwoodLimbBlock.java:38-44`; `worldgen/DeadForestFeature.java:282-311`
**Proof:** `onBlockExploded` calls `wake` for each blasted block; each call copies all block entities of up to 9 chunks (every leadwood block has one) and works out the shape of every tree within `FARTHEST` not yet in the book, past the shape cache. Trees woken by an earlier block are skipped, but the untouched neighbours are worked out anew each time. Read, not measured.
**Fix:** ask the shape through the cache (`TreePlacer.placed`), so a neighbour is worked out once. No change to play.

### 6 (C, likely): a small rock fig or waterberry at the edge of loaded land can load the next chunk while the game waits
**In play:** a rare short stop as a young fig grows at the edge of the loaded land.
**Where:** `tree/cube/RockRoots.java:41`, `65-79`; `tree/steppe/SteppeTreePlacer.java:124-126`; the check is `loaded(level, next.box(...))` in `Forest`
**Proof:** the roots look and are placed up to 4 to 5 blocks out from the trunk, but the check before growth only covers the tree's own box, which is narrower than that while it is small. `level.getBlockState` over an unloaded chunk loads it on the spot.
**Fix:** widen the checked box by `OUT + 1` sideways for kinds with rock roots. No change to play.

### 7 (C, likely): the roots of a felled fig or waterberry hang on the cliff for good
**In play:** the tree is gone, its roots still run down the rock with nothing over them.
**Where:** `tree/steppe/SteppeTreePlacer.java:124-126`; `tree/cube/RockRoots.java`; `Forest.fellNow`, `die`
**Proof:** the roots are put in beside the shape, not as part of it, and falling, dying and breaking up only go through the shape's cells. They can be chopped by hand; nothing else takes them away. May be fine as it is (a dead fig's roots do stay on rock).
**Fix:** none needed unless it bothers the user; else take the same root cells away in `die` and after the fall.

## Checked and sound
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

## Read in full
`tree/cube`: CubeTree, RockRoots, CubeChop, CubeKind, CubeBrush. `tree/shepherd`: ShepherdPlacer, ShepherdShape. `tree/mopane`: MopaneChop, MopanePlacer, MopaneShape. `tree/steppe`: FigRoots, SteppeTreePlacer, SteppeTreeShape. `tree/river`: RiverTreePlacer, RiverTreeShape. `tree/leadwood`: LeadwoodPlacer, LeadwoodShape. `tree/TreeHoles`, `block/hole/TreeHoleBlock`. `block`: WaterberryLeavesBlock, MopaneLeavesBlock, MopaneWoodBlock, LeadwoodLimbBlock, WillowDrapeBlock, RockSeedlingBlock, MistletoeBlock. `registry`: SteppeTreeBlocks, ShepherdBlocks, MopaneBlocks, LeadwoodBlocks, RiverTreeBlocks, TreeHoleBlocks.
Besides, off the list: AcaciaLeavesBlock, TreeLeavesBlock, HangingLeafBlock, AcaciaLimbBlock, AcaciaLimbBlockEntity, CubeWoodBlock, TreeSeedlingBlock, LimbCubes, DeadForestFeature; and only in part `Forest`, `TreeFall`, `TreePlacer`, `GiantTreePiece`, `HeartRot`, `MopaneGroves`, `RiverGroves`. Nothing was built or run.
