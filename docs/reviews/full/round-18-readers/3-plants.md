Read: the small plants, bushes, lilies and other new blocks (`block/plant`, `block/lily`, `block/bush`, `block/steppe`, `block/flats`, `block/thornveld`, `block/bone`, the pink and wine grasses, `SwayingPlant`) and their seven registries, with their block states, models, loot tables, names and shape files checked by a script.

### 1 (B, proven): The seeds of the flats' three plants put down a grown plant at once, and the creative list's grown plant puts down a sprout
**In play:** a carrion starfish seed, a balloon milkweed seed or a samphire sprig stands there full grown the moment it is planted; the growing up is never seen. The samphire's sprigs double for nothing: plant one, pick it (1 back), break the young one left (1 more). The creative item that should set down a grown plant gives a tiny sprout.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/flats/FlatsPlantBlock.java:130`; `savanna/src/main/java/com/antcolonies/savanna/registry/SavannaItems.java:116-121`, `165-167`
**Proof:** line 130 plants a grown one if the item in hand is `asItem()`, else a sprout. `Block.asItem()` (vanilla `Block.java:520`) reads the block-to-item map, and every `BlockItem` writes itself there as it is registered (`NeoForgeRegistryCallbacks.ItemCallbacks.onAdd`, `BlockItem.registerBlocks:203`, a plain `put`: the last one wins). The seeds are `ItemNameBlockItem`s of the same block (166), which do not override that, and are registered after the block items (119-121 after 116-118, in order: `DeferredRegister` keeps a linked map). So `asItem()` is the seed. Doubling: a grown samphire starts at "sage", which is picked for a sprig and left "young" (`FlatsPlant.java:54-56`), and a broken young one gives a sprig (`FlatsPlantBlock.java:169`). No test plants these three (`SteppeFloraTests` 202 does the aloe and the sansevieria, which have one item each and are right).
**Fix:** ask for the seed instead: a grown one if the item is not `plant.seed()`, or if the plant's seed is its own block item (aloe, sansevieria). Changes play as it was meant: seeds grow from a sprout.

### 2 (C, proven): Shears on the upper half of tall pink grass (and tall gold grass) give nothing
**In play:** cutting tall rose plume grass with shears gives the grass only when the lower block is hit. Hit at the plumes, the half in front of a standing player's eyes, the whole plant is gone and nothing drops.
**Where:** `savanna/src/main/resources/data/antcolonies/loot_table/blocks/tall_rose_plume_grass.json`, `tall_dry_grass.json` (both ask `half=lower`)
**Proof:** a player breaking the upper half drops that half's loot with the tool in hand (`DoublePlantBlock.playerWillDestroy:105`): `half=upper`, so nothing. The lower half then goes by the neighbour rule with no tool, so the shears condition fails. Vanilla's tall grass has a second pool for the upper half (`BlockLootSubProvider.createDoublePlantWithSeedDrops`).
**Fix:** drop the `half=lower` condition. The other half always goes without a tool, so it can never give a second one; creative drops nothing. No other change.

### 3 (C, proven): A rain plant dug up awake and planted again in the same spot can stay half awake for up to two days
**In play:** dig up a green resurrection bush (or a blooming fireball lily), set it back in the same block and pour water on it: it stays at its middle look, not green in a quarter of a minute, till the old plant's time is up.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/steppe/RainPlantBlock.java:140-146`, `149-156`
**Proof:** an awake plant has a scheduled tick 24000 to 48000 ticks ahead (143-144). Breaking the block does not take the tick away. Waking again asks for one 160 to 240 ticks ahead, but Minecraft keeps one tick per block and place and drops the new one (`LevelChunkTicks.schedule:60-64`, `ScheduledTick.UNIQUE_TICK_HASH`). The plant moves on only when the old tick comes.
**Fix:** keep random ticks on for the waking stage too, and let a random tick move a waking plant on; or clear the place's tick in `onRemove`. No change to play otherwise.

### 4 (C, proven; may be meant): A sprout or young plant broken by hand gives nothing, so a misplaced seed is lost
**In play:** plant a river lily corm, an impala lily seed or any woodland seed or rhizome in the wrong spot and break it again: the item is gone. Every crop and sapling of Minecraft gives it back, and so do the mod's own horned melon, lotus, tsamma melon and flats plants.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/lily/LilyYoungBlock.java` (no `getDrops`); `registry/LilyBlocks.java:35,37,50,52`, `registry/WoodlandPlantBlocks.java:59,61,68,70` (`noLootTable`)
**Proof:** no loot table and no `getDrops` of its own means an empty list (`BlockBehaviour.getDrops`). Only the raisin bush's young is written down as breaking to nothing, and that one has no seed item. A flower burned back to a sprout loses its seed the same way.
**Fix:** `LilyYoungBlock.getDrops` gives one `grown().seedItem()`. Small change to play (a young plant can be moved).

### 5 (C, proven): In creative, the middle mouse button on a bush or lily gives nothing when it points at any block but its root
**In play:** pick-block on a woodland bush, black thorn, impala lily and the like does nothing from almost every side, though pointing at the plant outlines the whole of it.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/bush/PlantGuardBlock.java` (no `getCloneItemStack`)
**Proof:** a bush's root is wrapped by 17 guards, so the look meets a guard first; the guard answers with vanilla's `new ItemStack(this)` (`Block.java:447`), and a guard has no item. The roots answer with their seed (`WoodlandBushBlock.java:244` and others).
**Fix:** the guard passes the question to its plant's root state. No change to play in survival.

## Checked and sound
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

## Files read in full
`block/plant` (Blooming, BlueNileLotusBlock, FruitPlant, HornedMelonBlock, StageProperty, WoodlandBushBlock, WoodlandBushYoungBlock, WoodlandFlowerBlock, WoodlandPlant, WoodlandPlants, WoodlandSeedItem); `block/lily` (GrownLilyBlock, ImpalaLilyBlock, ImpalaLilyStage, LilyPlantItem, LilyRoom, LilyShape, LilyYoungBlock, RiverLilyBlock, RiverLilyStage); `block/bush` (BushHides, GuardedPlant, PlantGuardBlock, RaisinBushBlock, RaisinBushGuardBlock, RaisinBushShape, RaisinBushYoungBlock, RaisinStage); `block/steppe` (BerryShrubBlock, GraniteLichenBlock, RainPlantBlock, SilverBushmanGrassBlock); `block/flats` (DesertRoseBlock, FlatsPlant, FlatsPlantBlock, MudCrustBlock, SaltLickBlock); `block/thornveld` (CreepingPlant, CreepingPlantBlock, TruffleBlock); `block/bone` (BuffaloRibcageBlock, BuffaloSkullBlock, CarcassBlock); `block/` RosePlumeGrassBlock, TallRosePlumeGrassBlock, WineGrassBlock, SwayingPlant, LitterBlock; `registry/` WoodlandPlantBlocks, SteppeFloraBlocks, FlatsFloraBlocks, LilyBlocks, RaisinBushBlocks, ThornveldFindBlocks, BoneBlocks; also `animal/BushClimb`, `worldgen/RainModifier`, most of `worldgen/SteppeFloraFeature`, `Seasons`.
