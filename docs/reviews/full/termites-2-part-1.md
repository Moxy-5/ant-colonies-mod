# Termites 2.0 bug search, part 1: every find in full

21 December 2026. Written by the agents, for whoever mends these. The short page is [termites-2-bugs-part-1.md](../termites-2-bugs-part-1.md). Lines are those of the Phase 8 game (P86) unless said otherwise. The checkers refuted none of the 41, so treat "proven" as "read through twice", not as "seen in a game".

## away-1: A forager caught outside when you walk away drops dead of hunger the moment you come back

bug, A, proven, in both, same cause as walking-1

**Where.** AwayLife.java:493-496 (pending), AwayLife.java:512-520 (the frozen loop in tickAway skips pending ones), AwayLife.java:682-692 (cameBack returns false and only calls resumeReturn); WorkerHunger.java:61-78; TermiteWorkerEntity.java:87-89 and 242-248; ReturnWalk.java resume; HiddenTrips.java:293-306 and 325-338

**What happens.** In Termites 2.0 a worker that carries a piece of food, or that has found a plant and not told anyone yet, is no longer counted as home when you leave. It waits, frozen, where it was, so that its trip can go on later. That part is meant. But its hunger clock is a plain 'game time of my last meal', and nothing moves that clock on or feeds the worker while it is frozen. When you come back, the first hunger check sees three days or more without a meal and kills it at once, before it can take a step. Its nestmates, who became numbers, ate normally all that time. In the older game this worker also became a number after a minute and was fed. The same holds for a worker caught on a hidden trip through a gallery with food or a find, and for a Cathedral builder holding a pellet.

**Steps.** 1. A termite colony (version 1) that has had its first comb, at night with foragers out. 2. Walk or fly off so that the land unloads while some foragers are outside with grass or an untold find. 3. Stay away about 40 to 60 real minutes (2 to 3 game days; the limit is 72,000 ticks since the worker's last meal, and that meal may already be up to a day old). 4. Come back. 5. Within about a second each of those workers takes 1,000 starvation damage.

**The player sees.** On returning to a healthy nest with food in its gardens, dead termites lie on the grass around it, each beside a dropped piece of grass. The finds they had made are lost too. It happens again every time you leave at night for a long while.

**Natural colony or scene.** Any version 1 colony, natural daughters included. No special scene is needed.

**Evidence.** pending() is true for a version 1 adult with a SEED load or a foodMap.found entry, for a MEMBER_KEPT_REAL one, and for a Cathedral BUILD_PELLET one. tickAway, foldLongFrozen and foldLoaded all skip pending rows. cameBack removes the row and returns false, after at most resumeReturn(). ReturnWalk.resume only moves the body and never touches hunger. A search of both games for setLastAte/setLastMeal finds no caller on this path (only the numbers coming out, and sandbox scenes). WorkerHunger.tick: hungry = now - lastAte; starvedAfter(72000) leads to hurt(starve, 1000). It only resets the clock when the colony's hunger is off or there never was food. macrotermes.json: starve_after_ticks 72000. HiddenTrips.tickAway keeps pending trips the same way. Guard checked: restsWhileColonyIsFar does not apply to workers, so in land that stays loaded and ticking they walk home by themselves; the fault needs unloaded or non-ticking land. The Phase 2 tests used absences of about 1,250 to 1,400 ticks, far too short to show it. This is not R22-28, which needs a dedicated server stopped beside a nest: this one happens in single player on every long walk away.

**Idea for a fix.** When a pending worker comes back, move its last-meal time on by the time it was frozen, so it is as hungry as when it stopped. Do the same for one coming out of a kept hidden trip. Nothing about its trip, load or behaviour changes.

**The checker.** pending() keeps a version 1 adult with a seed or an untold find out of tickAway, foldLongFrozen and foldLoaded. cameBack (682-692) then only calls resumeReturn and returns false. ReturnWalk.resume moves the body and never touches hunger. WorkerHunger.lastAte is a saved absolute game time. On the first check (tickCount % 20) now - lastAte passes 72,000 and the worker takes 1,000 starvation damage. The only main-code callers that set the meal time are Population.comeOut, eating, and scene setup or tests, so nothing on this path corrects it. HiddenTrips.tickAway keeps pending trips the same way, and the stored body keeps its old lastAte. It needs unloaded or non-ticking land for about 2 to 3 game days, and a colony that has had its first comb. It loses only the workers caught outside, not the colony. The fix (move the clock on by the frozen time) changes no behaviour.

**In the normal game?** Not in the normal game: there every frozen worker becomes a number and is fed. In both Termites 2.0 games.

## away-2: A daughter colony brings in no food at all while the player is away, so it eats its comb and dies out

choice, A, proven, in both, same cause as galleries-2

**Where.** FieldLife.java:486-495 (forageWith), FieldLife.java:549 (forageByTheLand switched off); FoodCycle.java:125 and 143-146 (mode 2); Phase8DaughterBinding.java:131

**What happens.** Colonies founded by a flight run in the mode where a second worker must press the food into the garden. In that mode the number of unseen foragers is set to zero. So while nobody is near, the colony eats its stores as usual and gathers nothing. The young do not grow in unloaded land either. When the comb and tips are gone the workers starve three days later and the queen after five. Parent colonies are better off but also limited: only their big workers gather unseen, only from plants already known, and the older safety net ('forage by the land', added because every far colony once starved in three days) is switched off for them as well.

**Steps.** 1. A flight founds a daughter colony, and it gets its first comb and workers. 2. The player stays more than 80 blocks away, or the land unloads, for roughly a week of game time (about two to three real hours, depending on the stores). 3. The stores run out, nothing comes in, the workers die, then the royal pair.

**The player sees.** You find a young nest, go exploring, and come back to a dead one. The parent colony may shrink during long absences too.

**Natural colony or scene.** Yes for every daughter founded by a flight. The parent half concerns every version 1 food-cycle colony.

**Evidence.** foragers = experiment.processing() ? 0 : min(foragers, secondWorkersInside()); then 'if (foragers <= 0 ...) return false'. The same method serves the skipped-night and unseen-time passes, so those bring nothing either. forageByTheLand now needs experiment == null. Its own comment says that without it far colonies 'brought in nothing, ate its comb in three days and starved, queen and king too'. Meals.tick goes on eating while away (Population.tickAway). Daughter young stand still because uniqueLineageYoung needs isVerifiedDaughter, which needs the nest's middle to be ticking. Before the first comb a daughter is safe, because hunger has not started (hungry_from_first_food). The code comment shows the zero was put in on purpose ('An unseen worker cannot verify a processing handoff'), so this is reported as a choice, but I found no note in the design folder accepting that the colony dies. The Phase 9 plan asks for 'no loss' after ten days away.

**Idea for a fix.** For the owner and Astra: let unseen big workers cut and press known plants at the normal pace (as mode 1 already allows), or stop a daughter's meals while its foraging is stopped.

**The checker.** Phase8DaughterBinding line 131 calls enableProcessing (mode 2). FieldLife.forageWith then sets foragers to 0 and returns before any harvest, and forageUnseen uses the same method. forageByTheLand needs experiment == null. Meanwhile Meals goes on eating the store while away, and workers starve once it is empty and the first comb was had. The zero is deliberate ('An unseen worker cannot verify a processing handoff'), and letting numbers press food is a rule for the designer, so it is a choice. The outcome does go against the Phase 9 plan's 'no loss' after ten days away, so it must be put to the owner and Astra. The time to die out depends on the store and was not measured. Correction: natural daughters exist only in Phase 8. Phase 7.1 has the same line but no flights. Parent colonies use mode 1, where unseen big workers do still forage known plants.

**In the normal game?** Not in the normal game: numbers forage there, with forageByTheLand as the safety net.

## bodies-1: Winged adults that grow up while the player is away never get a body and starve once the player is home

bug, A, proven, in phase8

**Where.** savanna colony/Phase8Development.java:565 (tick, the loop over getNurseryCells); also :559 (feeding only while away), :549-557 (starvation), :473 (away molt makes a waiting record). Cause: framework colony/Nest.java:873 getNurseryCells, NestPlan.kindsFor(1), macrotermes.json nest.max_levels 1

**What happens.** When a winged prince or princess finishes growing while the colony is only numbers, the colony writes down 'this adult exists, give it a body when the land is awake'. On return it looks for an empty floor cell in the nursery room to place it. Termite nests have no nursery room: they have one level, the queen's room, plus garden rooms. The list is always empty, so the body is never made. While the player is home such an adult is also never fed, because the feeding by numbers only runs while away. It dies as a number at most two game days (48,000 ticks) after its last meal. Until then it takes one of the 8 places for winged adults.

**Steps.** 1. Start a Phase 8 household and let it raise a young that will become a winged adult. 2. Go far away (land unloaded, or more than 80 blocks for over a minute) before it finishes growing, and stay until it has eaten its fill and hardened. 3. Come back and stay near. No winged adult appears. 4. After up to 2 game days near the nest it is silently taken off the list.

**The player sees.** Princes and princesses that grew up while they were gone are never there. The colony raises and feeds them, then has no winged adults to fly or to replace a dead queen or king.

**Natural colony or scene.** Every living Phase 8 household or daughter colony that is left alone while a winged young grows up. Today those start only from a sandbox scene. After the joining it is every termite colony.

**Evidence.** Phase8Development.tick: `else if (!away && !adult.issued) { for (BlockPos cell : colony.nest().getNurseryCells(level)) ... issue(...)`. This is the only place a waiting record is issued. Nest.getNurseryCells -> getRoomCells(level, Kind.NURSERY) -> `chamber == null ? List.of()`. NestLayout.of searches only chambers and sideRooms, not gardens. NestPlan.kindsFor: `case 1 -> List.of(Kind.QUEEN)`. macrotermes.json: `"max_levels": 1`, and no species file has a side_rooms entry. Phase8Household.prepare itself demands exactly one room, of kind QUEEN. Feeding is guarded by `away && living == null`. loadedHomeAdult is null for a waiting record, so nurses cannot feed it either. NestLife.growUp calls matureLineage(..., null), which reaches addHome with where == null: 'A distant molt creates the one pending record'. Phase8DevelopmentTests:400 has a fallback (orElseGet pickEggSpot) for an empty nursery list. Found by reading, not run.

**Idea for a fix.** Use the cells the brood really lives in (garden rooms, then the home room, as pickEggSpot does) instead of getNurseryCells, and keep feeding a waiting adult by numbers until it has a body.

**The checker.** A molt as a number (NestLife.growUp -> matureLineage(..., null) -> addHome with where == null) only writes a waiting record. The one place that gives it a body is the loop over nest.getNurseryCells in Phase8Development.tick. That calls getRoomCells(NURSERY) -> NestLayout.of, which looks only in chambers and sideRooms, not gardens. macrotermes has max_levels 1, kindsFor(1) = [QUEEN], and no side_rooms, so the list is always empty. Phase8Household.prepare itself insists on exactly one room, of kind QUEEN. Once the player is home, feeding by numbers is off (it needs `away`), and nurses cannot reach it because loadedHomeAdult is null. It is retired as STARVATION 48000 ticks after its last meal. NestLife.tick also runs growUp while the player is home, so young that are still numbers then hit the same fault. Repair: use the room the brood really lives in, as pickEggSpot does.

**In the normal game?** No. 2.0 code only.

## bodies-2: Winged adults starve when the player is 80 or more blocks away but the land is still loaded

bug, A, proven, in phase8

**Where.** savanna colony/Phase8Development.java:549-563 (tick); framework colony/AwayLife.java:360-399 (foldLoaded)

**What happens.** When no player is near for a minute, the colony becomes numbers even though its land is still loaded. The workers who would feed the winged adults are folded away, but the winged adults stay as real bodies. The feeding by numbers skips any winged adult whose body is loaded. So nobody feeds them, and after 48,000 ticks (2 game days) without a meal the same code kills them by hunger, with food still in the garden.

**Steps.** 1. Have a Phase 8 household with winged adults waiting in the nest. 2. Live about 100 blocks from it, so its chunks stay loaded but you are past 80 blocks. 3. Stay there for up to 2 game days, then walk back.

**The player sees.** The winged adults lie dead or are gone on return, although the garden has food and the rest of the colony is fine. A base built near a mound loses each cohort before it can fly.

**Natural colony or scene.** Any living Phase 8 colony with a player at middle distance. Scene-started today, every termite colony after the joining.

**Evidence.** tick: `if (colony.isHungerOn() && now - adult.fedAt >= larvaStarveTicks()) { if (living != null) { living.hurt(starve, 1000); continue; }` against feeding `if (away && living == null && hungry(now, adult) && counted > 0)`. loadedHomeAdult returns the body whenever it is loaded, alive and owned; it does not ask whether the colony is away. foldLoaded folds and discards the colony's workers and soldiers, but a winged adult is not folded. The only other feeder is FeedLarvaGoal, through homeFeedingBodies, which needs a real worker. Worker meal_interval_ticks is 24000, larva_starve_ticks is 48000, and numbers_when_far defaults to true and is not switched off for macrotermes. Found by reading, not run.

**Idea for a fix.** While away, feed from the numbers whether or not the body is loaded (drop the `living == null` condition).

**The checker.** Phase8Development.tick feeds by numbers only if `away && living == null`. In the ring where land is loaded but no player is near, AwayLife.foldLoaded collects members through ColonyManager.colonyOf, which knows only AbstractAntEntity, eggs, larvae and corpses. TermiteAlateEntity is none of these, so the winged body stays while its nurses are folded away. The only other feeder is the real nurses (SavannaParts:300, homeFeedingBodies). At fedAt + 48000 the same method does living.hurt(starve, 1000). numbers_when_far defaults to true and macrotermes does not switch it off. In a Cathedral household far-story-1 already makes the counted food zero, so this fault decides the outcome in old-shape daughters now, and everywhere once far-story-1 is mended. Read from the code, not run.

**In the normal game?** No. Phase8Development exists only in Phase 8.

## far-story-1: A Cathedral (Phase 8) colony gets no nurse food at all while the player is away: brood, heirs, queen and king starve beside a full garden

bug, A, proven, in phase8, same cause as nest-1

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/FungusGarden.java:587 (counted returns 0 when not here); framework/src/main/java/com/antcolonies/colony/NestLife.java:361,370,401; NestLife.java:252; savanna/.../colony/KingCare.java:120,164; framework/.../colony/QueenCare.java:624-626,652; savanna/.../colony/Phase8Development.java:549-562

**What happens.** When the player is more than about 80 blocks away (or the land is unloaded) the colony lives on as numbers. The royals, the larvae and the winged adults are fed from the fungus tips the colony counts. For a colony with the Cathedral nest that count is fixed at zero the whole time it is away, so nobody is ever fed, however full the garden is. Their hunger clocks keep running: larvae and winged heirs die after 2 game days, the queen about 5 days after her last meal, the king about 6 days after his. Both royals are then recorded as dead, and the succession cannot work while away either (heirs starved, and that code does nothing but time out). Workers live on for a while on old comb, then die of age with nobody to replace them.

**Steps.** 1. Start the Phase 8 household (it calls configurePhase6Trial(true) and hunger is on) and let its garden run normally. 2. Walk more than 80 blocks off, or leave the area so it unloads. 3. Wait 2 game days (young dead), then 6 or more (royals dead). 4. Come back.

**The player sees.** You come home after a week away to a colony with a garden full of food, but no young, no winged adults, and the queen and king fall dead the moment their land loads. The colony then dwindles to nothing.

**Natural colony or scene.** Today only the sandbox: the Phase 8 household is the only non-test place that makes a Cathedral nest. It would hit every colony once the Cathedral becomes the natural nest.

**Evidence.** FungusGarden.counted: `if (colony.nest().phase6Cathedral() && (!here || colony.nest().phase6HasStrandedComb(level))) { return 0; }`. This is the only source for NestLife.nurseFoodLeft (`food.counted(level)`), which gates the queen (line 361), the king (takeNurseFood), the young (line 370) and the winged adults (Phase8Development:559). Guards checked: the hunger clocks do not stop for Cathedral. NestLife.growUp runs one.left()+20 for a parent colony's young; QueenCare.hungerRunsOut and KingCare.hungerRunsOut use the game clock, with only 'colony founding', 'no first food yet', 'nursery full' or 'full meal' as exemptions. Colony.hungerOn is true by default and nothing outside tests turns it off. The founders' body-fat feeding covers only the first batch. macrotermes.json: queen starve_ticks 120000, larva_starve_ticks 48000. The code comment gives the reason for the zero (do not spend an unreachable bed's tips), but the effect goes against the design (docs/DESIGN.md: the numbers feed queen, king and young while away; Phase-9-Opus.md asks for returns after one and ten days). I found no design note accepting this loss. Read from the code, not run.

**Idea for a fix.** Remember at the last look which tips were on reachable beds and count those while away; or stop all hunger clocks of a Cathedral colony while it is away.

**The checker.** FungusGarden.counted returns 0 when `phase6Cathedral() && (!here || ...)`, and `here` is away().isHere. It is the only source for NestLife.nurseFoodLeft, which gates the queen (nurse()), the king (takeNurseFood through KingCare.fedAway) and the young (serveYoung). Phase8Development.tick reads it for the winged adults. The clocks do keep running: growUp adds 20 a second up to 48000, and QueenCare.liveAway and KingCare.liveAway call hungerRunsOut, set starvedAway and confirmRoyalLoss. I found no exemption for a Cathedral, and the household never switches off going away. The comment explains only why cut-off beds are not counted; no design note accepts that everybody goes unfed. Corrections: the queen is spared while the nursery is full, but the unfed young starve first; and in a lineage colony the starved royals are removed on return and do not fall dead in front of the player. Today this is sandbox Cathedral colonies only, later every colony.

**In the normal game?** No. The normal game has no Cathedral line. Phase 7.1 has the same line (FungusGarden:462).

## far-story-2: Workers carrying food or untold news (and soil carriers) are not fed while the player is away, and starve the second he returns

bug, A, proven, in both, same cause as walking-1

**Where.** framework/src/main/java/com/antcolonies/colony/AwayLife.java:492 (pending), 673 (cameBack); framework/.../colony/FoodMap.java:308; framework/.../entity/WorkerHunger.java:61-76; savanna/.../colony/HiddenTrips.java:307-320, 336

**What happens.** Termites 2.0 keeps workers with a load or an untold find as real bodies instead of turning them into numbers, so their trip is not cheated. But then nobody feeds them: the numbers eat, these do not. Their last meal time stays as it was. When the player returns after about 3 game days or more, each one wakes, moves along its route, and its hunger check finds more than 3 days since the last meal and kills it at once. Workers walking hidden in a gallery are caught too: while the colony is away their trip is kept but never finished, so they stay below ground the whole time.

**Steps.** 1. Stand at a version-1 colony at foraging time, with carriers on the way home. 2. Leave so their land unloads (fast travel, portal, death), or walk more than 80 blocks off while some are walking hidden in a gallery. 3. Stay away 3 or more game days. 4. Come back.

**The player sees.** On coming home, the workers that were bringing food in drop dead one after another in the galleries and near the holes, though the garden has food. Each lost one is a worker the colony had paid for; a young colony with five workers can lose its only foragers.

**Natural colony or scene.** Every version-1 colony (Termites 2.0). Those are made only by the sandbox scenes today; the older natural colonies fold these workers and feed them.

**Evidence.** pending() returns true for ADULT with MEMBER_KEPT_REAL, a Cathedral BUILD_PELLET, or foodMap().pendingReturn (carriesFood || found.containsKey). tickAway, foldLoaded and foldLongFrozen all skip pending ones. cameBack for a pending one only calls worker.resumeReturn (which moves the body; ReturnWalk does not touch hunger) and returns false. WorkerHunger.tick: `long hungry = now - lastAte; if (numbers.starvedAfter(hungry)) worker.hurt(starve, 1000)`. Worker starve time is 72,000 ticks. HiddenTrips.tickAway keeps pending trips, and checkInterruptions while away only handles broken galleries, never arrival. Guard checked: the hunger clock is reset only if the colony has never had food. Differs from known R22-28, which needs a server stopped with a player at the nest. Here ordinary leaving is enough. Bodies whose land stays loaded and ticking and who are not hidden can still walk home and eat.

**Idea for a fix.** On return, move lastAte forward by the time the worker was frozen or hidden while away.

**The checker.** Same cause as walking-1 (pending workers are neither fed nor have their meal time moved). It adds one correct extra case: HiddenTrips.tickAway keeps pending trips, and while away only checkInterruptions runs, which handles broken galleries and never an arrival. A loaded hidden carrier therefore stays below ground, unfed, for the whole absence, even at 80 to 190 blocks where the land is loaded. It comes out with its old meal time. The repair must cover hidden travellers too.

**In the normal game?** No, only version 1 colonies have pending workers.

## far-story-3: Winged heirs at home starve if the player stays 80 to 190 blocks away, because the away feeding skips any whose body is loaded

bug, A, proven, in phase8, same cause as bodies-2

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/Phase8Development.java:548-562

**What happens.** In the ring from about 80 blocks out to where land stops being loaded, the colony counts as away: its nurses become numbers and no real nurse is left. The winged adults stay as real bodies. The away feeding only feeds a winged adult whose body is NOT loaded, so in this ring nobody feeds them, and after 2 game days they are killed by hunger. If one was chosen as the next queen or king, the colony's only chance at a new royal pair ends with it.

**Steps.** 1. Have a Phase 8 household with winged adults at home. 2. Build or live 100 to 150 blocks from it for 2 game days. 3. Go back.

**The player sees.** All the winged termites that were waiting in the nest are dead, so there is no flight and no heirs.

**Natural colony or scene.** Phase 8 colonies only (sandbox today).

**Evidence.** `if (colony.isHungerOn() && now - adult.fedAt >= larvaStarveTicks) { if (living != null) { living.hurt(starve,1000); continue; } ... }` then `if (away && living == null && hungry(now, adult) && counted > 0) { ... home.put(id, adult.fed(now)); }`. foldLoaded turns the workers into numbers in this ring (AwayLife 360-398) but winged adults are not folded (ColonyManager.colonyOf does not cover them). TermiteAlateEntity does not feed itself; it is FedByNurses. Today the first finding (food counted as zero while away) also starves them, so repairing only that one would leave this one behind.

**Idea for a fix.** While away, feed by the numbers whether or not the body is loaded.

**The checker.** The same condition as bodies-2: `if (away && living == null && hungry(...) && counted > 0)` skips any winged adult whose body is loaded. foldLoaded takes the nurses but not the winged adults, and living.hurt(starve, 1000) follows at 48000 ticks since the last meal. If a reserved heir dies this way, candidateLost calls failLineageAttempt, so the colony's one chance ends with it. It is right that mending far-story-1 alone leaves this fault behind.

**In the normal game?** No. Phase 8 only.

## galleries-1: Workers caught mid-job when the player leaves are never fed, and starve the moment the player returns

bug, A, proven, in both, same cause as walking-1

**Where.** framework/src/main/java/com/antcolonies/colony/AwayLife.java:492 (pending), :546-549 (tickAway skips them), :686-691 (cameBack keeps the old body); framework/src/main/java/com/antcolonies/entity/WorkerHunger.java:61-75; same cause for hidden travellers in savanna/.../colony/HiddenTrips.java:335-338 and the tickAway skip above it

**What happens.** When the player goes far away, most termites become numbers in the nest, and those numbers go on eating. In a 2.0 colony, some workers are kept as they are until the player returns: a worker carrying grass, a worker who found food and has not told the others, and (in a Cathedral nest) a worker carrying a soil pellet. Nobody feeds these workers meanwhile, but their hunger clock keeps running on game time. If the last meal was three game days ago (72,000 ticks, one real hour) by the time they return, they die in the first second. Food in the nest does not help, because they never get the chance to eat. The load in their jaws falls on the ground.

**Steps.** 1. A 2.0 trial colony has had its first comb, so hunger counts. 2. While workers carry grass or soil, or are out with an untold find, the player leaves quickly (Nether portal, teleport, elytra) and the land unloads. 3. The player stays away 40 to 60 real minutes, depending on when each worker last ate. 4. The player returns. Each kept worker wakes on its old body, keeps its old meal time, and dies at its first hunger check.

**The player sees.** Within a second of coming back, a few workers drop dead with comb in the store, their grass or soil lying beside them. In a young family of three small and two big workers, this can kill the only cutters.

**Natural colony or scene.** Yes, for any 2.0 (version 1) colony left to run on its own, including growth and lineage colonies. Old-style colonies are not affected.

**Evidence.** tickAway folds a frozen insect only if !pending(...), and pending is true for carried seed, a private find, or BUILD_PELLET in a Cathedral. On return, cameBack calls resumeReturn (which only moves the worker along its path) and returns false, so the same body ticks on. WorkerHunger loads the saved lastAte, computes now - lastAte, and if starvedAfter is true it calls hurt(starve, 1000). macrotermes.json has starve_after_ticks 72000. Guards checked: ReturnWalk.resume does not touch the meal time; comeOutOfNest (which feeds) is not called for these bodies; nothing in cameBack or settle resets lastAte; EatGoal cannot win because the hunger check runs at tickCount % 20 with an instant kill. Workers that do fold in keep their meal time and are fed by Meals.tick, so 2.0 introduced the difference. Astra's Phase 2 notes list long-term survival as untested, and the crowd test ran with hunger off. Known bug R22-28 has the same ending but another trigger (a dedicated server stopped with a player at the nest); this one happens in single player with no restart. Found by reading, not by running it.

**Idea for a fix.** Treat the time spent frozen or hidden as fed if the colony had food: when a kept worker comes back after the grace minute, take one counted meal from the store for it (or move its meal time forward by the time away), then let it finish its job. Do the same when a hidden traveller comes out.

**The checker.** Same lines and same cause as walking-1: AwayLife.pending, the skip in tickAway, cameBack returning false, then WorkerHunger.tick. All steps check out, the hidden travellers included.

**In the normal game?** No, only version 1 colonies have pending workers.

## galleries-2: A daughter colony gathers no food at all while the player is away

choice, A, proven, in phase8, same cause as away-2

**Where.** framework/src/main/java/com/antcolonies/colony/FieldLife.java:485-496 and :549; savanna/src/main/java/com/antcolonies/savanna/colony/Phase8DaughterBinding.java:131; savanna/src/main/java/com/antcolonies/savanna/colony/FoodCycle.java:125

**What happens.** A new daughter colony uses the mode in which one worker hands grass to another to be chewed. In that mode the workers who exist only as numbers are never allowed to forage. While the player is away, all workers except the few kept mid-job are numbers. So no food comes in for the whole absence, while the workers, young and royal pair keep eating the comb. Once the comb is gone, the workers starve after three game days, and the royal pair later.

**Steps.** 1. A flight pair founds a daughter colony and it lays its first comb. 2. The player goes away for many game days (a few real hours). 3. The comb runs out and nothing replaces it. 4. The daughter dies out as numbers.

**The player sees.** A daughter nest that was doing well is starving or dead after a long trip, while its parent colony, which may send its big workers out unseen, still brought food in.

**Natural colony or scene.** Every daughter colony founded through the flight scene, once left alone. Parent colonies are not affected.

**Evidence.** Line 489: foragers = experiment.processing() ? 0 : Math.min(foragers, secondWorkersInside()); with 0 foragers the method returns at once. The fallback that feeds far colonies from the land (line 549) needs experiment == null, so it is off too. The day-jump path uses the same forageWith. Phase8DaughterBinding line 131 puts every daughter in the processing mode, and FoodCycle refuses to change mode later. The code comment shows the zero is deliberate (an unseen worker cannot verify a handoff), which is why this is marked as a choice. I found no design note saying daughters should starve when left. How long the comb lasts was not measured.

**Idea for a fix.** The owner and Astra decide what a daughter does unseen. One option is to let its big workers forage as numbers, as the parents' do, when there is at least one other worker inside to do the chewing.

**The checker.** FieldLife.forageWith sets foragers to 0 when experiment.processing() is true and returns, and the by-the-land fallback needs experiment == null. Phase8DaughterBinding.bindSealed calls FoodCycle.enableProcessing for every daughter, and FoodCycle.enable refuses a later change of mode. The zero is deliberate (the comment: 'An unseen worker cannot verify a processing handoff'), and letting numbers forage would change how a daughter eats, so it goes to the owner and Astra. I found no design note that says daughters should starve when left alone. How long the comb lasts was not measured. Phase 7.1 has the same line but no daughters.

**In the normal game?** No, 2.0 only.

## nest-1: A Cathedral colony cannot feed its queen, king, young or soldiers while you are away, so they starve beside a full garden

bug, A, proven, in both

**Where.** savanna FungusGarden.java:587 (counted); reached through framework NestLife.java:361, 370, 399-409, QueenCare.java:625, KingCare.java:120 and 141, Meals.java:186

**What happens.** When you are far from the nest, the colony lives on as numbers. Every away meal of fungus first asks how many fungus tips there are. For the new Cathedral nest the answer is always zero while the colony is away, even with a full garden. So nobody feeds the queen, the king, the nymphs or the soldiers for the whole absence, while their hunger clocks keep running. The fungus itself keeps growing in the count.

**Steps.** 1. Have a living colony with the new nest (growth scene, Cathedral side, or a Phase 8 family). 2. Go more than about 80 blocks away, or let the land unload, with the world running. 3. After about 48,000 ticks without food (40 minutes) the nymphs start to die. Soldiers follow after 72,000 ticks without a meal (1 hour). After 120,000 ticks of wanting food (about 100 minutes) the queen is marked as starved, and the king one meal interval later. 4. Walk back. Both royals die when the nest loads.

**The player sees.** You leave a healthy colony for a couple of hours and come back. The queen and king fall dead, the brood and soldiers are gone, and the garden is full of fungus. The colony's one chance at a new royal pair is used up, or the colony ends.

**Natural colony or scene.** Today only colonies made by the sandbox have the Cathedral mark, but those are ordinary living colonies you can walk away from. It will hit every colony once the Cathedral becomes the normal nest, and it would fail the planned one-day and ten-day absence tests.

**Evidence.** counted(): `if (phase6Cathedral() && (!here || phase6HasStrandedComb(level))) return 0;`. The `!here` part catches every absence. The comment only means to protect an isolated bed. NestLife.nurse, serveYoung and takeNurseFood all need counted() > 0, and so does KingCare.fedAway. QueenCare.liveAway calls hungerRunsOut every second and sets starvedAway (starve_ticks 120000 in macrotermes.json). Guards checked: AwayLife.isHere turns false beyond 64 blocks (80 once near) even when the land is loaded. No trial exemption exists, because keptHere is only set by soak runs. GardenAway.grow still adds tips to the ledger that counted() then hides. isComingBack only delays the death until the colony has settled. The old nest (not Cathedral) uses seenNodules and is fed normally. The succession test only starts from an expired hunger clock and never checks that away feeding works.

**Idea for a fix.** While away, use the tips last seen plus what the ledger owes, as the old nest does. When the colony goes away, remember how many tips lay on beds that could be reached, and count only those.

**The checker.** FungusGarden.counted has 'if (phase6Cathedral() && (!here || phase6HasStrandedComb(level))) return 0', so every absence gives zero. NestLife.nurseFoodLeft, takeNurseFood and nurse, KingCare.fedAway and Meals (soldiers) all go through it, while QueenCare.liveAway and KingCare.liveAway keep running the hunger clocks and set starvedAway (starve_ticks 120,000). Young die at 48,000 ticks. isHere is false beyond 80 blocks even in loaded land, so ordinary walking away is enough. The old nest uses seenNodules and is fed. The comment only means to protect an isolated bed. Reproduction.md asks to compare watched and away runs over equal time, and the plan's away test for one and ten days asks for no loss. Phase 7.1 has the same line. This is the most serious one in this batch: every Cathedral colony loses its king and queen on a long trip. Workers still eat old comb.

**In the normal game?** No, there is no Cathedral nest there and away feeding works.

## nest-2: One fungus bed that cannot be reached stops the garden's bookkeeping for the whole nest, and in a big colony nobody can take fungus any more

bug, A, proven, in both

**Where.** framework NestLedger.java:126-129; Nest.java:444-453 (phase6HasStrandedComb) and 564-577 (phase6WalkableFloor); savanna FungusGarden.java:587, 598-608 and 717-721

**What happens.** The new nest counts a garden bed as reachable only if it has a full block over it and an open walk to the shaft. If one bed with fungus fails that test, the colony stops settling what the hidden workers have eaten, for all six gardens. Counted meals of fungus also drop to zero. As the hidden workers go on eating old comb, the unpaid amount grows. Once it is as big as the thinnest bed, every nurse is refused fungus from every bed, including the healthy ones.

**Steps.** 1. Have a Cathedral colony with more than 50 termites, so some live as numbers. 2. Dig down to look into a garden and leave a ladder, torch, trapdoor or slab in the roof block right over a bed with fungus. Or put a cobblestone in a garden doorway. 3. Workers do not repair it, because they only close open air, plants and fluids, and cannot dig stone. 4. Within about a day the hidden workers owe at least one layer. From then on nurses walk to the fungus and come away empty.

**The player sees.** The gardens look fine and nurses walk to them, but the queen, king, nymphs and soldiers are no longer fed and die over the next days. One block in one room did it.

**Natural colony or scene.** Sandbox Cathedral colonies today, and any natural colony once the Cathedral is the normal nest. Below about 50 termites only the counted meals and the bookkeeping stop, and real nurses can usually still feed.

**Evidence.** NestLedger.apply returns before addToStore, applyNurseFood, applyAges and takeFromStore while phase6HasStrandedComb is true. That check goes over every garden cell and is true for a single unreached bed. phase6WalkableFloor needs phase6FullFace(cell.above(), DOWN), which a ladder, torch or trapdoor does not give. Numbers eating comb go through FoodStore.eatForNumbers, which adds to the ledger's debt. takeFoodAt then returns EMPTY when unsafeSupport is true (any bed with layers <= owed), or when debt < 0 and a bed is stranded. Guard checked: NestWalls.isOpen treats only air, replaceable blocks and fluids as a leak, so these blocks are never sealed over. A hole left as plain air is sealed and heals. Design check: Underground.md says closing the door to G6 'isolates that room' and to preserve its stranded comb. It does not say the other gardens should stop. For later: the gallery planner (GroundReader.mayDig) keeps out of room cells but not the layer right above them, so a gallery dug over a far garden could cause the same thing without a player. Galleries are switched off in today's trial scenes (Galleries.java:114), and I did not prove that such a route gets picked.

**Idea for a fix.** Leave only the unreachable beds out of the counting and settling. Keep paying from and counting the reachable beds, and hold back only an amount the reachable beds cannot cover.

**The checker.** Nest.phase6HasStrandedComb is true for one single unreached bed. NestLedger.apply then returns before addToStore, applyNurseFood, applyAges and takeFromStore, for every garden. FungusGarden.counted returns 0. Hidden workers still eat (WorkerFood.eatForNumbers, then FoodStore.takeCounted, then ledger.addStore(-1)) as long as oldKnown() is above 0, so storeTakenOff grows. FungusGarden.unsafeSupport is anyMatch(layers <= owed) over all beds, so takeFoodAt gives nothing from any bed. phase6WalkableFloor needs a full face above, which a ladder, torch or trapdoor lacks. NestWalls.isOpen treats only air, replaceable blocks and fluids as a leak, so the termites never seal it. Underground.md says a closed door isolates that one room and its comb is preserved; it does not ask the other gardens to stop. It needs a player's block in the wrong cell and workers living as numbers, so it is uncommon, but it can kill a big colony.

**In the normal game?** No, Cathedral code only.

## save-story-1: A young daughter colony whose founding was interrupted by leaving and restarting never lays another egg

bug, A, proven, in phase8

**Where.** framework/src/main/java/com/antcolonies/colony/QueenCare.java:270, QueenCare.java:295, QueenCare.java:704

**What happens.** A new daughter pair lays its first five eggs one by one, only while a player is near. After a save is loaded, the queen compares the time her next egg was due (or, if none was planned yet, the time the pair moved in) with the time now. If more than one minute has passed, she decides an old egg 'could already have hatched' and refuses to lay. Nothing takes that refusal back during play, even though her nursery was just checked and found properly empty. The rule is meant for a torn save after a crash, but it also hits an ordinary save where the player was simply away.

**Steps.** 1. A winged pair founds a daughter nest. 2. Before all five eggs are laid (about 100 seconds), go more than 80 blocks away, or have the pair settle while you are already that far off, so that she has laid nothing. 3. Save, close and open the world at any time before going back. 4. Return to the nest more than about a minute of game time after the egg was due. 5. Wait: no egg comes.

**The player sees.** The king and queen sit in their closed room for ever, with no eggs or workers and no death. If one to four eggs were laid before leaving, the colony starts with only those. The log says '[phase8-clutch] daughter ... held at 0: old saved ordinal could already have hatched'.

**Natural colony or scene.** Every daughter colony runs this code. Today daughters exist only in the guided flight and founding scenes; once Termites 2.0 is joined every naturally founded daughter would.

**Evidence.** validateDaughterClutch (704) sets daughterReloadedAtDue = nextFoundingEgg, or birth().boundAt() when none is set, on every load. While away nothing moves on: raiseFoundingBatch returns early for a daughter unless isHere, and liveAway skips daughters (line 577, !hasDaughterBirth()). Back in range, layDaughterFoundingEgg gets witness ABSENT, then line 270 tests now - daughterReloadedAtDue >= hatchTicks (1200 in macrotermes.json) and returns false. daughterReloadedAtDue is cleared only at line 280, inside a successful lay, and moved only when a matching body is found (line 266). isSpent needs eggsLaid >= 5, and royalsGetHungry is false while founding, so the pair neither starves nor starts a rescue batch. The only way out is another reload within 1200 ticks of the newly planned egg. The normal save is not torn: colony data and entities are saved in the same tick. Not in the known lists or design notes I searched.

**Idea for a fix.** When the nursery is complete and the witness is ABSENT, hold only if the save is really torn (for example the colony record and the queen's own saved body disagree on eggs laid). Or save the moment the colony went out of range, and do not count time when nobody could lay.

**The checker.** QueenCare.validateDaughterClutch sets daughterReloadedAtDue to the due time, or to boundAt, on every load. While away nothing moves it: raiseFoundingBatch returns early for a daughter unless isHere, and liveAway skips daughters. Back home the next egg is ABSENT, and oldDaughterClutchCouldHaveHatched is true once 1,200 ticks (hatch_ticks) have passed since that time, so layDaughterFoundingEgg holds. The hold never moves nextFoundingEgg, and daughterReloadedAtDue is cleared only by a successful lay. isSpent needs all five eggs laid and royalsGetHungry is false while founding, so the pair sits there for ever. It also happens near the nest if the pair settled more than a minute before the save without an egg planned. The guard is meant for a save torn by a crash, and an ordinary save sets it off. I found no design note that asks for it.

**In the normal game?** No, daughters exist only in Phase 8.

## save-story-2: A Cathedral colony feeds nobody while the player is away, so king, queen and young starve beside a full garden

bug, A, proven, in both, same cause as far-story-1

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/FungusGarden.java:587, framework/src/main/java/com/antcolonies/colony/NestLife.java:362, framework/src/main/java/com/antcolonies/colony/QueenCare.java:612, savanna/src/main/java/com/antcolonies/savanna/colony/KingCare.java:141

**What happens.** While the player is away the colony lives on as numbers, and nurses feed the queen, king and young from the counted fungus food. For a Cathedral nest the count always answers zero while away. The hunger clocks keep running, so after enough time the queen, the king and the young are marked as starved although the garden had food when the player left.

**Steps.** 1. Have a colony in a Cathedral nest that has had its first fungus comb. 2. Go more than 80 blocks away, or into another dimension, and stay there. 3. Unfed young starve after about 40 minutes of game time, the queen about 100 minutes after she stops being full, the king about 2 hours after his last meal. 4. Go back.

**The player sees.** The player comes back from a long trip to a healthy Cathedral with a stocked garden, and the queen and king drop dead at once; the young are gone. The colony ends.

**Natural colony or scene.** Only colonies marked as Cathedral, today the growth-cathedral trial. The Cathedral is noted as the decided shape, so every colony would run it once joined.

**Evidence.** counted(): 'if (phase6Cathedral() && (!here || phase6HasStrandedComb)) return 0'. NestLife.nurse, takeNurseFood and nurseFoodLeft all go through counted(), as do KingCare.fedAway and serveYoung. QueenCare.liveAway line 612 and KingCare.liveAway set starvedAway when the clock runs out (queen.starve_ticks 120000, worker.meal_interval_ticks 24000, larva_starve_ticks 48000 in macrotermes.json), and queenStarves()/starves() then return true on return. Guards checked: AwayLife.keptHere is only set by the soak runs, no phase6 test exists in AwayLife.isAway/farCounts, QueenCare or KingCare, and hunger is not paused. The queen is spared only while the nursery is full, but unfed young starve first. The comment explains the guard for a cut-off bed ('do not let abstract care spend an isolated bed's tips'), not that nobody eats. I found no note accepting it. The same line is in the Phase 7.1 diff.

**Idea for a fix.** While away, count the tips on beds that were reachable at the last look (remember that number on leaving) and leave out only the cut-off ones, or pause the hunger clocks while no food may be counted.

**The checker.** The same line and the same chain as far-story-1: FungusGarden.counted returns 0 for a Cathedral while away, nurseFoodLeft is then 0 for everyone, and the hunger clocks in NestLife.growUp, QueenCare.liveAway and KingCare.liveAway run on. Phase 7.1 has it too. Its remark 'drop dead at once' holds for a Cathedral without a lineage; in a Phase 8 lineage colony the royals are removed on return.

**In the normal game?** No. 2.0 only, in both Phase 8 and Phase 7.1.

## save-story-4: Winged termites waiting at home starve when the player is 80 to 190 blocks away, though there is food

bug, A, proven, in phase8, same cause as bodies-2

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/Phase8Development.java:559, Phase8Development.java:549

**What happens.** With the player more than 80 blocks off but the nest still loaded, the nurses are turned into numbers and leave the world. The winged termites are not: they stay as real bodies. The away feeding only serves a winged termite whose body is not in the world, and no real nurse is left to feed it. Its hunger clock runs on until the game kills it.

**Steps.** 1. Grow a colony until winged termites wait for their flight. 2. Work or live 80 to 190 blocks from the mound at normal simulation distance, so the land stays loaded but the colony counts as far. 3. Stay there for 20 to 40 minutes. 4. Go back.

**The player sees.** All winged termites (up to eight) are dead or gone, although the garden still had food. The colony loses its flight and any chosen replacement king or queen. If the player had gone further, so that the land unloaded, they would have been fed and lived.

**Natural colony or scene.** Any colony that has raised winged termites and has a player at middle distance. Only scenes today, natural once 2.0 is joined.

**Evidence.** Line 559: 'if (away && living == null && hungry(...) && counted > 0)' is the only away feeding of home adults. living is the loaded body, which stays because AwayLife.frozenOf and ColonyManager.colonyOf do not cover TermiteAlateEntity, so foldLoaded never takes it. Line 549 then does living.hurt(starve, 1000) at larva_starve_ticks 48000 since the last meal; they get hungry at 24000. The only other away feeding hook, NURSE_FEEDS, is plugged by the king alone (SavannaParts:60). Real nurses feed them through the soldiers' Castes list (SavannaParts:300), but foldLoaded folds every nurse no player can see. macrotermes.json does not switch off numbers_when_far (default true).

**Idea for a fix.** While the colony is away, feed every home adult from the counted food whether or not its body is loaded; the meal time is already kept in the colony's record, not in the body.

**The checker.** The same line and cause as bodies-2 (Phase8Development.tick, `living == null` in the away feeding, while foldLoaded removes the nurses). The time given is right: between about 24000 and 48000 ticks after the colony goes away, depending on the last meal. One limit: in a land-unloaded absence the winged adults are fed only if the nest is not a Cathedral, because of far-story-1.

**In the normal game?** No. Phase 8 only.

## walking-1: Workers left out in the field while the player is away for about an hour or more starve on the spot when the player comes back

bug, A, proven, in both

**Where.** framework AwayLife.java:492 (pending), AwayLife.java:684-691 (cameBack), framework WorkerHunger.java:61-76, savanna ReturnWalk.java:145-190, savanna TermiteWorkerEntity.java:238-245

**What happens.** Before Termites 2.0, a worker whose land was unloaded for more than a minute became one of the colony's numbers. The numbers eat from the store while you are away. Termites 2.0 keeps some workers out of that on purpose, so their trip can go on when you return: every worker carrying cut food, every worker with a find it has not yet told of, and Cathedral workers holding a soil pellet. Their bodies wait frozen in the unloaded land. Nobody feeds them, but their hunger clock is the world's clock and keeps running. When the land loads again, the code moves the worker along its way home and leaves the last-meal time as it was. Its next hunger check, within a second, finds three days without food and kills it.

**Steps.** 1. At night, stand by a termite colony (version 1, with comb in store) while workers are out cutting grass or have just found new plants. 2. Walk or fly far enough that the chunks unload. 3. Stay away in the same world for 48,000 to 72,000 ticks (40 to 60 minutes, two to three game days), depending on when each worker last ate. 4. Come back. The frozen workers load, get their ReturnWalk step, and starve within about 20 ticks. No server restart is needed.

**The player sees.** You come back from a trip and the termites that were outside drop dead together round the nest, with their grass beside them and plenty of comb in store. The colony loses those workers, and finds they had not reported are forgotten. It can happen again after every long trip. After 30 minutes or more away, some of them walk at half speed.

**Natural colony or scene.** Natural behaviour, not a scene script: any version 1 termite colony that forages, including the grown Phase 8 household. Version 1 colonies are today created by the trial setups, so it reaches every colony once the games are joined.

**Evidence.** AwayLife.pending() returns true when foodMap().pendingReturn(id, carriesSeed) is true (version 1 and carrying food, or found.containsKey(worker)), or for a Cathedral BUILD_PELLET load. tickAway, foldLoaded, foldLongFrozen and foldInStray all skip pending workers, so none of them is ever counted in or fed. cameBack, for a pending worker, only calls worker.resumeReturn(...) and returns false. ReturnWalk.resume moves the body and never touches hunger. WorkerHunger.tick computes hungry = now - lastAte and calls worker.hurt(starve, 1000) once starvedAfter is true. The Macrotermes file has starve_after_ticks 72000, slow_after_ticks 36000 and meal_interval_ticks 24000. lastAte is only reset when the colony has never had food. Guards checked: the only production callers of setLastAte are setLastMeal (used by Population when it brings out a number) and test helpers. EatGoal cannot help, because it refuses a worker with full jaws and the check comes within a second. Astra's Phase-2-distance.md tested absences of only about 1,250 to 3,900 ticks and says 'No claim about typical survival'. Related to open R22-28, but not the same: that one needs a dedicated server stopped with a player at the nest and says single player is safe. This is a new route opened by the pending rule, with an ordinary trip in single player. I read this from the code and did not run it.

**Idea for a fix.** In the pending branch of cameBack, treat the frozen time as not lived for hunger, as the numbers would have been fed: move the last-meal time forward by the time frozen, for example setLastMeal(min(now, lastMeal + elapsed)). The trip, the load and the unreported find stay as designed. The same line would cover R22-28 if used for every unfolded body that returns.

**The checker.** AwayLife.pending is true for a version 1 worker with cut food or an untold find, and for a Cathedral soil carrier. tickAway, foldLoaded, foldLongFrozen and foldInStray all skip such workers, so they never become numbers that eat. cameBack only calls resumeReturn and returns false. ReturnWalk.resume moves the body and never touches the meal time. WorkerHunger.tick then takes now - lastAte and does hurt(starve, 1000) from 72,000 ticks. The only setLastMeal in running termite code is in Population.comeOut, which these bodies do not pass through. EatGoal cannot help with full jaws. Phase 7.1 has the same code. The Phase 2 design notes want the trip kept, and say nothing of workers starving. Moving the meal time forward changes no behaviour, so it is a bug. If the store really was empty while away, the repair should not feed them for free. R22-28 is a different trigger (server stopped at a nest).

**In the normal game?** No. In C:/Ant Mod cameBack folds every worker frozen longer than a minute into the numbers, which eat. Only the known R22-28 remains there.

## bodies-3: Queen, king or winged adult of a colony that died out while unloaded stand frozen for ever

bug, B, proven, in phase8

**Where.** savanna colony/Phase8Trial.java beforeRoyalTick (`if (!active(colony)) return stamp == null`); entity/TermiteQueenEntity.java and TermiteKingEntity.java tick(); colony/Phase8Development.java retireUnownedBody; framework entity/AbstractAntEntity.java backFromFrozen (~2595-2615); colony/ColonyManager.java:245

**What happens.** If a Phase 8 colony starves out while its land is unloaded, the colony is removed but the royal bodies are still saved in the chunk. When the land loads, each body asks whether it belongs to a living colony, gets 'no', and skips its whole tick. The older repair that lets such a leftover royal die and leave a body sits inside the tick that is skipped. A winged adult left the same way is also kept motionless, because the check that removes it stops when the colony is gone.

**Steps.** 1. Have a Phase 8 household with too little food. 2. Go far away until it dies out as numbers. 3. Come back and open the royal chamber. 4. Hit the queen or king.

**The player sees.** A queen and king that do not move, breathe or age in a dead nest. If killed they stay standing and never disappear, because even the dying part of the tick is skipped.

**Natural colony or scene.** Living Phase 8 households and daughters that die out while away. After the joining, any such termite colony.

**Evidence.** Queen and king tick: `if (level() instanceof ServerLevel server && !Phase8Trial.beforeRoyalTick(...)) return;` comes before super.tick(). beforeRoyalTick returns `stamp == null` when the colony is not active, and lineage royals carry a saved stamp, so it is false every tick. backFromFrozen is reached only from AbstractAntEntity.tick, after super.tick(). ColonyManager.colonyEnded records endedAway for exactly these ('a late stamped body cannot refound') but nothing clears the body. The join check does not cancel it, because the colony is null. retireUnownedBody returns when state == null, and TermiteAlateEntity.tick then returns before super.tick. Found by reading, not run.

**Idea for a fix.** If the stamp is valid and the colony is in endedAway with no living colony of that id, let the body go through the existing leftover-royal path (starve and leave a body) instead of returning.

**The checker.** ColonyManager.tickColonies ends a colony that died out while away and records it in endedAway. When the saved royal loads, beforeRoyalTick does `if (!active(colony)) return stamp == null`. The colony is null and the body carries a stamp, so it returns false and the queen's and king's tick() return before super.tick(), every tick. The existing repair for this case (AbstractAntEntity.backFromFrozen, endedAway -> starve) sits inside the skipped tick, so it never runs. tickDeath is skipped too, so a killed one never goes away. For a winged adult, ownsBody is false and retireUnownedBody returns at `state == null`, again before super.tick(). None of the join handlers (LineageArrivals, SavannaEvents, the sandbox session's retired list) removes them. The 'no corroborating generation' comment shows that holding an unknown body still is meant, so that it cannot found again. But here endedAway is positive proof that the colony is gone. One correction: by then both royals are already recorded as dead, so nothing living is lost. What remains is statues.

**In the normal game?** No. In the normal game backFromFrozen clears the leftover royal (R5-24).

## far-story-4: A daughter colony's first young starve if the player stays 80 to 190 blocks away for 2 days

bug, B, proven, in phase8

**Where.** framework/src/main/java/com/antcolonies/colony/QueenCare.java:577, 342-345; framework/src/main/java/com/antcolonies/colony/NestLife.java:249-262; framework/.../colony/Brood.java:668-678

**What happens.** A new daughter nest has no workers yet, so its royal pair feed the first young from their own body fat. For daughters this feeding is switched off whenever the colony counts as away. In unloaded land the young's hunger stands still too, so nothing is lost. But 80 to 190 blocks from the player the land is still loaded: the feeding is off while the hunger clock runs, and after 2 game days every larva is dead.

**Steps.** 1. Let a pair found a daughter nest and lay the first clutch. 2. Go 100 to 150 blocks away, so the nest stays loaded. 3. Stay 2 game days or more and return.

**The player sees.** The new royal pair sits in its chamber with dead young and no first workers, and the new colony never gets going.

**Natural colony or scene.** Daughter colonies only, made in the sandbox flight arena today. Also needs the player in the ring for 2 days.

**Evidence.** QueenCare.liveAway: the founding block, including `if (raising && ...) feedInside(young)`, runs only when `!colony.brood().hasDaughterBirth()`. raiseFoundingBatch returns false for a daughter when `!colony.away().isHere(level)`. NestLife.growUp skips a young one only when uniqueLineageYoung is false; for a daughter that depends on isVerifiedDaughter, which is true while its centre is loaded and ticking. So `one.left()+20` runs on to larva_starve_ticks (48,000) and the row is removed. There are no nurses, so NestLife.nurse does nothing. The standing-still clock in unloaded land shows what was intended.

**Idea for a fix.** Stop a daughter's young hunger clock whenever its founders' feeding is off (not here), not only when the land is unloaded.

**The checker.** QueenCare.liveAway feeds founders' young only when !hasDaughterBirth(), and raiseFoundingBatch returns for a daughter when !isHere. NestLife.growUp adds 20 to the hunger clock whenever uniqueLineageYoung is true, which for a daughter means its centre is loaded and ticking. That is so in the ring beyond 80 blocks, up to the simulation distance. There are no nurses yet, so all larvae go at 48,000 ticks. In unloaded land the clock stands still, which shows the pause was intended. Lowered to B: the colony is not simply finished. With all five eggs laid and no young left, startSecondBatch gives the pair its two-egg rescue batch when the player returns, and with fewer laid she lays the rest. If the game was also restarted, save-story-1 can block that. Stopping the clock while the founders cannot feed changes no behaviour.

**In the normal game?** No. Ordinary founding colonies are fed by the founders while away.

## far-story-5: The one chance at a new royal pair always runs out if nobody is near

choice, B, proven, in phase8, same cause as lineage-3

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/Phase8Trial.java:155-166

**What happens.** When both royals are dead the colony has one timed chance to raise a new pair from its own young. While the player is away the game does nothing for that chance except let its time run out. So if the second royal dies while you are away, or you leave before the new pair has settled, and you stay away past the deadline, the colony is doomed even with healthy heirs at home.

**Steps.** 1. Both royals die (or the second one dies) in a Phase 8 household that has heirs. 2. Be more than 80 blocks away until the deadline has passed (one brood cycle, at least 2 game days). 3. Return.

**The player sees.** The heirs are standing in the nest but never become queen and king, and the colony slowly dies out. Had you stayed, it could have recovered.

**Natural colony or scene.** Phase 8 colonies only (sandbox today).

**Evidence.** tickSuccession: `if (now >= attempt.dueAt()) { colony.failLineageAttempt(level); return; }` comes before `if (away || colony.away().isAway(level) || !level.isPositionEntityTicking(center)) return;`. Royal-succession.md says reloading must not restart the deadline, but also says to repeat the comparison while away and check for premature abandonment, so whether the clock should run with nobody there is the owner's and Astra's call.

**Idea for a fix.** Either let the numbers choose and settle a pair while away, or pause the deadline while away. Both keep the one attempt.

**The checker.** Phase8Trial.tickSuccession fails the attempt at `now >= attempt.dueAt()` before the line `if (away || isAway || !isPositionEntityTicking(center)) return;`. While away, only the deadline runs and no pair can be chosen or settled. Royal-succession.md says reloading must not restart the deadline, and also says 'Repeat while away. Check for ... premature abandonment'. It does not say whether the clock should run with nobody there. Changing that changes how often colonies recover, so it is for the owner and Astra.

**In the normal game?** No. Succession exists only in Phase 8.

## lineage-1: Changing a termite brood number in an update freezes every colony that lost its king or ever got a new royal pair

bug, B, proven, in phase8, same cause as saving-2

**Where.** Colony.java:1261-1272 (validateRoyalLineageIncumbents), called from Colony.load at Colony.java:1319; Brood.java:1126-1129; ColonyManager.java:425-429

**What happens.** When the world opens, the game checks how long the queen's fertile time and the heirs' deadline were when they were saved. It compares them with the lengths worked out from today's species file. If hatch time, nymph meal size, founding feeding interval or nymph starving time has changed since the save, the two no longer match. The colony is then called contradictory and is not loaded. The heirs' record stays in the save after a successful succession, so a healthy colony that replaced its royals long ago is hit as well. A lineage egg saved with more time left than the new hatch time is refused in the same way.

**Steps.** 1) In a lineage trial scene, kill the king only, or let both royals die and a new pair take over. 2) Save and quit. 3) Install a version, or a data pack, where hatch_ticks, larva_meal, larva_starve_ticks or the founding feed_interval_ticks in macrotermes.json differs. 4) Open the world again.

**The player sees.** The whole colony stands still like statues: no eggs, no food, no work, every time the world is opened. The log says 'a saved colony could not be read and is kept as it was'. The save is kept, so putting the old numbers back brings the colony back.

**Natural colony or scene.** Only colonies in the prepared lineage and lineage-flight trial scenes have this record today. It would reach every natural colony once Phase 8 is switched on for them.

**Evidence.** fertilitySame = kingDiedAt==NO_TIME || fertilityEndsAt-kingDiedAt == lineageBroodCycleTicks(). deadlineSame = attempt==null || dueAt-startedAt == lineageAttemptTicks(). If either is false it throws 'Contradictory royal lineage record'. Both lengths are computed live from profile() at Colony.java:199-206 (1200 + 5*200 = 2200, and max(2200, 48000)). RoyalLineage.restored (262-270) copies startedAt and dueAt into a permanent RESTORED attempt, so the check never lapses. ColonyManager.load catches the exception and moves the row to `unread`. ModEvents.beforeColonyMemberTick (35-50) then cancels every member's tick through inactiveVersion. Guards checked: I found no saved copy of the lengths, no version step and no tolerance. It does nothing while the numbers stay as they are today.

**Idea for a fix.** Do not compare with the current species file. Only check that the saved times are in a sensible order, or save the two lengths beside them. For an egg, shorten the remaining time to the new hatch time instead of refusing it.

**The checker.** Colony.java 1261-1272: fertilitySame and deadlineSame compare saved spans with lengths computed from the current profile (199-206). A mismatch throws, ColonyManager.load puts the colony in 'unread', and its members stay inert. RoyalLineage.restored (262-270) copies startedAt and dueAt into a permanent RESTORED attempt, so the check never lapses. No saved copy of the lengths, no tolerance and no version step exists. Lowered from A because it is dormant today: it needs a changed species number or data pack, and the save is kept unharmed.

**In the normal game?** Not in the normal game; only Phase 8.

## lineage-3: The heirs' two-day deadline keeps running while the player is away, though they cannot take over then

choice, B, proven, in phase8, same cause as far-story-5

**Where.** Phase8Trial.java:153-168 (tickSuccession)

**What happens.** After both royals are dead the colony gets one attempt of 48,000 ticks, two game days. While nobody is near, the attempt can still run out, but no heirs can be chosen and no new pair can move in. A colony with healthy grown heirs at home therefore fails just because the player was elsewhere.

**Steps.** 1) In a lineage scene with young or grown winged heirs at home, let both royals die. 2) Go far enough away that the nest's land unloads, and stay away for more than two game days (about 40 minutes). 3) Come back.

**The player sees.** The heirs are alive in the nest, but no new queen and king ever come and the colony dwindles. If the player had stayed, the same colony could have recovered.

**Natural colony or scene.** Only the lineage trial scenes today. It would apply to natural colonies once succession is switched on for them.

**Evidence.** tickSuccession checks `now >= attempt.dueAt()` and calls failLineageAttempt BEFORE the line `if (away || isAway || centre not ticking) return;`. Reserving candidates and promote both sit after that return. A FAILED attempt is never reopened for the same generation. Royal-succession.md says that reloading must not restart the deadline and that the comparison should be repeated while away. A comment in LineageArrivals says the original deadline still runs. So the running clock looks intended, which is why this is a choice. The design does not say that being away should decide the outcome.

**Idea for a fix.** Ask the owner. One option: if two complete heirs are at home when the time runs out while away, let the colony settle the pair on the player's return instead of failing it.

**The checker.** Phase8Trial.tickSuccession checks now >= attempt.dueAt() and calls failLineageAttempt before the 'away or centre not ticking' return. It also runs while away, through KingCare.tickSuccessionAway. Reserving heirs and promote come after that return. A FAILED attempt is not reopened for the same generation (openAttempt). Royal-succession.md says reloading must not restart the deadline, so the running clock is meant. Whether an absence should decide the outcome is for the owner.

**In the normal game?** Not in the normal game: succession exists only in Phase 8.

## mound-1: The Cathedral mound stops for good at stage 4 of 13: a wall started through a side window can never get its second pellet

bug, B, proven, in both

**Where.** Mound.java:933-942 (phase6OpenWindow), BuildMoundGoal.java:279-283 (place), TermiteTunnelBlock.java setWindow and opensToward, Mound.java:478 and 527 (no stall skip for the Cathedral). In Phase 7.1: Mound.java:933

**What happens.** A mound block takes five pellets. The builder sits in a tunnel in the wall, bites a window in its side and presses the first pellet outside. That thin first layer closes the window, as it should. For the second pellet the game asks for the window to be opened again, but a window may only open to empty air, and the first layer is now there. Phase 8 has a repair for this ('paid face'), but only for windows in the tunnel's roof. For a window in the side the answer is always no. The worker waits 30 seconds, gives up, and the next one tries the same block. The Cathedral rule also says a stage must be completely finished before the next begins, so the mound never grows again. In Phase 7.1 even the roof repair is missing, so it can also stop at the first roof block over a tunnel.

**Steps.** 1. A Phase 8 family grows and earns stage 4 of its mound. 2. The plan widens the foot by building five blocks sideways out of tunnels in the first ring: (0,0,-2), (-2,0,0), (2,0,0), (0,0,2) and (2,0,-1) from the entrance. 3. Each gets one layer. 4. Every later pellet for them is refused, on every try.

**The player sees.** A small stump about 5 blocks wide that never becomes the 13-block Cathedral, with thin slabs of wet soil round its foot. Termites press at nothing for half a minute and walk off. Diggers keep fetching soil the mound cannot use, so pellets are dropped.

**Natural colony or scene.** Yes. Both Phase 8 parent colonies hit it by themselves in the long field run. It needs no player.

**Evidence.** Code: phase6OpenWindow calls setWindow, which returns false when the cell beside has any collision shape (one layer is 4 pixels high). The rescue branch then returns false when side != Direction.UP. place() returns at once when 'trial && !open'. checkedPress also refuses a tunnel press without a window. mayUseFallbacks is false for the Cathedral, so building from outside is ruled out. The old mound did not have this fault: when setWindow failed it simply added the layer. Measured: the field run in C:/p86-stuck/build/stuckC/1/logs/latest.log (seed 1701, 240,000 ticks) has 'gave up on spot ... still a spot: true, reach INSIDE' about 65 to 70 times for each of these five blocks, in both parent colonies, from about tick 100,000 to the end. Each time the termite stood in the tunnel right beside the block. Astra's own build list (mound-study/construction.trace, lines '4 SOIL') names the same five blocks, worked from the same five tunnels, as the only five placed sideways in stage 4. The test phase6MatureJobsFromInside never covers a second layer through a side window. I did not read the final block states, so the one-layer slabs come from the code, not from a look at the world.

**Idea for a fix.** Let the 'paid face' rescue work for any side a tunnel can open to, not only the roof: check and reopen toward tunnel.relative(side). ownsWorkFace must then look at the block on that side instead of tunnel.above(), and ownRoofSlit and closeTrialWindow need the same change. Carry the finished repair into the joined game. No behaviour changes: builders do what the design describes. Test it by letting one worker put five pellets into (2,0,0) from (1,0,0).

**The checker.** TermiteTunnelBlock.setWindow returns false as soon as the cell beside has any collision shape, and one layer of mound soil has one. In Mound.phase6OpenWindow the 'paid face' rescue then returns false when side != Direction.UP, so BuildMoundGoal.place returns on every later try ('trial && !open'). MoundReach only lets a channel worker work through that window. The Cathedral has no outside fallback and no stall skip, and isStageDone still sees the unfinished layer as a SOIL job. The log in C:/p86-stuck/build/stuckC/1/logs/latest.log has 705 'gave up on spot' lines. About 66 to 71 of them fall on each of the same five sideways cells in both colonies, with the termite in the tunnel beside the cell and 'still a spot: true', up to the end of the run. I could not check the final blocks, because the saved world was cleared when the run ended; the one-layer state comes from the code. Phase 7.1 lacks even the roof rescue, so there every direction fails.

**In the normal game?** Not in the normal game: the old mound just adds the layer when the window cannot be opened.

## mound-2: One foreign block where the Cathedral plans a tunnel stops the mound for good

bug, B, likely, in both

**Where.** Mound.java:478 (moveStageOn), 527 (nextStage), 1043 (mayUseFallbacks), 640-655 (jobAt, case TUNNEL); MoundShaping.java isCarveJob

**What happens.** The plan for building from inside assumes flat, empty ground. If a planned tunnel cell holds anything solid that is not mound soil (a hill's dirt, a stone, a block a player placed), the game counts that cell as finished and never carves it. The walls that could only be reached through that tunnel stay unbuilt. The old mound had two ways out: after a while its builders worked from outside, and after a longer pause it went on to the next stage. The Cathedral switches both off and offers nothing in their place, so one unreachable block keeps the stage unfinished for ever.

**Steps.** 1. A Cathedral stands on a slope so that a planned tunnel cell is natural dirt, or a player breaks one tunnel block of the mound and puts cobblestone there. 2. The plan still wants soil or a piece beyond it. 3. No worker can get beside that place from inside. 4. The 'stage finished' check stays false and the mound never grows again.

**The player sees.** One swapped block, or a mound on uneven ground, and it stays unfinished for the rest of the world, although the colony is healthy and has soil.

**Natural colony or scene.** In today's trials the ground is flat, so it needs a player's block. On natural land, where the joined game is meant to go, a slope is enough. Astra's Rollout.md lists 'Test slopes' for this mound.

**Evidence.** jobAt for TUNNEL returns null when the cell is not empty, wet soil, crust, finished mound soil or a mound piece, so dirt and cobblestone count as done. isStageDone needs every other job in the stage to be null. moveStageOn skips a stalled stage only with !phase6Cathedral(), nextStage has the same condition, and mayUseFallbacks starts with !phase6Cathedral(). MoundReach's own comment says the fallbacks exist for 'a player breaking blocks, odd ground'. I found no other place that moves a Cathedral stage on. I followed this in the code and did not see it in a log: the trial arenas are flat.

**Idea for a fix.** Keep 'build only from inside', but let a stage pass over a block when nobody can reach it: if nothing was built for the old stall time and every job left is marked unreachable, begin the next stage. Later stages often open another way in. Fix the side window fault first, or this would hide it.

**The checker.** Mound.jobAt for TUNNEL returns null for any solid that is not mound soil, crust, a piece or a tunnel (isCarveJob accepts only finished mound soil or a tunnel lacking a door), so dirt or cobblestone there counts as done. If the plan's remaining cells were reachable only through it, isStageDone stays false. Both ways past a stalled stage are closed for the Cathedral (moveStageOn 478, nextStage 527), and mayUseFallbacks (1043) is false. So one unreachable cell of any cause does stop the mound, and mound-1 shows that happening in a real run. Open link: that a given foreign block or slope really cuts the only access depends on the place; this was not played out, and today's trial ground is flat. Building only from inside is designed, but having no way past a dead cell is not described anywhere in the notes.

**In the normal game?** Not in the normal game: the old mound still skips a stalled stage and may build from outside.

## mound-3: A Cathedral mound gains nothing while the player is away

choice, B, proven, in both, same cause as nest-4

**Where.** MoundAwayBuilding.java:39-57 (readyToDig, dug, after)

**What happens.** In the normal game the colony's builders go on in numbers while you are away, and the mound has grown when you return. For the Cathedral this is switched off: no soil is counted and no mound block is put up. Digging of the nest also waits as soon as the next block to dig is one a real termite had half dug. Then the tunnels toward food wait too, because they come after the nest. That waiting time is kept and spent once a real worker finishes the block.

**Steps.** 1. Leave a Cathedral colony for several game days. 2. Come back. 3. The mound is exactly as you left it, although it has earned more height. Only real workers near you add to it.

**The player sees.** The mound stands still whenever you are not beside it, so 13 blocks need you to stay close for a very long time.

**Natural colony or scene.** Yes, every Cathedral colony that a player walks away from.

**Evidence.** after() returns 'mound.isActive() && !mound.phase6Cathedral() && buildMound(...)', dug() adds no soil for a Cathedral, and readyToDig() is false for a partly dug source. In BuildLife.slice, growGalleries only runs when nothing 'waited'. The comment there says this holds 'until the trial's real/away interruption comparison reconciles both owners', so Astra did it on purpose as a temporary safety. It is listed because the joined game would inherit it unnoticed.

**Idea for a fix.** Decide before the joining. Either let the away builders place blocks for the Cathedral as they do for the old mound, with each half-dug block first credited exactly once, or keep it and accept that the mound grows only near a player.

**The checker.** MoundAwayBuilding.after() needs !phase6Cathedral(), dug() adds no soil for a Cathedral, and readyToDig() is false for a half-dug source. The comment in after() says this is on purpose 'until the trial's real/away interruption comparison reconciles both owners'. It is a temporary safety against doubled pellets, so it has to be decided before the games are joined.

**In the normal game?** Not in the normal game: there the mound grows while the player is away.

## mound-4: A daughter nest founded by a flight builds the old 32-block mound, not the 13-block Cathedral

choice, B, proven, in both

**Where.** Phase8Household.java:61 and TermiteGrowthScene.java:52 (the only two game calls of Nest.configurePhase6Trial); Mound.java:243-249 (maxHeight); species/macrotermes.json:235

**What happens.** The new mound shape, the 13-block limit, the side passages round the queen and the new building rules are switched on by hand when a trial parent colony is made. A colony that starts from a flying pair never gets that switch, so it follows the old plan: up to 32 blocks high, with the old building rules and nest layout.

**Steps.** 1. A parent colony sends out a flight. 2. A pair founds a nest and raises workers. 3. The daughter colony starts a mound from the old plan.

**The player sees.** Parents build a small Cathedral, and their daughters slowly build a much bigger mound of the old shape.

**Natural colony or scene.** Every daughter colony from a flight in the Phase 8 trial. A test long enough for a daughter to build a tall mound has not been run.

**Evidence.** A search of all main code finds configurePhase6Trial called only in those two scene classes and in tests. None of the daughter code (Phase8DaughterBinding, Phase8StarterGarden, Phase8Tandem) nor ColonyManager sets it, so phase6Cathedral() is false and MoundPlan.maxHeight returns the species number, 32. The review lists the 13-block Cathedral as decided. I found no note saying what daughters should build.

**Idea for a fix.** Ask the owner. If every new nest should be a Cathedral, turn it on when a daughter colony is created, with a seed from its own id so that no two look the same.

**The checker.** In main code Nest.configurePhase6Trial is called only by Phase8Household (61) and TermiteGrowthScene (52); every other call is a test. Phase8DaughterBinding sets the food mode and the survey plot but no Phase 6 layout, so phase6Cathedral() is false and the daughter follows the old plan with the species height of 32. The owner's decision reads 'a hard maximum of 13 blocks above ground for the new mounds' (README line 540), so the daughter's mound goes against it. No note says what daughters build, and the repair changes how the nest looks, so it goes to the owner. Raised to B: once grown, the difference is plain to see. No run has grown a daughter's mound that far.

**In the normal game?** The normal game builds only the 32-block mound, as intended there. Phase 7.1 has no daughters from flights, so this concerns Phase 8 only.

## nest-4: The Cathedral mound does not grow while you are away, and soil dug by the hidden workers is thrown away

choice, B, proven, in both, same cause as mound-3

**Where.** savanna MoundAwayBuilding.java:45-57 (dug, after)

**What happens.** In the old nest the hidden builders go on raising the mound while you are away or not looking. For the Cathedral this is switched off. Only the real termites you can see (at most 50) build it. Rooms that hidden workers dig give no soil to the mound.

**Steps.** 1. Leave a Cathedral colony for several days. 2. Come back and compare. The planned rooms get dug, and the mound is exactly as high as when you left.

**The player sees.** The mound stands still during every absence, however long, and catches up only while you stay near.

**Natural colony or scene.** Sandbox Cathedral colonies today, and every colony once the Cathedral is the normal nest.

**Evidence.** after() returns `mound.isActive() && !mound.phase6Cathedral() && buildMound(...)`. dug() adds soil only when the nest is not Cathedral. The comment calls it temporary, 'until the trial's real/away interruption comparison reconciles both owners', so this is known unfinished work and not an accident. I found no note in the plans that says who finishes it. The old behaviour near and away is described in BuildLife (tickNear and catchUp).

**Idea for a fix.** The owner and Astra decide whether a Cathedral should grow while nobody is there. If yes, the hidden builders need a safe way to pay for each layer.

**The checker.** MoundAwayBuilding.after() returns `mound.isActive() && !mound.phase6Cathedral() && buildMound(...)`, and dug() only calls build.addSoil when the nest is not Cathedral. So the return-building neither raises a Cathedral mound nor banks its soil. The comment above it says this is deliberate and temporary: 'Until the trial's real/away interruption comparison reconciles both owners'. Phase 7.1 has the same two lines (47 and 56). It is unfinished work that Astra switched off on purpose, so it is a choice and not an accident.

**In the normal game?** No. The old mound in the normal game does build on return; only the 2.0 Cathedral is switched off.

## save-story-3: Eggs and young stay blocked for ever if they load and are folded into numbers before the colony ticks them in

bug, B, proven, in phase8

**Where.** framework/src/main/java/com/antcolonies/colony/LineageArrivals.java:42, framework/src/main/java/com/antcolonies/colony/AwayLife.java:397, savanna/src/main/java/com/antcolonies/savanna/colony/Phase8Development.java:577, framework/src/main/java/com/antcolonies/colony/Brood.java:669

**What happens.** When an egg or young of a royal-line colony loads from disk, the colony writes 'waiting for this one to arrive' and crosses it off when it next sees the body. If the player is far away, the colony's minute of grace can run out first. The body is then turned into a number and removed, leaving no mark. The note can never be crossed off, and it is saved with the world. Each such young counts as not yet arrived for ever: the egg cannot hatch, the larva can neither eat, grow nor starve, and its nursery place (10 in all) stays taken.

**Steps.** 1. Colony with eggs or young in the nursery and no spare nurse food (or no hungry young). 2. Walk more than 80 blocks away, but stay where the nest's land is still loaded. 3. Within a minute, save and quit. 4. Open the world again and stay there until the rest of the minute has passed. 5. Go back to the nest.

**The player sees.** The same eggs and larvae lie in the nursery for days and never change. With all places blocked no new workers are ever raised, and the colony slowly dies of old age. It also never makes winged termites again or replaces a dead king or queen.

**Natural colony or scene.** Any colony with a royal line, scenes today and all colonies once joined. It needs the quit or reload inside the one-minute window, so it is occasional, not constant.

**Evidence.** onJoin adds a pending entry unless isFoldedIn. reconcile removes it only if level.getEntity(body) is registered or isFoldedIn(body). Phase8Development.tickNear calls reconcile, tickAway does not, and between going out of range and the end of the grace minute neither runs. foldLoaded does frozen.remove(id), foldIn, entity.discard(), so no folded tombstone remains (the unloaded path in tickAway does keep one, so a long absence is safe). Afterwards blocks(member) is true for ever: uniqueLineageYoung is false in hatchEgg, larva wantsFood/takeFood, NestLife 237, Brood 866/901, and AntLarvaEntity.tick returns before starveLarva. completeLineageCensus and Phase8Development:419 also need a clean reconcile. All queen-laid eggs of such a colony are protected before their first meal. LineageArrivals.save writes the entry. Guard that often saves it: any nurse asking a protected larva wantsFood in that minute clears the list, but FeedLarvaGoal.canUse returns first when no nurse food is available, and eggs alone never trigger it.

**Idea for a fix.** Call reconcileLineageArrivals at the start of foldLoaded, and have foldLoaded drop the pending entry of a body it folds.

**The checker.** LineageArrivals.onJoin writes a pending note for every protected egg or larva read from disk. reconcile only clears it if level.getEntity(body) is registered or isFoldedIn(body) is true. AwayLife.foldLoaded removes the frozen row, calls foldIn and discards the body, so neither can ever be true again. The entity-leave event does not write a new row either, because a discard is not an unload. The note is saved, blocks(member) stays true, and growUp, hungriestInside and comeOut all skip that young for ever while it still fills a nursery place. tickDevelopmentAway does not reconcile. It can also happen without a restart, when the nest's land unloads and loads again within the same minute out of range. Lowered to B because several things must meet: any nurse looking at a protected larva while there is nurse food, or any egg hatching in that minute, clears the whole list. So it mostly hits a nest with only eggs or with no fungus ready.

**In the normal game?** No, 2.0 only.

## saving-1: The worker sent to close the breach can be saved as 'closing it' and 'fleeing' at once, and then the whole colony refuses to load

bug, B, proven, in phase8

**Where.** RaidDefence.java:666-684 (enroll), 796-838 (state / reconcile), 1239-1269 (save), 1316-1317 (load refuses)

**What happens.** During a raid the colony picks one worker to seal the broken gallery. If that same worker is caught outside again, or its shelter is no longer safe, it is also written down as fleeing, but it is not taken off the sealing job. The game saves both notes. On loading, the code treats the two notes together as damaged data and refuses the complete colony. The colony is kept on disk but nothing in it runs any more. Phase 7.1 already has the two lines that take the worker off the job; Phase 8 does not.

**Steps.** 1. Start the defense trial scene and let the raiders break a gallery. 2. A sheltered worker is chosen to seal the hole. 3. The raiders bite at that route again, or its shelter is opened, so it flees while still holding the job. 4. Save and quit in that moment. 5. Open the world again.

**The player sees.** After reopening the world every termite of that colony stands frozen. It stays that way on every later opening.

**Natural colony or scene.** Trial only: the physical breach repair runs only in the defense trial scenes (Phase7Trial.active). Natural colonies do not run it.

**Evidence.** enroll adds a worker to p.workers as RETREATING/PINNED/DOWNED with no check against p.helper. reconcile sets a SHELTERED worker back to RETREATING without releasing the helper, and SHELTERED workers may legally be picked as helper (helperAvailable). savePhysical writes both. loadPhysical: `if (p.workers.putIfAbsent(id, slot) != null || id.equals(p.helper) && unresolved(slot.state)) throw sealData("duplicate work");`. ColonyManager.load catches it and keeps the record as unread; ModEvents.beforeColonyMemberTick then cancels the ticks of all its insects. Phase 7.1 releases the job in both enroll ('Retreat supersedes its lease') and state(). Found by reading, not reproduced. The window is short: it closes when the sealing lease ends or the worker is safe again.

**Idea for a fix.** Bring over Phase 7.1's two release lines. On load, drop the sealing job when both notes are present instead of refusing the colony, which also rescues worlds already saved this way.

**The checker.** RaidDefence.helperAvailable may pick a SHELTERED worker, because keepsPhysical only excludes unresolved ones. reconcile then turns a SHELTERED worker back to RETREATING when it stands at the breach without safe shelter, and does not take it off the sealing job. enroll also has no check against p.helper. savePhysical writes both notes, and loadPhysical throws 'duplicate work' for exactly that pair. This is likelier than the finder says: the sealing spot itself is beside the open breach, so a sheltered worker sent there can be flipped just by doing its job. The lease is 140 ticks. Phase 7.1 releases the job in both enroll and state. Lowered from A only because physicalMode() is Phase7Trial.active, which only TermiteDefenseScene switches on: no natural colony runs it. The result there is still a whole colony that will not load. Take the Phase 7.1 lines when joining.

**In the normal game?** Not in the normal game: this is Termites 2.0 code.

## saving-2: Changing egg, larva or feeding times in a later update would freeze saved colonies that lost their king or had a new royal pair

bug, B, proven, in phase8, same cause as lineage-1

**Where.** Colony.java:1249-1273 (validateRoyalLineageIncumbents), with the lengths computed at about 199-207; Brood.java validateLineageRow

**What happens.** When the king dies, or a new royal pair is tried, the colony saves the start and end times. On loading, the code checks that the saved length is exactly the length worked out from today's species numbers. If a later update (or a data pack) changes egg hatching time, larva meals, the founders' feeding interval or larva starving time, the lengths no longer match and the whole colony is refused. A successful new pair stays on record for good, so a healthy second-generation colony is hit as well. Shortening the hatch time also refuses eggs that have longer left than the new number.

**Steps.** 1. In a lineage trial let the king die, or let a new pair take over. 2. Save. 3. Change one of those numbers in the termite species file, as any later balancing would. 4. Open the world.

**The player sees.** After the update the older colonies stand completely frozen, while new ones work.

**Natural colony or scene.** Not natural colonies today: only version 1 lineage trials and their daughter colonies. It would reach natural colonies if the royal succession is given to them.

**Evidence.** fertilitySame requires fertilityEndsAt - kingDiedAt == lineageBroodCycleTicks(); deadlineSame requires dueAt - startedAt == lineageAttemptTicks(); otherwise it throws 'Contradictory royal lineage record'. Both functions use the current species profile. A RESTORED attempt is kept after promotion. Brood.validateLineageRow refuses eggs with left > hatchTicks. The exception goes to the same catch in ColonyManager.load, so the raw record is kept and the colony is inert. Nothing breaks today: the Phase 8 and Phase 7.1 data folders are identical, so this waits for the first number change.

**Idea for a fix.** Check only that the saved times are in order and sensible, or save the lengths that were used and compare with those. Cap an egg's remaining time instead of refusing it.

**The checker.** Same fault as lineage-1, and the chain is complete. validateRoyalLineageIncumbents demands that the saved spans equal lineageBroodCycleTicks() and lineageAttemptTicks(), both worked out live from today's species file. Brood.validateLineageRow refuses an egg with left > hatchTicks. RoyalLineage.restored keeps the attempt for good, so healthy second-generation colonies are hit too. Lowered from A: nothing goes wrong until someone changes those numbers, the raw record is kept, and putting the numbers back or repairing the check brings the colony back. It should be repaired before any brood number is changed.

**In the normal game?** Not in the normal game; only Phase 8.

## walking-2: A worker shut out with food in its jaws runs the most expensive kind of path search every 2 seconds for as long as it is shut out

bug, B, proven, in both

**Where.** framework StoreFoodGoal.java:227-243 (walkToSpot) and waitForBed (retryAt = now + 40), framework AntNavigator.java:893-908 (askedInVainJustNow) and rememberNoWay, framework ForagingHoles.java:48

**What happens.** In a Cathedral nest, a carrier that finds no way to a garden bed keeps its load and tries again 40 ticks later, without end. Keeping the load is the design. The cost is the fault. Each try with no way home searches to the full limit of 6,000 spots. A big worker can do this twice per try, first for the corner beds and then for all beds. Each of those can run a second time when the worker's habit of avoiding chimney mouths affected the first search. The legs' short memory of a walk that just failed is switched off for these searches, because they carry a list of forbidden cells. The older code dropped the piece after one failed try, so it never repeated.

**Steps.** 1. A Cathedral colony forages at night. 2. At dawn, 600 ticks after foraging ends, the holes are plugged even with workers still outside (PLUG_GRACE_TICKS), or a hole is shut for danger. 3. A worker still outside with a piece of grass has no way in. 4. StoreFoodGoal starts, fails its searches and waits 40 ticks. It repeats until a hole opens again, about half a game day later, so roughly 300 tries for each such carrier. The same happens to a carrier trapped inside behind a closed passage.

**The player sees.** Short, regular hitches near the nest for as long as a loaded worker is shut out, and more of them with several shut out. The worker itself stands with its piece and gets nowhere.

**Natural colony or scene.** Runs in any nest with the Phase 6 Cathedral layout, including the grown Phase 8 household. The Cathedral layout is set by the trial setups today.

**Evidence.** walkToSpot calls errand.setOff(phase6FoodTargets(true), forbid(...)) for a major and then errand.setOff(phase6FoodTargets(false), forbid(...)). When both fail, waitForBed sets retryAt = now + 40 and returns true, so dropSeed is never reached. canUse needs only a free bed, which is judged from inside the nest and says nothing about whether this carrier can reach it. askedInVainJustNow and rememberNoWay both give up when mindCosts != StepCosts.NONE, and forbid() always returns a new cost object, even for an empty list. plan() searches again without habits if a habit had a say. AntPathFinder.DEFAULT_MAX_EXPANSIONS is 6000. OPEN-BUGS R2-16 measured one failed search at 36 to 57 ms, and Astra's Phase-8B6.md notes up to 89 ms for a losing query. Guards checked: Errand's leave-alone memory (400 ticks) is not used on this path, and GoInsideGoal waits 200 ticks after a failure while this goal waits 40. R2-16 covers the price of one failed search. This is the new caller that repeats it. The hitch size is worked out from those measurements, not measured here.

**Idea for a fix.** Keep the load and the waiting, but lengthen the wait after a real 'no way' (for example 40, then 100, 200, 400 ticks). Reset it when the worker moves to another cell or the nest's ways change (waysChanged). Skip the second search for a major when the first one failed by using up the whole search limit.

**The checker.** StoreFoodGoal.walkToSpot does two searches for a big worker, both with StepCosts.forbid(...), which is always a new object and never NONE. AntNavigator.askedInVainJustNow and rememberNoWay both give up when mindCosts is not NONE, so the no-way memory never helps, and Errand.setOff has none of its own. waitForBed sets retryAt = now + 40 with no lengthening. canUse only asks whether a bed is free as seen from the shaft, not from this worker. ForagingHoles.wantsPlugging shuts the holes 600 ticks after foraging ends even with workers outside. Astra's own notes (Phase-8B6.md) record carriers with 42 to 44 failed storage starts each and losing searches of up to 89 ms, so it happens. R2-16 is only the price of one failed search; this is a caller that repeats it. The full price is paid outdoors: in a small closed pocket the search ends quickly. The size of the hitch in play was not measured. Keep the load and the waiting, only wait longer after a real 'no way'.

**In the normal game?** Not this path: C:/Ant Mod has no Cathedral return and drops the piece after failing. R2-16 itself is still open there.

## away-3: The safety net for stuck insects no longer helps a forager with food or an untold find

bug, C, likely, in both

**Where.** AwayLife.java:477-480 (foldInStray), AwayLife.java:493-496 (pending); Strays.java:87-95; Population.java:733

**What happens.** The mod has a last safety net: an insect outside that has tried to walk for three minutes without getting anywhere, with nobody looking, is quietly counted as home. The new rule 'a worker with food or a find must stay a real body' also blocks this net. So a forager that is really stuck is asked about every second and refused every time, until it starves about three days after its last meal. Almost any worker outside near an unknown plant counts as having a find, so most stuck foragers are left out.

**Steps.** 1. A version 1 forager carries grass, or has seen a plant the colony does not know. 2. Its way home cannot be found (a door shut, a hole it cannot climb out of). 3. Its walk keeps failing for more than three minutes with no player looking. 4. Strays.tick calls foldInStray, pending() is true, and it returns false. 5. This repeats until the worker starves.

**The player sees.** Now and then one termite stands outside for days, then lies dead beside its piece of grass although the nest has food.

**Natural colony or scene.** Yes, in any version 1 colony, but only when a forager is truly stuck, which should be uncommon on normal ground.

**Evidence.** foldInStray: 'if (what == null || pending(...)) return false', and pending is true for any SEED load or found entry in a version 1 colony. Population.goingIn also refuses such a worker, so the normal swap cannot take it home either. The food map drops a private find early only if the plant has gone and the worker stands near it. The three existing raider and night rules do not fold workers in. Not seen in Astra's long tests because this net and the swapping are off on the test server.

**Idea for a fix.** After the three minutes, let the worker drop its piece on the ground and forget the untold find, then fold it in as before. No food is credited and no find is told, so the journey rule still holds.

**The checker.** The code chain holds. Strays.tick calls AwayLife.foldInStray (477-480), which returns false whenever pending() (493-496) is true. In a version 1 colony that means any worker with a seed or a FoodMap.found entry. Population.goingIn (733) refuses the same workers. Nothing else takes them home, and FoodMap only drops a find when the plant is gone and the worker is near it. The design does ask that no find or food is credited without a real return, so refusing to credit is meant. Leaving the worker outside with no way out is the side effect. Open link: how often a forager is really stuck for three minutes. The Strays count also resets in any second in which the worker is not trying to walk. No such case was seen in a log. Any repair must drop the piece and forget the find, not credit them.

**In the normal game?** Not in the normal game: C:/Ant Mod has no pendingReturn, so there the net works. In both Termites 2.0 games.

## away-4: Phase 8 lacks a Phase 7.1 repair: a termite whose arrival in the world is refused is lost but still counted

bug, C, proven, in phase8

**Where.** Population.java:843-844 in Phase 8 (comeOut); the repaired version is in Phase 7.1's Population.java at the same place (about lines 843-850)

**What happens.** When a counted termite becomes a real one, Phase 8 takes it out of the numbers first and then puts the body in the world without checking that this worked. If the game or another mod refuses the body, the termite is in neither place, yet the colony's headcount still includes it for good. Phase 7.1 checks, and puts it back with its age, last meal and lost legs.

**Steps.** 1. A player is near, so numbers come out as real termites. 2. Something cancels the arrival (another mod's spawn limiter or protection rule, or a doubled id). 3. The colony now counts one termite that does not exist. With a rule that cancels every time, up to two a second are lost.

**The player sees.** In the plain game almost nothing. With a mod that limits or blocks spawns, the nest slowly empties while the colony still thinks it is full, so it raises too few new workers.

**Natural colony or scene.** The code runs in every colony near a player, but the fault needs a refused spawn, which the plain game hardly ever does.

**Evidence.** Phase 8: 'takeInside(group, minute, 1); level.addFreshEntity(mob); return mob;' and the result is ignored. Phase 7.1: 'if (!level.addFreshEntity(mob)) { putInside(...); meals.add(...); keepLegs(...); return null; }'. The headcount only goes down through a death or loseInside, so nothing corrects it later. When joining the games, note that Phase 7.1 also adds a line at the top of comeOutAt that refuses to bring anyone out while the body limit is reached. That is a separate behaviour, not part of this repair.

**Idea for a fix.** Take the Phase 7.1 lines when the two games are joined.

**The checker.** Phase 8 Population.comeOut runs takeInside(group, minute, 1), then level.addFreshEntity(mob) with the result ignored, and returns the mob. The headcount is only lowered by a death or by loseInside, so a refused termite stays counted. Phase 7.1 checks the result and puts back the age, last meal and lost legs. Nothing in the mod's own running code cancels such a join (only test classes do), so it needs another mod or a doubled id. Keep it at C. When joining, the extra Phase 7.1 line at the top of comeOutAt (the body limit) is a separate behaviour, as the finder says.

**In the normal game?** Yes. C:/Ant Mod Population.java:752-754 has the same unchecked addFreshEntity.

## bodies-4: A killed queen or king of a Phase 8 colony vanishes at once instead of falling

bug, C, proven, in phase8

**Where.** savanna colony/Phase8Trial.java beforeRoyalTick (body.discard()); entity/TermiteQueenEntity.java and TermiteKingEntity.java die() and tick()

**What happens.** Dying is recorded right away and the body stops being the 'current' queen or king. On its next tick the check sees an old royal of the same generation and removes the body on the spot, so the normal death (falling over, then smoke) never plays.

**Steps.** 1. Phase 8 household. 2. Kill the queen or king by hand.

**The player sees.** The queen pops out of existence the moment she dies. Queens and kings of ordinary colonies fall over first.

**Natural colony or scene.** Any royal death with the land loaded in a Phase 8 household or daughter: a player, a foe or hunger.

**Evidence.** die -> confirmRoyalLoss, then beforeRoyalTick on the next tick: not the current royal, `same generation && incumbent.equals(body.getUUID())` -> body.discard(), return false, before super.tick() can run tickDeath. There is no isDeadOrDying guard on that path. Found by reading, not run.

**Idea for a fix.** Let a body that is already dying finish super.tick() before the discard check.

**The checker.** Queen and king die() call confirmRoyalLoss, which sets the death time but keeps the generation and the id. On the next tick isCurrentRoyal is false, while the stamp has the same generation and incumbent.equals(body UUID), so beforeRoyalTick calls body.discard() and returns false before super.tick() can play the death. Nothing on that path checks for a dying body. I found no design note asking for an instant disappearance, and the comment only speaks of discarding a 'retired body'. Only the look is affected; the loss itself is recorded correctly.

**In the normal game?** No. Colonies without a lineage return early (pair == null) and die normally.

## bodies-5: A worker stung by a Matabele loses what it was carrying outside the Phase 7 defence scene

bug, C, proven, in phase8

**Where.** savanna entity/TermiteWorkerEntity.java onFallParalysed (`if (!Phase7Trial.active(colony)) return;`); framework entity/AbstractAntEntity.java fallParalysed (setLoad(CarriedLoad.NONE), ~1587)

**What happens.** When a sting paralyses a worker, its load is wiped. The code that puts the grass on the ground first runs only in the Phase 7 defence scene. In a Phase 8 household the grass is deleted. A soil pellet carried by a mound builder is deleted too, so the later step that should return the pellet at death finds nothing.

**Steps.** 1. Phase 8 household with workers bringing grass home or building. 2. Bring Matabele ants so that one stings a loaded worker. 3. Look where the worker flips over.

**The player sees.** The worker flips over and its piece of grass or soil is gone, with nothing on the ground. One piece of food is lost per stung carrier.

**Natural colony or scene.** Only when Matabele reach a Phase 8 colony: placed by hand today, ordinary raids after the joining.

**Evidence.** onFallParalysed returns early when the colony is not Phase7Trial.active, which is true only for TermiteDefenseScene colonies. fallParalysed then calls setLoad(NONE) with no drop. The comment on takeSting says 'it drops what it holds'. A carried egg is handled separately and is safe. I did not confirm whether 7.1 has the same gate. Found by reading, not run.

**Idea for a fix.** Drop the forage and release the pellet for every version 1 colony, not only the defence scene.

**The checker.** AbstractAntEntity.fallParalysed calls onFallParalysed() and then setLoad(CarriedLoad.NONE). TermiteWorkerEntity.onFallParalysed returns unless Phase7Trial.active(colony), which needs a defence layout. In a Phase 8 household the grass is therefore wiped with no drop. A soil pellet is also a load (getCarriedBlock reads it), so it is wiped too, and releasePhase6Pellet at death finds nothing. The takeSting comment says 'it drops what it holds'. Phase 7.1 has the same gate (line 311). The loss is one piece per stung carrier. Today it needs Matabele placed by hand.

**In the normal game?** Yes, for any insect: master's fallParalysed also just calls setLoad(NONE), with no drop at all. 2.0 mended it only for the defence scene.

## galleries-3: A food carrier or finder walking hidden in a gallery is lost for good if its whole stretch is flooded or filled

bug, C, proven, in both

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/HiddenTrips.java:232-234 and :324-334

**What happens.** A termite on a long gallery walk is taken out of the world and put back at the far end. If the gallery is broken into, a 2.0 worker with food or an untold find is put back on the nearest dry, open floor behind it. If there is no such floor anywhere on its stretch, the game waits and tries again every second, with no end. The worker stays invisible, with its load, for as long as the water or blocks remain. It still counts as a living termite and takes up one of the places for visible ones.

**Steps.** 1. A 2.0 colony with galleries switched on has a worker with grass on a hidden walk (at least 12 steps). 2. The player pours water into that gallery, or fills it, so that every floor cell of that stretch is wet or blocked. 3. The water or fill is left there.

**The player sees.** The colony list shows one hidden trip that never ends, and that worker and its grass never come back. It is easy to miss.

**Natural colony or scene.** Not today. Every 2.0 scene and daughter has a survey plot, and Galleries.isOn returns false for those (Galleries.java:114), so hidden trips run only in tests. It would become live when the joined game gives 2.0 colonies galleries.

**Evidence.** In checkTrips the broken-into check comes before the arrival check. For a pending trip safeExit returns -1 when no floor cell from the reached step back to the start is open, dry and on firm ground, and the code does `continue` without removing the trip. After the arrival time, reached() is the last step, so the whole stretch has been searched and the answer stays -1. tickAway also skips pending trips, so an absence does not clear it. Before 2.0 such a trip was folded into the numbers, so nothing was lost. If even one floor cell stays dry, the worker does come out, so this needs the full stretch covered.

**Idea for a fix.** If the arrival time has passed, the whole stretch is loaded and no safe floor exists, put the worker at the nearest open gallery or nest cell beyond the stretch, or drop its load once and fold it in as before.

**The checker.** In checkTrips a pending trip whose safeExit returns -1 does `continue`, with no time limit. brokenInto is checked before arrival, so arrival never happens either. tickAway also skips pending trips. safeExit refuses every wet, blocked or unsupported floor cell, so a fully flooded or filled stretch keeps the worker hidden. Two corrections. It is not lost for good: it comes out as soon as one floor cell of its stretch is dry and open again. And no 2.0 colony can run it today: Galleries.isOn is false whenever surveyRadius > 0, every scene and daughter I found sets a survey plot, and HiddenTrips.isOn follows Galleries. It matters only once 2.0 colonies get galleries.

**In the normal game?** No. The normal game folds such a traveller into the numbers. HiddenTrips is identical in Phase 8 and Phase 7.1.

## lineage-2: A crash soon after a succession can lose the new royal pair and use up the colony's only chance

bug, C, proven, in phase8

**Where.** Phase8Trial.java:89-97 (beforeRoyalTick) and promote; Phase8Development.java:545-569; Phase8Trial.java:161-166

**What happens.** The colony's record and the bodies of its insects are saved at different moments. Bodies are written when their piece of land unloads; the colony record is written at the next autosave or on quitting. If the game crashes between the two, the old record returns with 'two heirs being raised', but the heirs' bodies are gone and the new queen and king are in the saved land. The new pair is held motionless because it belongs to a later generation than the record knows. The heirs are marked as already handed out, so they are not made again. The attempt then waits until its deadline and fails.

**Steps.** 1) In a lineage scene let both royals die and watch the new pair take the royal room. 2) Walk away at once so the nest's land unloads. 3) The game crashes or is killed before the next autosave. 4) Reopen the world and go back.

**The player sees.** A queen and king stand frozen in the royal room. No eggs come, and within about two game days the colony has lost its chance and dies out.

**Natural colony or scene.** Only the lineage trial scenes today. It needs a crash inside the few minutes before an autosave, so it is rare.

**Evidence.** promote installs the pair at generation+1 and discards both alates in the same tick, and only marks the colony data as changed. After the rollback, beforeRoyalTick finds !isCurrentRoyal. It discards a body only if its stamp generation is lower than the record's, or equal with the incumbent's id. Here the stamp is one higher, so it returns false and the tick is blocked for good. Home rows are made into bodies again only when `!adult.issued` (line 564), and these rows are issued. loadedHomeAdult returns null, so tickSuccession returns every time until now >= dueAt and failLineageAttempt runs. I found no path that adopts the newer pair or issues the heirs again. The separate save moments are normal Minecraft behaviour; I did not reproduce this in a game.

**Idea for a fix.** When a body stamped exactly one generation ahead is found while the attempt is RAISING and the reserved heirs have no bodies, finish the promotion with that pair. Otherwise allow missing issued heirs to be made again after a clean check.

**The checker.** I followed it in the code; it was not reproduced in a game. promote() installs generation + 1 and discards both heirs in one tick, and only marks the colony data as changed. Minecraft writes bodies when their land unloads, but the colony record only at autosave or on quitting. After a crash in between, beforeRoyalTick sees a stamp one generation ahead, neither discards the body nor lets it act, and returns false every tick. The heirs' rows are 'issued', and the home tick re-creates only rows with !adult.issued. loadedHomeAdult is therefore null, and tickSuccession returns until dueAt and then fails the attempt; the missing heirs starving on paper would fail it as well. No code adopts the newer pair. It needs a crash within minutes of a succession, so it is rare, though the colony is lost when it happens.

**In the normal game?** Not in the normal game; only Phase 8 lineage colonies.

## lineage-4: In lineage colonies a queen whose body vanishes without dying is never counted as lost

choice, C, proven, in phase8, same cause as saving-4

**Where.** ColonyManager.java:198-207; Colony.java:907-925 (queenLost)

**What happens.** Ordinary colonies have a repair: a queen missing from loaded land for a set time counts as dead, so the colony can wind down. Colonies with a royal record now skip that repair completely. If the queen's body disappears without a real death, the record says she lives for ever. No eggs come, no heirs are raised, and the colony never properly ends.

**Steps.** 1) In a lineage scene the queen's body disappears without dying, for example removed by another mod or lost with a damaged piece of land. 2) Stay near the nest.

**The player sees.** The royal room has no queen, no new young ever come, the workers slowly die, and the mound never becomes an abandoned nest.

**Natural colony or scene.** Only the lineage trial scenes today; nothing in normal play was found that removes the queen this way.

**Evidence.** The condition is now `colony.royalLineage().isEmpty() && !isQueenless() && getQueen(level)==null`, so queenLost and queenDied are never reached for lineage colonies. confirmRoyalLoss runs only on a loaded death or on starvation while away. The comment on queenLost describes the old fault it repaired: 'a mound standing still that never died out; review R1-46'. Phase 8 comments and Royal-succession.md ask to tell a confirmed death from an unloaded royal, so skipping it was probably deliberate. However, queenLost already waits until the land around the nest is loaded and ticking.

**Idea for a fix.** Keep the long wait in fully loaded land for lineage colonies too, and record it through confirmRoyalLoss so the normal succession can start.

**The checker.** ColonyManager.tickColonies runs the missing-queen repair only when colony.royalLineage().isEmpty(). A lineage royal is lost only through confirmRoyalLoss, on a confirmed death or starvation. The effect is as described, but it is deliberate: Royal-succession.md says to distinguish a confirmed death from an unloaded royal, and candidateLost carries the note 'never on a missing entity or failed lookup'. No ordinary-play way for the queen's body to vanish was found, only commands or other mods. The old wait already requires the land round the nest to be loaded, so bringing it back would be safe if wanted.

**In the normal game?** The normal game has the five-minute rule and is fine; only Phase 8 lineage colonies skip it.

## nest-3: Half-dug blocks that are given up are remembered for ever, and at a fixed number the mound gets no more soil and then digging stops

bug, C, likely, in both

**Where.** framework Nest.java:66 and 1602-1610; DigGoal.java:190-197; savanna Mound.java:131 and 1273-1286, 1301

**What happens.** The new nest remembers every block that is partly bitten, and saves that list. A block leaves the list only when termites finish that same block. If it goes another way, or its tunnel is dropped, it stays listed for good. At 64 such blocks no newly started block gives soil for the mound. At 128 no new block can be bitten at all.

**Steps.** 1. Diggers are partway through a block of a tunnel to a hay bale or log. 2. The food is eaten or removed and the tunnel is dropped, or the player breaks the half-dug block. 3. That entry never clears, also not after a restart. 4. This has to happen 64 times over the colony's life for the soil to stop, and 128 times for the digging.

**The player sees.** In a very old nest the mound stops growing. Much later, diggers keep walking to a block and turning back without biting it.

**Natural colony or scene.** Any long-lived Cathedral colony (sandbox today). I did not measure how often a half-dug block is given up, so it may take a very long time.

**Evidence.** addDigProgress returns 0 once 128 entries exist and the block is not among them, and DigGoal.bite then gives up. takePellet returns false at 64 entries. clearDigProgress is called only from DigGoal after its own dig and from BuildLife.dig. Mound.blockDug runs only on the BLOCK_DUG news. Nothing removes entries whose block is already air or no longer planned. Both lists are saved and loaded. The old nest had no such limit: its progress list was unlimited and unsaved, and its pellet list was cleared past 64. The comment in takePellet says abandoned entries are kept on purpose, but nothing ever retires them.

**Idea for a fix.** Now and then drop entries whose loaded block is no longer diggable soil, or is no longer part of any plan.

**The checker.** The code does what is claimed. Nest.addDigProgress returns 0 at 128 entries, Mound.takePellet returns false at 64, both lists are saved, and entries leave only through DigGoal's own finished dig or BuildLife.dig. Nothing removes a block that is already air or no longer planned. The open link is whether 64 blocks are ever given up in a real game. The nest, shaft and mound soil galleries are fixed plans, and the diggers always return to the first unfinished block, so those entries do clear. What remains is a player breaking a half-dug block, or a food tunnel dropped partway, which leaves about one entry each time. That would take a very long-lived colony. The comment in takePellet shows the cap was a known, careful choice.

**In the normal game?** No. The old nest's list is unlimited and unsaved, and its pellet list is cleared past 64.

## save-story-5: After a crash an egg can count twice, never hatch, and leave its worker unable to carry eggs

bug, C, proven, in phase8

**Where.** framework/src/main/java/com/antcolonies/colony/Brood.java:1421, Brood.java:1446, framework/src/main/java/com/antcolonies/colony/AwayLife.java:593

**What happens.** The colony file says worker W carries egg E. W then puts the egg down, the nest's land unloads (which saves the worker and egg at once), and the game crashes before the colony file is saved again. After the restart both are true: the colony says W still carries the egg, and the egg lies in the nursery. With two owners, the egg is never allowed to hatch. The old note is only cleared when W's body shows an egg in its jaws, and it does not.

**Steps.** 1. An autosave falls while a worker carries an egg. 2. The egg is put down and the player leaves so that the nest unloads. 3. The game or PC crashes before the next autosave. 4. Start again and return to the nest.

**The player sees.** One egg that never hatches. Two of the ten nursery places are lost for good, that worker never carries an egg again, and the colony can no longer replace a dead king or queen or raise more winged termites.

**Natural colony or scene.** Colonies with a royal line only, and only after a crash or kill of the game.

**Evidence.** carried entries are removed only in foldCarriedEgg (1453) and releaseEggLoad (1459). Both are reached only when the body's load is EGG (AwayLife 'case EGG', AbstractAntEntity 368 and 627) or by the king. uniqueLineageYoung needs exactly one owner, so hatchEgg returns false every time. takeEgg refuses while carried.containsKey(worker). The king's opposite mismatch is repaired (TermiteKingEntity:177), but no such check exists for workers. In a normal save both sides are written in the same tick, so only a crash causes this.

**Idea for a fix.** When a worker's body is registered and shows no egg while the colony says it carries one, and the same egg exists as a real body, drop the carried note.

**The checker.** Brood.carried is only emptied in foldCarriedEgg and releaseEggLoad (and the protected put-down). For a worker all of these need an egg in its jaws: AwayLife.foldIn only on Load.EGG, dropLoadOnDeath and setLoad only when the load is an egg. After the described crash the egg exists as a body and in carried, so admittedDaughterYoungCount is 2 and uniqueLineageYoung is false. Then hatchEgg and takeEgg refuse for ever, takeEgg also refuses that worker, and the census is never complete. TermiteKingEntity.tick mends only the king, and only the opposite mismatch. In a normal save both sides are written in the same tick, so it needs a crash at a bad moment.

**In the normal game?** No, only colonies with a royal line.

## save-story-6: After a crash a loaded worker can exist twice: once walking and once still 'travelling' in a gallery

bug, C, proven, in both

**Where.** savanna/src/main/java/com/antcolonies/savanna/colony/HiddenTrips.java:252, HiddenTrips.java:336, HiddenTrips.java:401

**What happens.** A worker carrying food through a closed gallery is kept inside the colony file, not in the world. If it comes out, its land unloads and is saved, and the game crashes before the colony file is saved again, the restart holds both: the real worker and the older copy still in the gallery. The game refuses to put the copy beside the original, but a copy that carries food is then kept waiting instead of thrown away. When the original dies or goes into the numbers, the copy steps out as a second worker with the same load.

**Steps.** 1. An autosave falls while a food carrier is hidden in a gallery. 2. It comes out, and the player leaves so that the land unloads. 3. The game crashes before the next autosave. 4. Restart and go back; later the original dies or is folded into the numbers.

**The player sees.** Hard to notice: a worker thought dead comes out of the gallery with a second piece of food, and until then the colony keeps one fewer real worker out.

**Natural colony or scene.** Colonies of the new kind (version 1) with galleries on, only after a crash. Read in Phase 8; I did not compare HiddenTrips in Phase 7.1 line by line, but it is not in the list of files that differ.

**Evidence.** comeOut returns false when level.getEntity(uuid) != null ('never two of one insect'). In checkTrips the arrival branch then does 'else if (pending(trip)) continue', so the trip stays. pending() for a trip loaded from disk is true as long as its saved body contains CarriedSeed, which never changes, and tickAway also keeps pending trips. Population 672 counts the trip among the real ones. Once the UUID is free, comeOut creates the saved body with its load.

**Idea for a fix.** If the body is already in the world when a trip loaded from disk would end, drop the trip: the body is always the newer record.

**The checker.** A trip is saved with its whole body (HiddenTrips.save). For a trip loaded from disk, pending() is true for as long as that saved body contains 'CarriedSeed', which never changes. While the real worker is in the world comeOut returns false (`getEntity(uuid) != null`), and both the arrival branch and the broken-into branch then `continue`, so the stale trip stays. tickAway keeps it too. When the original dies or is folded, its id is free and comeOut makes a second worker with the same load. It needs a crash between the worker's land being saved and the colony file being saved. It also needs galleries on, which no 2.0 colony has today (survey plots switch them off), so it is dormant until the games are joined.

**In the normal game?** Not in this form. The normal game does not keep pending trips; there a trip that cannot come out is folded into the numbers.

## saving-3: After a crash the colony's own clock can be ahead of the world's clock, and the colony is refused until the world catches up

bug, C, proven, in phase8

**Where.** Colony.java:1241-1248 (validateBirthClock) and about 1319 (lineage clock); AwayLife.java about 933-944 (validateLoadedTrialCommitments)

**What happens.** A lineage colony notes the current game time as it develops. The world's time and the colony are in two different files. If the game crashes between writing them, or Minecraft falls back to its older backup of the world file, the colony's time is later than the world's. The load check calls that impossible and refuses the colony for that session.

**Steps.** 1. Run a lineage trial. 2. The game or computer dies while saving, or level.dat is damaged and the old copy is used. 3. Open the world.

**The player sees.** The colony stands frozen for the whole session. It works again after a later reopening, once world time has passed the saved time.

**Natural colony or scene.** Trial only: version 1 lineage colonies. Natural version 0 colonies skip these checks.

**Evidence.** The load checks throw when a saved clock is later than now (lineage.clockAt() > now, frozenAt > now), and Phase8Development.noteNow moves that clock on about every second. ColonyManager keeps the raw record, so nothing is lost. The order in which Minecraft writes the two files is from memory and was not checked, and the case was not reproduced.

**Idea for a fix.** When the saved clock is only a little ahead, pull it back to now or wait for the world to catch up, then load, instead of refusing until the next reopening.

**The checker.** Colony.validateBirthClock (clock > now), the check lineage.clockAt() > now in Colony.load, and AwayLife.validateLoadedTrialCommitments (frozenAt > now) all throw. Phase8Development.noteNow writes the current time about once a second. I checked the order in the Minecraft 1.21.1 sources: MinecraftServer.saveAllChunks saves each level first (ServerLevel.save writes the SavedData, then the chunks) and writes level.dat last. A crash during that save, or a fall-back to level.dat_old, leaves the colony ahead of the world clock. ColonyManager keeps the record in 'unread', so nothing is lost and a later reopening works. Rare, and only lineage trial colonies.

**In the normal game?** Not in the normal game: this lineage code exists only in Phase 8.

## saving-4: In lineage colonies a queen or king that vanishes without dying is never counted as lost

choice, C, proven, in phase8, same cause as lineage-4

**Where.** ColonyManager.java:about 197 (tickColonies); Colony.java confirmRoyalLoss

**What happens.** Ordinary colonies count the queen as dead when she has been missing from loaded land for five minutes. That rule is switched off for lineage colonies, where only a seen death counts. If a royal disappears some other way (removed by a command or another mod, or taken to another dimension), the colony waits for it for ever and never tries a new pair.

**Steps.** 1. Start a lineage trial. 2. Make the queen vanish without killing her. 3. Wait well over five minutes beside the nest.

**The player sees.** No queen, no new eggs and no new pair; the colony slowly dwindles.

**Natural colony or scene.** Trial only: lineage colonies. Natural colonies still have the five-minute rule.

**Evidence.** The missing-queen branch runs only when colony.royalLineage().isEmpty(). The code comments say this is on purpose, so that a failed search is never taken for a death. That is why it is listed as a choice and not a bug.

**Idea for a fix.** If wanted: after a long time with the royal chamber loaded and the royal absent, count it as lost.

**The checker.** The same condition as lineage-4 (ColonyManager.tickColonies, royalLineage().isEmpty()). It is on purpose, so that a failed search is never taken for a death. For the king it is not a change either: the older five-minute rule covered only the queen.

**In the normal game?** The normal game has the five-minute rule for the queen; only Phase 8 lineage colonies skip it.

## Not read

- saving: TermiteSandboxSession's own save/load (only its matching functions were read), Phase8FlightScene and Phase8Settlement saving, Phase8ArchivedDeparture, Phase8FlightClock and Phase8FlightProgress readers, the save bodies of Galleries and ClosedHoles, GalleryWeb.range at load time (the raid defence load depends on it), AntEggEntity, the end of ColonyParts' registry, and Minecraft's own save order. The known-bugs list was cut off after about entry R22-25. Nothing was run or reproduced. For joining the versions: when two colonies in a save have the same id, Phase 7.1 keeps both aside, while Phase 8 lets the later one silently replace the earlier for ordinary colonies. I found no natural way to get such a pair, so it is not listed as a finding, but Phase 7.1's guard should be kept.
- away: MoundAwayBuilding.java and GardenAway.java were seen mainly through their change lists, not as whole files. In FungusGarden I read only the part that clears tips with no comb while away. I did not trace whether a Cathedral colony whose rooms are dug by counted builders can later run short of soil for its mound (dug soil is deliberately not credited there). I did not follow the royal pair's candidate and maturing steps while away (Phase8Development) or the raid parts that keep members real. Everything here is from reading the code; nothing was run.
- nest: The first lines of the site-choosing part of NestLayout.Planner (old code). The Phase 7.1 founder digging (royal pair in the shaft) was read, but its wall-climbing calls in AntNavigator were not followed to the end; I found nothing I could prove there. RaidDefence's plug placing and Phase8HomeRoute were not read. The gallery route over a far garden (mentioned in the second finding) was reasoned from the code, not run. Checked and found sound: the side links' safety checks, links dropping out and being re-dug, rebuilding the nest plan after loading, and saving of half-dug blocks.
- mound: MoundPlan's older shape code only in parts. DeadMounds and NewLandMounds were only searched, not read, so wear and Matabele take-over of a dead Cathedral are unchecked. The block models and loot table of the new mouth were only skimmed. The leg code for getting in and out of the new mouth was not followed. Astra's long Phase-8B6 notes were read in part; they already describe loaded workers shut out for a while when a work window closes, so I did not report that again.
- walking: AntPathFinder after about line 420 (the move rules themselves). AntNavigator before line 200 and most of it after line 1800 (the climbing, channel and doorway moves). Crowd.java and Doorway.java were seen only through their callers. Not followed: the raid side of RetreatGoal (RaidDefence tasks), Phase7SealWork and Phase8HomeRoute searches, HiddenTrips, and the 7.1 lowerOnWall reach beyond its own difference. No game was run, so both findings come from reading the code.
- galleries: GalleryWeb after about line 330 (tip growth, forks, meeting neighbours; Termites 2.0 did not change it), ForagingHoles after about line 560 (planning new holes and runways; also not changed by 2.0), and DeadWoodCall. I did not work through whether ordinary foragers in the guided flight scene have enough other ways out while the flight holds both side holes. Nothing was run; every finding is from reading the code.
- bodies: The rest of AbstractAntEntity (client animation, clamps, wounds: about 1330-1545, 1680-2560, 2760-3060, 3175 on); FoodMap; RaidDefence.memberLost and memberCollected; most of QueenCare; how AntNavigator uses the termite move control; Phase8Development 140-390 and 905 on (its save format) only in parts. Phase 7.1 was read only as differences, not as full files, so 'phase8' on the sting finding does not mean 7.1 is clear. Astra's notes were searched for feeding and away rules, not read through. Not reported because I could not tell whether it is meant: a Phase 8 queen who disappears without dying (a portal, a lost chunk) is never counted as lost, because ColonyManager.java:198 skips that check for these colonies; and the one attempt to replace a royal seems to fail if the player is away for the whole of it (Phase8Trial.tickSuccession).
- lineage: Not read, or only read in parts: Phase8Household, Phase8FlightMotion, Phase8StarterGarden, the rest of Phase8Masonry, the death path in TermiteQueenEntity, AntLarvaEntity and AntEggEntity beyond the growth and hunger lines, the rest of NestLife, Reproduction.md (keyword hits only) and OPEN-BUGS.md (keyword hits only). Everything here comes from reading the code; nothing was run in a game.
- save-story: The code that saves a winged termite in mid-flight (Phase8FlightRuntime, DepartureLedger, FlightProgress, FlightClock, Tandem, StarterGarden) and Phase8HomeRoute; Mound save and load in detail; the physical closure checks in RaidDefence (savePhysical, loadPhysical); how an alarm is picked up again after a restart, Phase7SealWork, Soldiers, Meals; DigGoal, StoreFoodGoal, ReturnWalk and ScoutMemory. Phase 7.1 was checked only through its FungusGarden difference, not file by file. Everything was found by reading; nothing was run in the game.
- far-story: Phase8FlightRuntime, Phase8Tandem, Phase8Settlement, Phase8DepartureLedger, Phase8DaughterBinding and Phase8StarterGarden, so what happens to pairs in flight or just landed when the player leaves is NOT checked. The end of the FoodStore and FungusGarden diffs (HarvestBeds, the comb deposit), Nest, Soldiers, most of Alarm, TermiteAlateEntity in full, BuildMoundGoal and the dig goals only skimmed. Sandbox session save, reset and restart classes not read. Two players at two colonies was only considered through the shared near/far rule, not followed separately. Soil pellets carried by a worker on a hidden trip when the player leaves: suspected lost, not followed to the end.
