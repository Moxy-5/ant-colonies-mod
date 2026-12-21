# Reader 12: the small plants and all other blocks of our own

## Files read
Paths are under `savanna/src/main/java/com/antcolonies/savanna/` unless said.
- **Whole:** all of `block/bush`, `block/lily`, `block/plant`, `block/flats`, `block/steppe`, `block/thornveld`, `block/bone`, `block/kopje`, `block/ground`, `block/stone`, `block/hole`, `block/burrow`; in `block/`: SwayingPlant, PlantPush, SavannaMudBlock, AlgaeBlock, ReedBlock, HippoGrassBlock, HippoGrassClumpBlock, DryGrassBlock, TallDryGrassBlock, RosePlumeGrassBlock, TallRosePlumeGrassBlock, WineGrassBlock, LitterBlock, LeafLitterBlock, FallenBranchBlock, FallenFruitBlock, HangingFruit, FigBunchBlock, TrunkFigsBlock, HangingPodsBlock, PulpHeapBlock, FrassBlock, TwigsBlock, ThornyTwigBlock, BleachedBranchBlock, BracketFungusBlock, HollowLogBlock, RubbedLogBlock, MistletoeBlock, RiverSand, RiverPebblesBlock, ScrapsBlock, CrabShellBlock, CrocDroppingsBlock, CrocodileNestBlock, SnailEggsBlock, CatfishEggsBlock, FrogEggsBlock, TilapiaNestBlock, EagleStickBlock, EagleNestBlock, EagleEggBlock, PreyPileBlock; `framework/.../block` all ten files; `framework/.../coat/MudCoat`.
- **Whole:** `worldgen/` WoodlandPlantFeature, RaisinBushFeature, RiverPlantsFeature, SteppeFloraFeature, FlatsFloraFeature; `registry/` SavannaBlocks, GroundBlocks, BoneBlocks, BurrowBlocks, FlatsFloraBlocks, KopjeBlocks, LilyBlocks, RaisinBushBlocks, SpiderBurrowBlocks, SteppeFloraBlocks, StoneBlocks, ThornveldFindBlocks, TreeHoleBlocks, WoodlandPlantBlocks.
- **In part:** registry/SavannaItems (to line 520), SavannaEvents (the fire notice), worldgen/RockPools, RiverMudFeature, kopje/KopjeCavernPlacer and KopjeCavernShape (plants and pools), animal/SpiderBurrow, CrocodileEntity, WarthogEntity, ImpalaEntity, GemsbokEntity, SpottedHyenaEntity (size and loading), `framework/.../animal/AnimalLife` and LifeNumbers.
- **Data:** the drop tables of every block that is no tree's, the recipes without the woods', the tags `dirt`, `plants_root_in_rock`, `river_plant_ground`, mineable tags against the block list, the biome modifiers of the plants and grass.
- **Minecraft:** VoxelShape, CubeVoxelShape, Shapes, LivingEntity, Entity, Player (poses), LevelReader, WaterlilyBlock and others.

## Findings

### 1 (C, proven): a reed planted in water two blocks deep stays a stub under the water for good
**In play:** you plant papyrus/reeds in water 2 blocks deep, where the game lets you, and only one block stands on the bed under the surface. It never grows, though a reed planted at the water's edge or in water 1 deep grows 2 to 3 blocks over the water. A reed of new land standing in 2 deep water that you cut at its second block (still under water) never comes back either.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/ReedBlock.java:94-101` (planted as one block), `:180-184` (`rootsHere` allows water 1 or 2 deep), `:213-219` (`fullHeight` counts the blocks under water), `:238-245` (`grow`).
**Proof:** `grow` asks `level.isEmptyBlock(up)`, which in Minecraft is `getBlockState(pos).isAir()` (`LevelReader.java:97-99`). Over the bottom block in 2 deep water stands WATER, not air, so `grow` returns false every time. Nothing else makes a column taller: only new land's `RiverPlantsFeature.reedColumn` puts blocks into water. Happens every time in water 2 deep.
**Tried to refute:** the note over the class and `DEEPEST` = 2 say 2 deep is meant; the water-filled state exists (`WATERLOGGED`), and new land uses it; no bone meal or other way in; the planting rule does not refuse the spot.
**Fix:** in `grow` also accept a still water source over the top and set `WATERLOGGED` true on the block put there. Play changes only in that such reeds grow as the rest do.

### 2 (C, proven by reading): animals smaller than their kind's full size drop through wet mud to the block's bottom each time the land is loaded
**In play:** leave and come back (or reload the world) where a grown female crocodile, a buffalo calf or a half-grown warthog stands or lies in wet mud. It drops about two thirds of a block and is drawn deep in the ground, a small one or a lying crocodile nearly out of sight and out of reach of a hit, until it next walks and steps out. (Young born beside a mother are measured at once since R20-37, `HomeGroup.java:111`, so birth is fine; loading is not.)
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/SavannaMudBlock.java:128-170` (the mud's floor goes by the body's size: `weightSink`, `getCollisionShape`), `framework/src/main/java/com/antcolonies/animal/AnimalLife.java:145-156` (`apply` sets the size but does not have the body's box made anew) and its `load`.
**Proof:**
1. Minecraft makes every entity with its kind's full box (`Entity.java:253`) and gives it the scaled box only at the END of its first tick, after it has moved (`LivingEntity.java:2493` `aiStep`, then `2574-2578`).
2. So in the first tick the mud's floor is the big body's lower one. The crocodile's kind is 0.9 x 0.6: sinks 6 pixels. A grown female is 0.70 to 0.85 of that (`animal_life/crocodile.json`); from 0.76 up she sinks 5. Saved standing (her saved fall speed is Minecraft's usual -0.078), she moves down to the 6 pixel floor.
3. Then her box gets its right size and her floor is 1 pixel OVER her feet. A floor 11, 13 or 9 pixels high is one plain box in Minecraft (`Shapes.java:59-65`, no eighths), and `VoxelShape.collideX` (`:272-283`) looks only at parts of the shape under the part the feet are in: none. So nothing stops her before the bottom of the mud block.
4. The same sum: a buffalo calf (kind 1.6 x 1.9, sinks 8; a calf 0.35 to 0.45 of it sinks 5; in sticky mud 3 against 4 up to 0.51), a warthog of 0.45 to 0.51 of a boar's size. Those whose floor is 12 pixels high (the smallest young, small female crocodiles) stop 4 pixels too low instead of falling through.
**Tried to refute:** `liftOnto` only runs when the mud dries; `load` ends in `apply`, which only sets the attribute; of the animals only the hyena asks for its box at once on loading (`SpottedHyenaEntity.java:242`, its note says "not a tick after a load"), the impala and gemsbok by their look; the mud is not "suffocating" (its floor with no creature is not a whole block), so nothing pushes or hurts them; crocodile, buffalo and warthog step a full block, so they do come out when they next walk, hence C.
**Fix:** in `AnimalLife.apply`, after setting the size, call `mob.refreshDimensions()` (it reads the size straight away). No change to how the game plays. (A player who starts to crawl while standing in wet mud meets the same sum, 6 pixels against 5; a lift in the mud's `entityInside` for feet under one's own floor would cover both.)

### 3 (C, proven): when a rain pool on the granite dries up, a lily pad or lotus on it is left hanging in the air
**In play:** you put a lily pad (or a blue Nile lotus) on a rain pool of a kopje or of the flat rock. After some dry days the pool empties at once and the pad stays a block over the bare rock, floating, until you break something beside it or rain fills the pool again.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/block/ground/RockPoolBlock.java:47-58` (line 53).
**Proof:** the pool's water is changed to air with `UPDATE_CLIENTS` only and no neighbour is told. A lily pad (`WaterlilyBlock`, a `BushBlock`) and the lotus (`GrownLilyBlock.java:171-175`) look at the water under them only when a neighbour tells them of a change; neither asks on a random tick (`BlueNileLotusBlock.java:263-276`). The pool does dry with a pad on it: the water block under it is still plain water and `isRainingAt` two blocks up says no rain. Needs a player to plant one; new land lays neither there.
**Tried to refute:** the flag is chosen so the water does not run back in, but that holds only while part of the pool still has water; nothing else tells the pad. Things standing IN the pool's block (pebbles, eggs) are not plain water and stay as they are.
**Fix:** once the whole pool is empty, let each block over it check its footing (for a changed column, `updateShape` of the block over it, or drop it if it can no longer stand). No change to play.

## Sound
- **Plants of several blocks** (bushes, lilies, flowers, lotus, melon): broken by hand, blast, piston, water or fire, at the root or at any other block, the whole plant goes and drops once; no loop; the middle mouse button works on every part. They grow only into free blocks, never into another plant's.
- **Older fixes** R18-8, 12, 13, 14, 15 (seeds, shears, waiting ticks, young ones' seeds, middle click) and R17-6 (cave roots under half slabs), R7-28 (figs hung by hand start bare) are in place and right.
- **Endless items:** none found in the drops and recipes read (slabs, melons and seeds, truffles, silk, figs, salt, dust layers). Boulder, rain pool, salt pillar, rock painting and tree hole do not come back as themselves; that is written as meant.
- **New land's plants:** all on ground they can stand on, inside their chunk, on bare air or with the left half of tall grass cleared; the rain plants are laid asleep and the lotus gets its first look at the clock, so none stays stuck open.
- **Water plants, eggs, scraps, nests in the bed, shells, pebbles:** all leave water when broken or when their bed goes, as Minecraft's seagrass.
- **Spider and warthog burrow blocks:** the guard over the mouth comes back when what was put there is taken away; breaking mouth or shaft ends the burrow and frees its room; dug earth and spoil fall away with their ground.
- **Mud:** drying lifts what stands in it; no trap, no suffocation, slowing on both sides alike. (Finding 2 is the one gap.)
- **Random ticks** reach at most 4 blocks and load no far land; rain pools ask only loaded land.

## Not reached
- The trees' own hanging blocks (thorns, wisps, drapes, limbs, seedlings), hives, and the termites' blocks: left out as told.
- `client/MudPlayerLayer` and `SavannaMudClient` (another reader has them).
- Not settled: a bush or lily a player plants right beside a spider's hole grows its hidden blocks over the hole's guard; I found no harm to the spider but did not follow its way out step by step. The world and the spiders' own digging do not make this happen.
- Nothing was run: all proofs are by reading.
