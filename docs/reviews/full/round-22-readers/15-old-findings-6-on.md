# Reader 15: the old findings, 6 on

In work: saved as it goes.

## Counts

78 of 219 judged. still true 34, Astra's 24, not settled 11, gone 6, worse than graded 2, a player can meet it after all 1.

## The table

| Number | Verdict | Why |
|---|---|---|
| R6-4 | Astra's | Smaller now: `staysABody` leaves out an insect clamped on a leg (AbstractAntEntity.java:584-586), and AwayLife.java:332 folds an ant only when no player can see it; it still comes back walking free (Clamp.java:149-151). |
| R6-9 | Astra's | MatabeleBiteOutGoal.java:212-215 asks `getTarget()`, which nothing in the ant code ever sets. |
| R6-11 | Astra's | The hurt are fetched only in `regroup` (Raid.java:2220-2239); the caller is held still (2374); the squeeze still cuts legs (Clamp.java:169-173, Fights.java:177-180). |
| R6-12 | Astra's | A call for the user: MatabeleEntity.java:237-241, 280-282, 496-498, 651-652. |
| R6-13 | Astra's | A call: Fights.java:140; Pain.java:34-35 (4 damage, every 30 ticks for each ant, no limit for the colony). |
| R6-15 | still true | A player can hear it: a second squeak on top of the raid's own. NestDefence.java:402-403 beside Raid.java:1480, 2476. |
| R6-16 | Astra's | WorkerHunger.java:64-69; MatabeleEntity.java:460-470; never despawns (AbstractAntEntity.java:3123). |
| R6-17 | Astra's | A call: Raids.java:787-798; megaponera_analis.json (queen meal 6, larva meal 5, workers_per_piece 20). |
| R6-18 | Astra's | A call: megaponera_analis.json incubation_ticks 3600, hatch_ticks 1200. |
| R6-19 | Astra's | PreyPile.java:117-133 and `lookAfter` 202-211 never compare the count with the heaps lying there. |
| R6-22 | still true | Only costs us (test gaps; the way out `isAlive() \|\|` in MatabeleRaidTests.java:210, 221, 223). |
| R6-23 | Astra's | Headway.java's `lost` counts by `ant.tickCount`; MatabeleWayHomeGoal.java:130-133. |
| R6-24 | still true | Rare, a tower of three ants: `pickUpHurt` (AbstractAntEntity.java:1313-1324) and `isCarriable` (1210-1214) never ask whether the hurt one carries another; RescueGoal.java:84-85. |
| R6-25 | Astra's | Order of steps in MatabeleEntity.java:209-223; RescueGoal.java:125-126 (its limit starts again); Raids.java:541-556. |
| R6-26 | not settled | Needs a measurement: RescueGoal.java:72, 87; WoundCareGoal.java:49-62; ClampCareGoal.java:52-63. |
| R6-27 | still true | Nobody can notice: the static map in Pain.java:24 is never cleared. |
| R6-28 | Astra's | MatabeleNest.java:108-122 floods the ground before asking whether it is taken. |
| R6-29 | Astra's | PreyPile.java:317-345, 497-504, 522-525. |
| R6-30 | Astra's | InsectSizes.java:47-48 against megaponera_analis.json:7-8. |
| R6-31 | Astra's | MatabeleEntity.java:380. |
| R6-32 | Astra's | SavannaTags.java:42 and tags/block/matabele_nest_logs.json have no user; old words in PreyPile.java:35, PreyPileBlock.java:12. |
| R6-33 | Astra's | A call: MatabeleEntity.java:161-165. |
| R7-3 | not settled | Needs a measurement: Forest.java:128, 656 (the 4 ms budget). |
| R7-5 | not settled | Needs a measurement: TreeFall.java:64, 167, 211. A limb of the remade acacia makes several drawn pieces, so the 2,500 limit is reached sooner; wood past it is not drawn. |
| R7-6 | not settled | Needs a measurement: Forest.java:1997-2010 writes every tree on every save. |
| R7-8 | gone | The old acacia makers were removed with the acacia remake (TreeShapes.java:12-16; git 78be698c). An empty MUD stage is left (TreeStage.java:16). |
| R7-9 | still true | Only costs us: TreeVoxels.java:129-149; Forest.java:1273, 1828-1831. |
| R7-21 | still true | Only costs us: FigShape.java:55-61, DoumShape.java:50-56, FloodplainTreePiece.java:101, 103. |
| R7-23 | gone | QuietSavannaTreesFeature no longer exists anywhere in the code. |
| R7-24 | still true | Only costs us: TreeKind.java:150 is read once from the jar. |
| R7-25 | still true | Mostly gone. Left, only for us: `deadStageNow` sets `t.fell` while only being asked (Forest.java:845-857); TreePart.java:12 MUD. |
| R7-33 | not settled | Needs the game, by eye: DoumPieceBlock.java:30, DoumModel.java:81-86. |
| R7-34 | still true | Small, a player can notice: axes are slow on charred_wood_spores, charred_wood_wound and bracket_fungus (in no tool list); TreeBlocks.java:404 asks about BLEACHED_LOG while the pairs are made from BLEACHED_WOOD (177). |
| R7-36 | still true | Only costs us: FallenFruitBlock.java:46, HangingFruit.java:109, FigBark.java:28, TreeBlocks.java:70, 280. |
| R8-3 | still true | A call; a player meets it only with a biome data pack such as Terralith: MinecraftZones.java:70-97. |
| R8-4 | still true | Likely, rare: holes in low crowns beside pans and oxbows. PanFeature.java:439-447, OxbowFeature.java:546-554. |
| R8-5 | still true | A small kink in the bank at a chunk's edge: RiverBankFeature.java:297-301. |
| R8-6 | gone | Never a bug: Minecraft's `getMiddleBlockX` is column 8 (ChunkPos.java:96-97), so -8 to +6 are columns 0 to 14 of the same chunk (SavannaSpawn.java:261-263). |
| R8-7 | not settled | Needs a measurement: OxbowFeature.java:122-134, 169-183. |
| R8-8 | still true | Only fills the log: OxbowFeature.java:127, 134; PanFeature.java:129, 146; RiverPlantsFeature.java:110; RiverMudFeature.java:55; DryWallowFeature.java:65. |
| R8-9 | gone | `BigSavanna.forget()` now runs as the server stops (SavannaEvents.java:377); `pendingMessage` (SavannaSpawn.java:61, 107, 114-116) clears at login. |
| R8-12 | worse than graded | The cost it was measured at has about doubled: 25 spawn groups of our own now, 23 tried every tick, against 12 when measured (enumextensions.json). To be measured again. See below. |
| R8-13 | Astra's | Mounds; a measurement: MoundPlaces.java:238 asks heights before the biome (257-266). |
| R8-15 | still true | A player can notice: ants and termites count as Minecraft's farm animals (SavannaEntities.java:48-106; NaturalSpawner.java:69 leaves out only persistent ones), so near a colony no cows, sheep or pigs spawn in the lands beside the savanna. |
| R8-16 | gone | `AlgaeBlock.roomToSpread` asks the biome now (AlgaeBlock.java:201-204). |
| R8-17 | still true | Only a comment: SavannaMobCategories.java:55. |
| R8-19 | a player can meet it after all | In a Large Biomes world only; proven in the files. See below. |
| R8-20 | still true | The reeds are fixed (ReedBlock.java:241). Left: village_savanna.json has `replace: true` and no entries, so savanna villages added by other mods vanish too; Minecraft's sand, clay and gravel discs still lie in our lands (deadwood_flats.json:66-68). |
| R9-2 | not settled | Needs a measurement: Level.java:920, 967; nine kinds of animal carry hit boxes now. |
| R9-3 | gone | GuardPlaceGoal's `intruderNear` answers at once when it sees off nobody. |
| R9-4 | still true | Only costs us: AnimalLife.java:70-72, 363; EggClutchBlock.java counts before it asks the age. |
| R9-8 | not settled | Needs a measurement: CrocodileEntity.java:332, 2277-2278 (a new route every 5 ticks). |
| R9-9 | not settled | Needs a measurement: CrocodileBreeding.java:347, 550-590; CrocodileEntity.java:1415-1455. |
| R9-14 | still true | A player almost never sees hippo dung on land: the dice are rolled only on the one tick it goes from calm to grazing (HippoEntity.java:1974-1979). |
| R9-18 | still true | HippoEntity.java:1912-1913, 2051-2052. |
| R9-19 | still true | A player can see it: a thunderstorm at noon sends the pod out grazing (HippoEntity.java:1422-1423 asks `isDay`, which is false in a thunderstorm, Level.java:425-426). Also 1917, 1056; worn paths never heal (a call). |
| R9-20 | still true | Small: HippoEntity.java:671 against 727-732; no loot table. |
| R9-23 | still true | BullSharkEntity.java:703-713 asks about one column only. |
| R9-26 | still true | Small: BullSharkGoals.java:427, 435, 486; no loot table. |
| R9-35 | still true | Only costs us: goals and bout in one file, OtterEntity.java. |
| R9-39 | not settled | A test that fails now and then: RiverLifeTests.java:1169, 1238. |
| R9-42 | still true | Only costs us: MonitorEntity.java:426, HippoEntity.java:444. |
| R9-43 | still true | A player can see it, and slightly more than written: a bite that misses still plays the eating clip (MonitorEntity.java:1462-1464) and counts as fed for 5 to 10 minutes (1452). Its flight also ends in water with no route check (1204, 1231-1233, 1246). |
| R9-44 | still true | Several players only: the second one's hiss is cut short (MonitorEntity.java:1304-1316, 1363, 1368). |
| R10-3 | still true | Only a comment: SavannaMobCategories.java:55 says 6, the data says 18. |
| R10-6 | still true | Only costs us: AnimalLife.java:226, 241; TilapiaEntity.java:381, 671; BarbEntity.java:249; DistichodusEntity.java:267. |
| R10-7 | worse than graded | The same finding as R8-12. |
| R10-10 | not settled | Needs watching in the game: SeekMateGoal.java:114-124; BullfrogEntity.java:712-716. |
| R10-11 | still true | Small: BullfrogEntity.java:682 (sitting in anything counts); TadpoleEntity.java:294. |
| R10-17 | still true | A player can see it: a slow snail flickers between crawling and still, a cut-off read each tick (SnailEntity.java:307-313). The same as 250. |
| R10-18 | still true | Only cost: three avoid goals, CrabEntity.java:134-136. |
| R10-19 | still true | Mostly gone: a crab remembers food it cannot reach (CrabPickGoal.java:75, 109, 299-348). The small rest (baby crabs' goals while riding) not checked line by line. |
| R11-17 | Astra's | Needs a long soak of raids. |
| R11-18 | Astra's | Raids.java:460-461, 541-556. |
| R11-19 | Astra's | Raid.java:542, 2439; RaidDefence.java:200-214. |
| R11-20 | Astra's | `waitingBy` is not saved: Raids.java:161, 889, 951. |
| R11-21 | Astra's | Only costs us: Raids.java's header; MatabeleScoutGoal.java:4, 13 bring in GroundTop twice. |
| R11-22 | Astra's | A call: most_real 75, megaponera_analis.json:195. |
