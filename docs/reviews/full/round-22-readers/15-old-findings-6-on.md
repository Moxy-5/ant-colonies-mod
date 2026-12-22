# Reader 15: the old findings, 6 on

**Files read, in part (in R, frozen at 2b866d887).** `docs/OPEN-BUGS.md`, `docs/BUGS.md`, `docs/reviews/full/round-06` to `round-21`
(the entries judged here, in full), `docs/soaks/wild-count-2026-12-21.txt`. In S: `animal/` (warthog, crocodile, hippo, monitor,
otter, bull shark, bullfrog, tadpole, snail, crab, scrub hare, martial eagle, moth's flight, dragonfly, gemsbok, buffalo, python),
`tree/` (Forest, TreeFall, TreeVoxels, TreeShapes, the steppe and floodplain trees), `worldgen/` (river banks, floodplain trees,
pans, oxbows, tree placer, eagle homes and nests), `colony/` (Raid, Raids, RaidRules), `entity/MatabeleEntity`, `client/`,
`registry/`, `SavannaEvents`. In F: `entity/AbstractAntEntity`, `entity/goal/` (the care goals), `entity/body/` (Turns, MoveRider,
BlockMoves, TailDrag, OwnBones, BodyPlans, Gaits), `client/` (film classes, DraggedTail). The data files named in the table. `tools/`:
clip_check, clip_video, motion_kit, model_parts, turn_report, steer_check, body_plan, anim_lab, recording, replay_video, spots,
viewer_common, verify_animal. Minecraft's source: Entity, Level, NaturalSpawner, ChunkPos, NoiseRouterData.

**How it was judged.** By reading only: no build, no test, no game, no tool was run. A verdict says what the code does today. "Gone"
means the fault is not in the code any more, not that somebody saw it work. Where I say "likely" I did not prove it to the end.
643 and 694 are left out, as asked; all the other 219 have a verdict.

## Counts

219 of 219 judged. still true 117, not settled 46, Astra's 38, gone 14, worse than graded 2, a player can meet it after all 2.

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
| R7-22 | still true | Likely, small, on slopes only: `topple` lays only the lying log on the land, the standing shape it is handed stays as on flat ground (Forest.java:904, 1063, 1092-1096; TreeFall.java:134-137). |
| R7-26 | still true | Only costs us: tests for the thunderstorm's and 200 days' numbers, the background shape path and a baobab over termites are still said to be missing (I did not search the tests again). |
| R7-35 | a player can meet it after all | Likely, by reading: a palm can be laid on river sand, and may hang over a cut bank. See below. |
| R9-11 | still true | The first half is gone (CrocodileEntity.java:1078-1089). Left, a player can notice: a crocodile mother shot from more than 9 blocks off her nest stands still (1059-1061; CrocodileBreeding.java:633-640). |
| R9-12 | still true | Small: `hatchSite` and `waitForMother` are still not among what is saved (CrocodileEntity.java:287, 293, 1224-1241); the fly snap still sits at priority 0 (355). |
| R9-36 | still true | Small: the spot beside a playmate is cleared only when a rest starts (OtterEntity.java:1938-1939), so an otter may walk to it minutes later; any hippo near still frightens it (330, 1432). |
| 306 | Astra's | The raids as a whole; it stays open until the user has watched raids. |
| 176 | Astra's | A hurt nestmate is placed by its carrier's facing only, never the wall (AbstractAntEntity.java:1355-1366). Only Matabele are carried. |
| 183 | still true | Minecraft's own fault; nothing in our mixins touches the vault. Only a freeze while flying fast over new land. |
| 237 | still true | A player can see it, only off a bank two blocks high: the rule that holds the tail up is as it was (TailDrag.java:531-547). |
| 253 | still true | A player can see it for a moment: the frog's hop still ends on landing, before its clip's own landing (BullfrogEntity.java:113-117, 495-507). A call already asked. |
| 256 | still true | A player can see it: the crocodile bends at the ground (GroundBend) but has no step moves and no dragged tail (CrocodileEntity.java:242, 331; no crocodile file in block_moves). |
| 361 | Astra's | Raiders deep in the termites' galleries with no way back. |
| 378 | not settled | Probably gone: since 2026-11-29 (784f121da) a calf has its own charge clip with its own limit (body_plans/buffalo.json:54-59). One run of the pace report on a hunt film would say. |
| 491 | Astra's | Balance: a full mound beside a raiding nest loses half its workers. |
| 497 | Astra's | A colony gives up its only raid spot and starves. |
| 510 | still true | A player can see it close up: nothing in ScrubHareEntity.java makes its speed rise and fall with its bound, and its clips are as they were (2026-11-28). |
| 563 | not settled | Needs a clip check or film: impala lying down, getting up, dying. Its clip file changed on 2026-12-21 (47ff19862). |
| 572 | still true | Likely, a player can see it: the body is still 1.9 wide (SavannaEntities.java:222) on Minecraft's own routes. Its test was deleted on 2026-12-19, so nothing watches it now. |
| 591 | still true | Seen close up only: the burrow clips are made at one size and nothing bends the legs for a bigger spider. |
| 639 | still true | A player hardly notices: a moth's back-up search still stops at 4,000 cells and 12 blocks round its ends (HoverFlight.java:91). |
| 693 | still true | A player can notice a dead young warthog. I found a likely cause: see below. |
| 243 | still true | Rare (our rivers have level banks): the crocodile still steps up one block at most (CrocodileEntity.java:331). |
| 250 | still true | A player can see it; the same as R10-17 (SnailEntity.java:307-313). |
| 254 | not settled | Looks: needs the crab, catfish and barb looked at. |
| 269 | still true | A player can see it for a moment: the hippo's moves are still only up, down and out, none into deep water (block_moves/hippo.json). |
| 308 | Astra's | Small faults on the Matabele minor's body. |
| 330 | gone | A climb cut on its first tick is remembered and not started again from the same stand, so it walks on (MonitorEntity.java:430-434, 813-827; the shared legs the same, MoveRider.java:341-346). |
| 342 | gone | A tree the book misses is read back from its chunk's own record when the land loads, which mends crashes and old worlds too (Forest.java:488-512). |
| 357 | still true | Nobody notices, a call: the care goals still count their own ticks and run every other tick (ClampCareGoal.java:128, WoundCareGoal.java:128, RescueGoal.java:176, GoInsideGoal.java:87). It should be fixed or left with Astra's redesign. |
| 358 | Astra's | The entrance of a Matabele nest in a wearing mound stays up in the air. |
| 359 | Astra's | Homecoming Matabele rest on their room's first cell. |
| 385 | not settled | A look: the holding lioness's back paw in the grass. |
| 426 | Astra's | Clips of ants and termites under the floor. |
| 427 | not settled | A look: the frog's one whole turn left, in its dive. |
| 428 | not settled | Looks: loops that do not close, feet in the air; the lion's clips have changed since. |
| 432 | not settled | Needs a film on a busy PC: a block move drawn late, then jumping forward. |
| 453 | Astra's | Stung soldiers nobody can reach hold a raid 30 seconds. |
| 461 | Astra's | A raid read back after a reload keeps its clocks as they were (Raid.java:1242-1245, 1303-1304). |
| 462 | Astra's | An attack out of sight runs past its limit (RaidRules.java:32, 70). |
| 466 | not settled | A look: the buffalo's tail as it gets up. |
| 467 | not settled | A look: lions at a carcass inside each other. |
| 479 | not settled | A look: the monitor's feet on its climb. |
| 492 | gone | The test was deleted in the clean-out (9667e8883, 2026-12-19). The entry can go. |
| 498 | not settled | A look: one toe as the lioness lies down. |
| 511 | still true | Small, a player can see it: nothing holds the hare's nose out of a wall (no HitChain in ScrubHareEntity.java). |
| 513 | not settled | Needs a film: an eagle dying in the air. Rare. |
| 522 | still true | Rare: landing still moves the bird over all 18 ticks (EagleMind.java:98-99, 1786-1789) while its feet are down from about tick 7. Only on open ground. |
| 523 | not settled | Needs the game: otters sparring in water a block deep. Its test still fails now and then, so by the rules that test should go (RiverLifeTests.java:1764). |
| 529 | not settled | Needs a film: a lioness brushing a post. |
| 548 | Astra's | A termite soldier standing outside with no route. |
| 552 | not settled | A look: the warthog's hind legs as it rises. |
| 553 | still true | A player may see it at a run: its four step moves are made (block_moves/warthog.json) but the warthog never plays them (nothing in WarthogEntity.java reads them). |
| 556 | not settled | A look: tail tip in the step; the clips were made again on 2026-12-21 (0c4f0b317). |
| 574 | gone | The test was deleted in the clean-out (9667e8883, 2026-12-19). The entry can go. |
| 580 | not settled | Needs a clip check: the spider's cricket catch at its small and big sizes. |
| 585 | not settled | Needs a film: the first two ticks of the spider's dive. |
| 592 | not settled | Needs a clip check: one leg in a few of the digging clips. |
| 617 | not settled | Needs a film: a buffalo's horns at a wall's end. |
| 621 | gone | Fixed 2026-12-21 (627ff98b1): called off a chase it brakes in the same tick (DragonflyEntity.java:421). The entry can go once the test has passed. |
| 635 | Astra's | Four or five raiders on one termite. |
| 651 | not settled | A look: the water bug's crawl. |
| 690 | still true | Hardly seen: where two trees cross, the first one's block stays and the second's is left out (TreePlacer.java:1055-1059). Whether a bough is then cut off is not known. |
| 692 | still true | Rare: with no way to the one spot it picked, a hit python's flight is over at once (RockPythonMind.java:177-179, 201-203). The python is being worked on now. |
| 114 | gone | Fixed on 2025-11-05 by its own text (ShutdownChunks.java:37), held in every later run it names. The entry can go. |
| 170 | not settled | Needs two launches of the guard film. |
| 295 | not settled | Needs a stepped and a live film: FilmStep was changed after it was found (2026-11-27). |
| 429 | not settled | Needs a course run for the monitor, frog and crocodile. |
| 435 | not settled | Needs two launches of the six guard scenes. |
| 480 | still true | Only costs us: the monitor's, crocodile's and crab's plans list walks but no speeds (body_plans/monitor.json:207, crocodile.json:147, crab.json:121). |
| 487 | still true | Only costs us: the video check still uses one fixed limit of 8 (tools/replay_video.py:64, 326). |
| 499 | still true | Only costs us: numbers in a film line are read with nothing to catch a bad one (FilmDirector.java:528, 588). |
| 507 | still true | Only costs us: the strips' foot trails (tools/clip_check.py:1975); not changed since it was found, by the file's history. |
| 557 | not settled | Needs a film: false jump marks at a block move. |
| 560 | not settled | Seen once; FilmStep has not changed since. |
| 564 | still true | Only costs us, but it hides real faults: parts inside the ground are listed without the word the count looks for (tools/clip_check.py:732-742 against 2762). |
| 578 | still true | Only costs us: tools/viewer_common.js:273 still turns the sideways move round. |
| 586 | still true | Only costs us: a foot is judged by its column's tops, no block faces (tools/recording.py:138-157). |
| 594 | not settled | Needs a film launched by itself. |
| 642 | still true | Only costs us: 56 lines in the tests still use Minecraft's faulty helper (107 when found). |
| R13-25 | not settled | Needs a measurement: still 2,048 columns a tick (EagleMind.java:528, 691). |
| R13-27 | still true | A player could notice over many days, left on purpose: pairs are made only with new land (EagleHomes.java:83). |
| R13-29 | still true | A call: eagles are drawn to 160 blocks (MartialEagleEntity.java:98), farther than animals move at a short simulation distance. |
| R14-11 | still true | Old worlds only: a grown one keeps the health it was saved with (GemsbokEntity.java:277-285). |
| R18-11 | still true | A call, may be fine: a rock fig's roots are put in beside its shape (SteppeTreePlacer.java:120-129), so nothing takes them away. |
| R19-6 | still true | Only at a very short view: both are still drawn by a shader without fog (client/dust/CaveSunbeams.java:307, Falls.java:182). |
| R19-8 | still true | Rare, not worth its cost: the lower half reads two blocks up (TreeHoleModel.java:50). |
| R20-12 | still true | Old worlds only, with two or more grown females; new land is right. |
| R20-17 | still true | A player meets it as hunts that miss: the ambush is chosen once and never looked at again (RockPythonHunt.java:183-200, 232-234). The python's hunt is being changed now. |
| R20-35 | still true | A player can notice over many days: with no bull within 128 blocks a herd still dwindles (BuffaloEntity.java:614, 1047-1055). A call. |
| R20-48 | still true | Small: the den never asks about a lead, it only puts the animal back each tick (WarthogDen.java:427-430). |
| R20-69 | still true | A call: the mod's own trunks still count wherever they stand (tags/block/cicada_wood.json). |
| R21-14 | still true | Old worn paths, village paths and fields only: no new wear near a step (HippoEntity.java:1208-1235). |
| R21-17 | still true | Rare: a fence is no longer wood gone, but the open place it leaves is (Forest.java:1720-1731). |
| R21-51 | still true | A player meets it only by typing `/locate biome` for the steppe river; no step into Minecraft's search exists. |
| R12-94 | not settled | Needs the turning bench filmed again (the turn code changed on 2026-11-29 and 12-08). |
| R12-96 | not settled | A look: the tail on gentle bends; the numbers are as they were (body_plans/lioness.json:93-104). |
| R12-100 | gone | A turn that began unseen gets no turn clip (Turns.java:908-921; R21-13, 8c880c575). |
| R12-101 | still true | Small: a turn's angle is fixed as it starts and played to its end (Turns.java:437-487). |
| R12-102 | not settled | A look: the bow follows the drawn heading, eased over a quarter second (Turns.java:665-692). |
| R12-103 | not settled | A look: a turn started at the walk's and trot's border. |
| R12-6 | still true | Only costs us: the blend into a hold and a prey on the move are not checked (tools/clip_check.py:1721). |
| R12-12 | still true | Only costs us: the offline tail is still its own rule (tools/clip_check.py:437, 744). |
| R12-18 | still true | Only costs us: keys read as straight lines, no loop seam (tools/clip_check.py:1098-1109). |
| R12-19 | still true | Only costs us; part mended (the spots' tables are now made again and compared, tools/spots.py:368). Its other lines not checked one by one. |
| R12-22 | still true | Only costs us: `pose_match.py` measures the animals; the rest as said there. |
| R12-25 | still true | Only costs us: a too close target is now reported, the shape left on purpose (tools/motion_kit.py:432-442). |
| R12-26 | still true | Only costs us: no crash any more; the knee still changes side (tools/motion_kit.py:390-416). |
| R12-29 | still true | Only costs us: tools/anim_lab.py:1598-1601. |
| R12-30 | still true | Only costs us: `cached` is used by the monitor's maker only. |
| R12-31 | still true | Only costs us: tools/motion_kit.py:493-522 says nothing of unequal ground speeds. |
| R12-33 | still true | Only costs us: tools/anim_lab.py:566, 594; no animation of ours in the files uses that curve. |
| R12-34 | still true | Only costs us: tools/anim_lab.py:1668 and small tidy-ups, not checked one by one. |
| R12-51 | still true | Only costs us: every 60 frames all times are sorted again (FilmFrameMeter.java:74-92). |
| R12-56 | still true | Only costs us: tools/verify_animal.py:94. |
| R12-57 | still true | Only costs us: FilmDirector.java:243, 257, 952. |
| R12-65 | still true | Only costs us: the two lessons are in the shared legs now (MoveRider.java:341-346); the monitor still has its own copy (MonitorEntity.java:813-827). |
| R12-66 | still true | Only costs us, while filming: BlockMoves.java:78-82, called only by FilmWatch.java:321. |
| R12-67 | still true | Only costs us: the drawing side's classes in the shared package (OwnBones.java:9-16); the removed ant's bodies are still there (BodyPlans.java:101-103). |
| R12-69 | still true | A small cost: the tail reads the ground before asking whether it has a say (DraggedTail.java:82-86). |
| R12-73 | still true | Only costs us: rows are taken as ticks with no check (tools/model_parts.py:373-384). |
| R12-75 | still true | Only costs us: tools/clip_video.py:461-468, 558-574. |
| R12-76 | still true | Only costs us: tools/clip_video.py:447-453. |
| R12-77 | still true | Only costs us: tools/clip_video.py:568. |
| R12-78 | still true | Only costs us: tools/clip_check.py:2703-2719. |
| R12-79 | still true | Only costs us: tools/clip_video.py:407-410. |
| R12-80 | still true | Only costs us: tools/clip_video.py:461-468. |
| R12-83 | not settled | Needs the bench's recording: whether 10 ticks after a teleport are still needed (tools/turn_report.py:48). |
| R12-84 | still true | Only costs us: tools/turn_report.py:345-360. |
| R12-85 | still true | Only costs us, as its status says; not read again line by line. |
| R12-86 | still true | Only costs us: tools/turn_report.py:59-66, 410. |
| R12-87 | still true | Only costs us: tools/film/lion_hunt.film:25-34. |
| R12-88 | still true | Only costs us: tools/turn_report.py:443-446. |
| R12-95 | still true | Only costs us: tools/clip_check.py:785-810. |
| R12-97 | gone | Moot: it was about a sentence in notes that are now closed (docs/HISTORY.md, docs/archive). Nothing in use says it. |
| R12-98 | still true | Only costs us: tools/turn_report.py:271-278 never leaves the turn clips' ticks out, though each is marked (149). |
| R12-99 | still true | Only costs us: TurnsTest.java has no test of what a screen draws (`Shown`, `Bowed`). |
| R12-104 | still true | Only costs us: tools/motion_kit.py:208-214. |
| R12-105 | not settled | Needs the maker run: how far lifted forelegs miss their aims. |
| R12-106 | still true | Only costs us: tools/body_plan.py:372-373 skips what Turns.java:228 would crash on. |
| R12-107 | still true | Only costs us: tools/steer_check.py:57-58, numbers typed twice. |

## Worse than graded, or a player can meet it after all

### R8-12 (and R10-7, the same finding): the spawner's cost has probably doubled since it was measured
**Likely, the count proven.** When it was measured the mod had 12 spawn groups of its own, at 0.15 ms a tick for a player on land and
0.56 ms by open water. `savanna/src/main/resources/META-INF` `enumextensions.json` now lists 25, and Minecraft tries 23 of them every
tick (only the hippo pod and the dragonfly are marked as lasting ones, which are tried less often). By the same sum that is about
0.3 ms on land and 1.1 ms by water for each player, out of the 50 ms a tick may take. Not measured. **Tried to refute:** a full group
costs almost nothing, so in a savanna already full of animals it is less. **Fix:** measure again with `/antcolonies perf` before
doing anything; then, if it is dear, put the small water animals into fewer groups.

### R8-19: in a Large Biomes world the savanna's caves are kept shut by the wrong map
**Proven in the files, never seen in a game.** World type "Large Biomes" only.
1. The mod keeps cave mouths off the flat savanna with its own map, `savanna_flatness`. There are two: one for normal worlds, one for
   large biomes (`data/antcolonies/worldgen/density_function/overworld_large_biomes/savanna_flatness.json`).
2. Minecraft has one entry for cave entrances and one for "noodle" caves, used by both world types (`NoiseRouterData.java:56-57,
   133-134, 323, 357, 362`).
3. The mod's versions of those two always ask the normal map (`entrances.json:9`, `noodle.json:11`), though `noodle.json:19-23` already
   hands the highland's part a large version.
So in a Large Biomes world cave mouths can open in the flat savanna, and be missing in land that is not savanna. **Fix:** give both
the large map as well, as `highland_cut` does.

### R7-35: palms on river sand, and perhaps over a cut bank
**Likely, by reading.** Where a doum palm grove stands within about 10 blocks of a river with a sand bank:
1. The river's banks are made in the step `local_modifications` (`river_banks.json`), before the trees (`surface_structures`).
2. A sand bank takes the land down to one block over the water's edge and lays dry river sand there (`RiverBankFeature.java:203-224`).
   Land up to three blocks over the water is cut that way (44, 156-157).
3. A palm's foot comes from the land's height before any bank was made (`FloodplainTreeStructure.java:335-353, 357`); nothing there
   asks about banks, and laying the palm never looks at the block under it (`FloodplainTreePiece.java:126-139`).
4. Palm seedlings and rosettes are Minecraft "bush" blocks (`DoumPlantBlock.java:20`): they stay only on ground in the dirt list,
   and river sand is not in it (`tags/block/dirt.json`).
**In play:** a seedling palm on a sand bank breaks off as an item the first time a block beside it changes. Where the land stood two or
three blocks over the water, a palm can hang a block or two over the sand. **Not known:** how often a grove comes that near; one
look along a floodplain river tells. **Fix:** the palm's foot refused where a sand bank will be, or laid on the ground as it is by then.

### 693: young warthogs die in the ground (graded right; a likely cause found)
**What is proven:**
- Both dead teens of the soak lay exactly 7 blocks from the middle of their family's burrow mark, 3 blocks lower
  (`wild-count-2026-12-21.txt:42` with 44, `125` with 127): the same cell, the tunnel's second one.
- On its burrow line, or lying in the chamber, a warthog cannot suffocate at all (`WarthogEntity.java:313-321`; Minecraft's
  `Entity.isInWall` answers no then). So both had walked in there on their own legs.
- There is a goal that sends them in: a young one keeps beside its mother (`WarthogGoals.java:592-709`) and never asks whether she is
  outside. With her in the burrow it walks for a spot beside her at her height, underground (634, 665, 698-707). When she
  runs home, `FleeGoal` sends it after her the same way (276-281).
- A young teen is 0.55 blocks wide and fits the tunnel, which is one block wide. At about three quarters of a boar's size it is a
  block wide (1.3 blocks times its size, `SavannaEntities.java:329`). Both were 6 to 8 days old, about that size.
**What is likely, not proven:** it walks in after her, stands in the tunnel, grows a little, is pressed into the earth and dies.
Nobody has watched it. The soak ran before this afternoon's warthog fixes (9deb83348), but those did not touch this goal.
**Tried to refute:** at night the way home by the line comes first (priority 4 before 5); but by day, with the mother hidden after a
flight, nothing does. **Fix:** the keep-to-mother goal, and the flight's "at her heels", ask that she is outside the burrow.

## The ten most worth fixing, best value first

1. **693, young warthogs suffocate in their burrow.** Let a young one follow its mother only while she is outside. Two short lines; run
   the wildlife count again to see it gone.
2. **R10-17 and 250, the river snail flickers.** Keep the crawl clip for some ticks after its last movement, not judged tick by tick
   (`SnailEntity.java:307-313`).
3. **R9-19, hippos leave the water to graze in a noon thunderstorm.** Ask the clock, not the sky's light, whether it is night
   (`HippoEntity.java:1423`).
4. **R9-43, a Nile monitor that misses its bite still eats and is full for 5 to 10 minutes.** Go on to eating only when the bite caught
   something (`MonitorEntity.java:1452, 1462-1464`).
5. **R8-19, caves in Large Biomes worlds.** Give the two cave files the large map too.
6. **R7-34, axes are slow on burnt wood with spores or wounds and on shelf fungi.** Put the three into the axe's list.
7. **R9-14, hippo dung on land is almost never seen.** Roll the dice at the end of each grazing round
   (`HippoEntity.java:1974-1979`).
8. **R7-35, palms on river sand.** Refuse a palm's foot where a sand bank will be; look at a floodplain river first.
9. **R9-11, a crocodile mother shot from afar stands still.** If who hit her is out of her reach, let her slide into the water (a pick
   of behaviour).
10. **R8-15, no cows, sheep or pigs beside a colony.** Put ants and termites in Minecraft's "other" group instead of "farm animals"
    (`SavannaEntities.java:48-106`). This touches the termites' entries, so it waits for Astra's redesign, or goes to Astra as a note.

Close behind, for us: **564** (the clip checker passes clips with legs in the ground: one word missing in its output).

**Entries that can simply be closed:** 114, 330, 342, 492, 574, 621, R7-8, R7-23, R8-6, R8-9, R8-16, R9-3, R12-97, R12-100.

## Sound

- The fixes the old entries claim were found in the code wherever I looked for them (the frog, crocodile, hippo, gemsbok, buffalo,
  warthog and tree entries marked "half fixed"): each did what its status line says, and what it says is left is what is left.
- A tree lost in a crash comes back by itself when its land loads (342), better than the entry says.
- The animals' shared legs and the monitor's own both remember a climb that was cut at once (330).

## Not reached

- None of the 219 is without a verdict, but these were judged from their own status line and one look, not walked to the end:
  R7-26, R10-19, R12-19, R12-22, R12-34, R12-85.
- 46 are "not settled": the table says for each whether the game, a film, a clip check or a measurement would settle it.
- 643 and 694: not judged, as asked.
