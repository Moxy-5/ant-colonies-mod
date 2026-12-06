# Test flakes

Tests that fail now and then, mostly beside other tests, and pass when run alone. As far as is known the
game is right and the test is not; each is looked into when its part of the game is worked on. Kept apart
from the list of bugs (`docs/OPEN-BUGS.md`) on purpose. **This file is written by
`python tools/open_bugs.py`; never edit it by hand.** Each number is an entry in `docs/BUGS.md` tagged
`[flake]`, one per test: a new failure of a listed test is a line on its entry.

**90 flaky tests.**

- **62** The fallen tree up a bowl fails beside other tests (`aFallenTreeLiesOnTheSlopeUphill`)
- **75** The minors at the holes test failed once beside the fight tests (`minorsGuardTheHolesAndLineTheForagersTrailThenGoInLast`)
- **77** Three Matabele fight tests flake about 1 run in 5 together (`tenMatabelesAtAFeedingSpotTakeMinutesAndManyTermitesEscape`, `matabeleStingParalysesATermiteAndASoldierBitesBack`)
- **93** The whole-chain raid test from a dead mound flakes about 1 run in 2 (`aBigColonyInADeadMoundRaidsFromTheScoutsOwnFindToThePileWithNoStageHanging`)
- **94** The Matabele nest defence test once had no defenders out after the nest was broken (`matabeleDefendTheirNestAgainstAPlayer`)
- **97** The ten-Matabele skirmish test flakes, a Matabele standing half a minute in a foraging hole (`tenMatabelesAtAFeedingSpotTakeMinutesAndManyTermitesEscape`)
- **98** A Matabele scout test could not put its dead mound in, a neighbouring test's living mound within 40 blocks (`aHungryMatabeleColonySendsAScoutWhoFindsTermitesAndComesHomeWithAScentLine`)
- **108** The ridge-and-pond raid test's scent line once ran straight across the pond's edge (`aScoutsTrailOverARidgeAndRoundAPondLeadsTheRaidThereAndHome`)
- **118** The dead baobab test's new-land snag once got a death day that moved it out of its mud-climbed stage (`aDeadBaobabSlumpsIntoAHeapAndIsGone`)
- **119** The termite eating test's new comb check flakes about 1 run in 4, a worker left sunk in the comb (`termiteWorkersEatNodulesWhenYoungAndOldCombWhenOlder`)
- **126** The Matabele break-in test's stop count runs close to its limit (`matabeleMajorsBreakIntoAFeedingGalleryUnderALog`)
- **136** A fallen log on the edge of a step was not tunnelled under (`aFallenLogOnTheEdgeOfAStepIsEatenFromBelowByDay`)
- **151** The test of your half-built stage 14 mound (`termitesFinishTheUsersHalfBuiltStageFourteen`) now and then leaves a few pieces unbuilt at its end.
- **153** The scout ringing a living mound (`aScoutRingsALivingMoundItComesNearAndFollowsATermiteTunnelOutToTheFeeding`) sometimes makes its find another way than by following the termites' tunnel.
- **167** The test `thegalleriesgrowtipbytipwiththecolony` once found a 38-worker termite colony's galleries longer than it allows, 70 blocks against 58
- **171** The whole-chain raid test's march check fails about 1 run in 6 to 8: "on the march others ran ahead of the scout" 45 to 62 ticks of 190 to 220, the limit a fifth (`aScoutLeadsARaidColumnAlongItsTrailThatStopsShortAttacksTheWorkersAndComesHome`)
- **197** The whole-chain raid test now and then finds a trail point still broken after the column crossed
- **207** The foragers' hurry-in test (`foragersHurryInThroughAYoungMoundsOpenShaftAtAFoe`, which took over from the chicken tests) fails often, alone too: the foragers take too long to get in, or none reaches the bush.
- **211** The gallery seal test flakes, "the soldiers by the break should be shut out by the seal" (`aRaidBreakingIntoAGalleryIsSealedBehindTheSoldiers`)
- **215** The young cathedral test failed once beside others, "stage 5 is not finished: {carve=3, piece=10, reshape=9, soil=3}" (`termitesBuildTheYoungCathedralFromInside`)
- **226** The school test failed once beside others, "tilapia stood still after the hunt" (`theSchoolSwimsOnAfterAHunt`)
- **227** The tilapia breeding test failed once beside others, "stuck at stage 1" (`tilapiaBreedInANestPitAndTheMotherKeepsHerFryInHerMouth`)
- **242** The snail breeding test failed once beside others, "snails stuck: laying true" (`snailsMeetLayAtTheWaterlineAndHatch`)
- **244** The crocodile basking test failed once beside others, "the crocodile has not basked on the sand bank: sand spot none" (`aCrocodileSwimsToASandBankToBask`)
- **251** The bullfrog's leap test fails alone now, "the bullfrog leapt but never came down in the water" (`aBullfrogLeapsIntoTheWaterFromAMonitor`)
- **255** The monitor's mid-climb test (`aMonitorWhoseStepIsBrokenMidClimbFallsBack`) is fixed for the monitor wandering off the test's route (2026-11-25); its other message, "on a move 93 ticks, highest 0.00", is still not explained (review R9-39).
- **298** Two catfish tests flaky under load (`aHungryCatfishHuntsAndSwallowsATilapia`, `aCatfishTakesABarbAndTheSchoolBursts`)
- **315** A second raid, begun right after the first turned home with its scout killed, stood in its muster 25 s (deadline 20 s) (`aRaidWhoseScoutIsKilledOnTheMarchOutTurnsHomeAndNobodyIsLeftOut`)
- **332** `aTadpoleBesideFourFrogsDoesNotBecomeAFifth` failed twice beside others, "5 bullfrogs (4 wanted: no froglet beside the 4)"
- **338** Three breeding tests failed together beside other tests, and the catfish's hidden-barb test failed once alone (`tilapiaBreedInANestPitAndTheMotherKeepsHerFryInHerMouth`, `crocodilesCourtNestAndTheMotherCarriesHerYoungToTheWater`)
- **364** The otters' nose-touch test failed once beside others (`playingOttersTouchNosesAndRestSideBySideWithoutOverlapping`)
- **367** `crocodilesSpawnApartAndBaskTogether` failed beside others
- **420** `antsGoUnderAnOverhangAndOutTheOtherSide` failed beside others
- **424** The lioness stalking test (`aStalkingLionessFreezesWhileAHeadIsUpAndCreepsWhileItIsDown`) failed once beside others: she never began to hunt.
- **430** `anOtterSlidesIntoAPoolAndClimbsOutAndShakes` failed beside others, "the otter never climbed out with its move (swum 786 ticks)"
- **431** Flakes beside other tests in the runs for the grade B fixes of rounds 7 to 10 (`foragersHurryInThroughAYoungMoundsOpenShaftAtAFoe`, `holesTakeTurnsNearFoodFirstAndMoreInTheRain`)
- **436** The test `catfishSpawnOnARainyNightAndScatterEggsOnTheAlgae` failed beside others, stuck at stage 0 with the female not ready
- **437** The test `aCrocodileMotherSeesOffAMonitorFromHerNest` fails now and then beside others
- **438** The test `aCrocodileAfloatClimbsOverAnUnderwaterLedge` fails now and then, "never got over the ledge onto the bank"
- **439** The test `aMonitorWatchesTrailsAndBitesAPlayer` failed beside others, "the monitor never watched the player"
- **440** The test `aQueuedMoundIsGrownAsideThenPutInQuickly` failed beside others, "its dead tree still waits"
- **441** The test `aCalmTermiteNestStandsStillMostOfTheTime` failed beside others, "idle insects walk too much: termite_worker still 73%"
- **442** The test `fishCrowdRoundAHipposDungInItsPool` failed beside others, "0 barbs and 2 tilapia"
- **443** The test `aRaidFromATallDeadMoundStreamsBehindItsScoutAndNeverStops` fails now and then beside others
- **444** The test `aDistichodusBitesOnlyTheOuterEdgeOfHippoGrass` failed beside others
- **445** The test `aScoutOutAsNumbersIsShownWhenAWatcherComesNear` failed beside others
- **446** The test `twoFedOttersPlayAboutAHungryPairDoesNot` fails now and then beside others, "the bout never ended"
- **447** The test `holesTakeTurnsNearFoodFirstAndMoreInTheRain` fails now and then beside others, "with the switch off the colony did not go back to its 2 holes"
- **448** The test `aCrocodileAfloatClimbsOverAnUnderwaterLedge` fails now and then beside others, "the crocodile never got over the ledge onto the bank"
- **460** The dusk raid test failed once beside others, a stung termite left lying at the spot (`aRaidCaughtByDuskAtTheSpotTurnsHomeWithWhatItStung`)
- **465** The half-fed colony's scout test failed once beside others, its find at a place far outside the test (`aHalfFedColonysScoutsPassOverLoneTermitesAndTakeARicherSpotFurtherOut`)
- **468** The test `aTilapiaMotherWithNoRoomKeepsHerEggsUntilThereIs` failed beside others and once alone, "3 fry from 4 eggs with room for all"
- **470** The sand bank test once found no crocodile slide on a bend beside other tests; alone it passes.
- **471** The tree growing round a player's block once missed a day's growth beside other tests; alone it passes.
- **472** The otter once carried its catch but did not eat it on the bank in time beside other tests; alone it passes.
- **474** The tadpole in the dying hippo grass test once did not graze in time beside other tests; alone it passes.
- **475** The away termite foraging test once opened its holes in another order beside other tests; alone it passes.
- **476** In the low mound's raid march test two raiders once stood inside one another a little too long beside other tests; alone it passes.
- **481** The ridge-and-pond raid test sometimes cannot put its dead mound in, because the mound's nest would touch the test's pond. **2026-11-30 (the full run after step 3 of the eagle nest's life, `claude/eagle-nest-life`, 6 servers: 503 of 517 passed beside others):** `aRaidOverARidgeAndRoundAPondRunsEveryStageInItsTimeAndBringsItsPreyToThePile` failed with a new message, "4 raiders out of reach to strike went for one termite at once (at most 3)", then alone 2 of 3; and two other raid tests hit this entry's "no dead mound put in" beside others, `aRaidOutOfSightTakesNoTermiteStandingInFrontOfAWatcher` and `aNearRaidsNumbersTakeTermitesFromTheColonyAndBringThemHome`, both passed alone 3 of 3.
- **484** The away comb test once saw the colony's count of its comb a layer behind the real heaps beside other tests; alone it passes.
- **489** The test of a termite nymph that starves unfed once found the fed one starved too, beside other tests; alone it passes.
- **490** The termite forager walk test once had a worker go into its tunnel and not get home in time, beside other tests; alone it passes. **2026-11-30 (the full run after step 3 of the eagle nest's life, `claude/eagle-nest-life`, 6 servers: 503 of 517 passed beside others):** "a worker took 4342 ticks to get home from the far hole (at most 2400)" beside others; passed alone 3 of 3.
- **495** The test of fish and crabs eating an unguarded frog egg mat once saw the tilapia not nibble in time beside other tests; alone it passes.
- **496** The crocodile's fish-snapping test once found its tilapia drowned before the snap, beside other tests; alone it passes.
- **502** A test of far Matabele raids fails now and then beside other tests because its dead mound is not put in.
- **505** The big raid test now and then fails because nobody licks the hurt raider in time; it passes alone.
- **506** An open-ground raid test once counted more raiders on one termite than the limit beside other tests; alone it passes.
- **518** A hare test sometimes fails when run beside other tests; only the test is affected.
- **521** A crocodile test sometimes fails beside other tests; alone it passes.
- **524** A lion hunt test sometimes fails beside other tests; alone it passes.
- **525** A hippo grass test fails some runs depending on where the test lands in the world; the game is not at fault.
- **527** A lion hunt test sometimes fails beside other tests; alone it passes.
- **532** a lion cub test failed twice among others and passes alone; not a game fault as far as known.
- **536** a raid test now and then finds four raiders going for one termite where three can reach.
- **537** an otter play test now and then sees no roll and tangle when run beside others.
- **542** A young eagle test sometimes fails beside other tests (the bird inside its tree's leaves); alone it passes.
- **543** A lion cub play test sometimes fails beside other tests; alone it passes.
- **545** A lion cub play test sometimes fails beside other tests; alone it passes.
- **547** A tree seedling test failed once while the machine ran two test runs at once; alone it passes.
- **559** A python test sometimes fails beside other tests (the python never notices the player); alone it passes.
- **568** Another python test sometimes fails beside other tests the same way (the python never notices the player); alone it passes.
- **569** A warthog test sometimes fails beside other tests (it eats too little grass); alone it passes.
- **570** A warthog burrow test once found the burrow's chamber lit like day; run again it was dark.
- **573** A cricket test sometimes fails beside other tests (it runs a bit too short a way when touched); alone it passes.
- **577** A crocodile climbing test sometimes fails beside other tests; alone it passes.
- **583** A spider test failed once beside others and passed alone 3 times.
- **587** A buffalo test once found a cow standing a little too near a kill; run alone it passed.
- **593** `RaisinBushTests.anAnimalWalksRoundABush` failed once, "the cow is still on its way"
- **R5-47** The new-land tests set a static fence and read the world's "last" things, the leak BUGS 363 traced a flake to *(code review; not started)*
- **R9-39** The mid-climb tests fail now and then because the monitor's own idle goals take it off the test's route (BUGS 255, 290, 292) *(code review; half fixed)*
