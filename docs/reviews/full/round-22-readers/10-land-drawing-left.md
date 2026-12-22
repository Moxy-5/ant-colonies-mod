# Round 22, reader 10: the land and drawing code earlier readers had not reached

Read whole. `S/worldgen`: OxbowFeature, OxbowSites, RiverBankFeature, RiverBends, RiverMudFeature, RiverPlantsFeature, RiverAlgaeFeature, RiverSites, PanFeature, PanSites, GroundHeights, SiteBiomes, SavannaRegion, HighlandCaveStructure, DriedPan, KopjeStructure, KopjePiece, RaisinBushFeature, NestSites; `S/worldgen/kopje`: KopjeShape, KopjePlacer, Kopjes; `S/block/bush`: PlantGuardBlock, GuardedPlant; `S/tree/river/RiverTreeShape`, `S/tree/cube/CubeBrush`; `S/client`: CrocodileModel, CrocodileRenderer, CrocodileRollClient, HippoModel, HippoRenderer, OtterModel, OtterRenderer, MonitorModel, MonitorRenderer, BullfrogRenderer, BullSharkRenderer, CatfishRenderer, DistichodusRenderer, TilapiaRenderer, BarbRenderer, FlySwarm, FlyCloudRenderer, RemainsRenderer.

Read in part: `S/worldgen`: GiantTreePiece (to where its eagles are laid), GiantTreeStructure (from about line 60), CrocodileNestFeature (from line 40), WoodlandPlantFeature (first half); `S/tree`: TreePlacer (about 225-400, 560-760, 1000-1240), Forest (the waiting list, `gone`, `cutThrough`, the dawn look), `S/tree/cube/CubeTree`; `S/block/ReedBlock`, `S/block/HippoGrassBlock`; the step each placed feature runs in; `assets/antcolonies/trees/river_trees.json` (checked by a script).

Most of these had in fact been read once by rounds 17 to 21, so this was a second, fresh read.

### 1 (C, likely): very rarely part of a tree's crown floats beside a pan or an oxbow lake with no trunk under it
**In play:** flying or walking into new woodland, the player finds a slice of a big tree's crown, cut straight along a chunk's edge, hanging in the air beside a pan. By my rough estimate (not measured) it is about one pan in a hundred or more in wooded land.
**Where:** `S/worldgen/PanFeature.java:267-283`, `S/worldgen/OxbowFeature.java:307-316`, `S/worldgen/GiantTreePiece.java:214-240` and `:270-272`.
**Proof:** a pan keeps 3 blocks off every planned tree's foot (`TREE_CLEAR`, `OxbowFeature.java:65`), but asks this only for its water, shore and trampled ring (`PanFeature.java:198`, `:367`). The last band, the land past the ring, is cut with no such question (`:267-283`). Its height right past the ring is the water's level plus 1 (`:277`), and ground up to 5 blocks over the water is cut (`:278`, `UNEVEN` is 3), so ground 3 or more over the water loses 2 blocks or more. The oxbow's outer band does the same (`OxbowFeature.java:307-316`: ground 3 over goes down to 1 over). Pans and oxbows are laid before trees (step `lakes`, then `surface_structures`). When the tree comes, `cutAway` finds two blocks of air under one trunk column, where the land's own height says there is ground, and leaves out the whole tree (`GiantTreePiece.java:234-236`). But each chunk asks this for itself, when it is made. A neighbour chunk made before the pan saw the ground whole and has already put in its share of the crown.
**Tried to refute:** a cut of only 1 block is harmless (`cutAway` wants two blocks of air, and the trunk fills down). The pan's look at what stands over the ground does not help: the trunk is not there yet. The neighbour also put the tree on the waiting list for the tree book, so the "trunk cut through" look at dawn (`Forest.java:912`) probably brings the leftover crown down. I read that path but did not prove it for this case, so the slice may last only until the next dawn. Not the same as R8-4 (holes cut in crowns whose trunk stands).
**Fix:** in both outer bands skip a column where `keepout.at(x, z)` is true, as the inner bands do. No change to how the game plays; the slope past the ring keeps a small step round such a tree.

## Sound
- R21-49's mend (the river's low strip kept off an oxbow) is right and whole; the water of pans and oxbows is held on all sides, and both stay inside the 3 by 3 chunks they may touch.
- River mud, algae, reeds and hippo grass stay in their own chunk. GroundHeights and SiteBiomes: their stores are safe between threads, bounded, and apart for each world.
- The dried pan's bones and prints, the kopjes' pools and the caverns come out the same whichever chunk is made first.
- The highland rivers' five trees (nobody had checked their boughs): the lines of `river_trees.json` laid as the game lays them, every form, 25 random turns each, the two grown forms at 6 sizes and 8 turns: every tree is one piece, wood joined face to face, so no bough drops at the first chop. (A copy of the sums in a script, not the game's own code.)
- Drawing: the crocodile, hippo, otter, monitor, bullfrog and fish put back the marks of the bones they share; a fish in a catfish's, shark's or otter's mouth is drawn once, at its own size; FlySwarm lets go of a fly whose frog is gone; the remains draw on bones of their own.
- R8-5 (the bank's look depends on which chunk was made first, because reeds and mats hide the water) is still there exactly as written, at `S/worldgen/RiverBankFeature.java:290-305`. It is on the open list, so not counted here.

## Not reached
- Another mod's biomes beside a rocky steppe, and single-biome worlds: not worked through.
- What happens to finding 1's leftover crown at dawn, and how often it happens: reasoned, not measured.
- The first part of CrocodileNestFeature and GiantTreeStructure, the second half of WoodlandPlantFeature, the eagle part of GiantTreePiece and most of TreePlacer were not read this round.
- How drawing goes with shader mods was not looked up (round 4 already notes that the flies' wings would beat wrong with them).
