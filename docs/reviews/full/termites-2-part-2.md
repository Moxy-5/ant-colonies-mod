# Termites 2.0 bug search, part 2: every find in full

21 December 2026. Written by the agents, for whoever mends these. The short page is [termites-2-bugs-part-2.md](../termites-2-bugs-part-2.md). Lines are those of the Phase 8 game (P86) unless said otherwise. The checkers did not see the finder's evidence. "Proven" means read through in the code, not seen in a game.

## garden-1: A colony with the old mound (every daughter colony) stops feeding its queen, king, young and soldiers once a few layers of old comb are eaten while you are away

bug, A, proven, in both

**Where.** savanna/colony/FungusGarden.java:591 (counted), :597-603 (unsafeSupport, line 600), :468 and :536 (minimumLayers); framework/colony/NestLedger.java:73 (storeTakenOff), :122-124; savanna/colony/GardenAway.java:78; framework/colony/FoodStore.java:1483

**What happens.** This is a different cause from the known Cathedral bug (nest-1), and it hits the colonies that bug does not. When the colony is out of range, the game remembers how thick the thinnest fungus bed was when you left (at most 4 layers). It also keeps a running total of every layer of old comb eaten or crumbled since then. As soon as that total reaches the thickness of the thinnest bed, all fungus in all beds is counted as zero. The total never goes down while you are away, not even when new comb is added. So after 1 to 4 layers are gone, nobody can be fed fungus for the rest of the absence, however full the garden is.

**Steps.** 1. Have a daughter colony from a flight, or any other 2.0 colony that has the food cycle and the old mound (the founding scene), with an established garden. 2. Leave one bed with only 1 or 2 layers, which is normal because the workers fill one bed at a time and old comb is eaten from below. 3. Go more than 80 blocks away, or let the land unload. 4. Four worker meals take one layer, and each old layer also crumbles after about 3 game days, so 1 to 4 layers are gone within hours to about a day. 5. Stay away: the young die about 2 game days later, soldiers after 3, the queen after about 5, then the king.

**The player sees.** You come back to a nest with thick comb and plenty of white fungus, but the young and soldiers are gone and the queen and king drop dead. The workers live on, because they fall back on old comb.

**Natural colony or scene.** Any 2.0 colony with the food cycle and the old mound. Today these come from the flight scene (daughters) and the founding scene. After the joining it is every daughter colony that is left alone.

**Evidence.** unsafeSupport, away branch: `int owed = colony.ledger().storeTakenOff(); if (!here) return minimumLayers <= owed;` and counted(): `if (unsafeSupport(level, here) || ...) return 0;`. storeTakenOff() = max(0,-store)+turnover. NestLedger.addStore moves cancelled layers into turnover, so bringing in comb does not lower it. Only NestLedger.apply resets turnover, and apply runs only from AwayLife.settle, with the colony here and the whole nest loaded. minimumLayers is set only in grow() (here) and look() (once, on leaving). Layers are taken off away by GardenAway.grow line 78 (crumbling) and by FoodStore.takeCounted through WorkerFood.eatForNumbers. counted() is the only source for NestLife.nurseFoodLeft, which feeds queen, king, young and soldiers (Meals uses takeNurseFood for soldiers). Workers have a fallback (WorkerFood.foodsFor), the others have none. The Cathedral check on line 587 does not apply, because Phase8DaughterBinding never calls configurePhase6Trial. Design: Phase-5-integration.md says 'Pending layer removals no longer block all feeding when even the shallowest bed retains support', so holding back tips was meant for the last layer of a bed in the short time before the blocks catch up. The effect of a long absence is not mentioned. The same line is in Phase 7.1 (FungusGarden:475). Read from the code, not run. Choice A (daughters gather nothing away) is separate: here they starve beside food they still have.

**Idea for a fix.** Hold back only the tips that could really have lost their bed (at most 3 for each bed that the eaten layers could have used up) instead of all of them, and count the total comb still known, not only the thinnest bed. No behaviour changes.

**The attack on it.** Attack: the hold may be a deliberate safety. It partly is: the test phase5GardenPartialSupport wants uncertain nodules held, not spent, 'before its address is known'. That was meant as a short wait until the blocks catch up. Catching up (NestLedger.apply) only runs from AwayLife.settle, when the colony is back, so the hold lasts the whole absence. I also checked whether new comb lowers the total. It does not: storeTakenOff is max(0,-store) + turnover, and a layer added against a debt raises turnover by one. The attack failed.

**The checker.** FungusGarden.counted returns 0 when unsafeSupport is true. While away that is minimumLayers <= storeTakenOff (line 600), and minimumLayers is the thinnest bed, at most 4. GardenAway.grow adds a debt for each crumbled layer, and FoodStore.takeCounted adds one for each layer the workers eat. NestLife.nurse feeds the queen, king and young only when nurseFoodLeft > 0. The Cathedral check on the line above (nest-1) is a separate cause. If only nest-1 is mended, Cathedral colonies will run into this one. Phase 7.1 has the same line at 475.

## alarm-1: A Phase 8 colony (one that grows and flies) does not have the finished Phase 7 defence, so its gallery stays open to raiders in most raids

choice, B, proven, in phase8

**Where.** RaidDefence.java:273-279 (closing rules), 159-172 (who closes), 253-256 (given up), 770-771 (a lost worker is ignored); Phase7Trial.java:25-29; FoodCycle.java enableFlightGuards / enableDefense / load (GUARDS check: 'mode != 1 || defense != null' throws)

**What happens.** The good closing-up scene (another worker takes over, a lost worker is written off, the passage closes behind the last carrier) runs only in the Phase 7 defence scenes. A Phase 8 family still runs the older Phase 2 version. That one picks one worker at the moment of the break and never another. If she dies, or no worker was near the break, nobody closes the passage. If any other fleeing worker is killed, stung or carried off, the game keeps waiting for her, and after about 30 seconds it gives up. The older rule is stricter than the one in the normal game, which packs the gallery shut anyway. The two halves also exclude each other: a colony saved with both the flight guards and the Phase 7 defence is refused when the world loads.

**Steps.** 1. Have a Phase 8 household. 2. A Matabele major bites one of its galleries open. 3a. No worker is between the break and the closing place at that moment, or 3b. one of the fleeing workers is stung before she reaches shelter, or 3c. the worker chosen to close the hole is killed. 4. Wait 32 seconds: no plug is placed and the break is forgotten. It is only tried again when a major bites something else open.

**The player sees.** Raiders walk in through the broken gallery and nobody packs it shut behind the last carrier. Losing a single worker is enough to cause it, and that is normal in a raid.

**Natural colony or scene.** This is the code a natural Phase 8 colony and its daughters run whenever Matabele reach them. The better version is guided scenes only.

**Evidence.** trySeal, version TERMITE_TRIAL: 'if (plugger == null || plugger.isDowned() || ... ) return;' and 'if (breach.retreating.stream().anyMatch(id -> !id.equals(breach.plugger))) return;'. plugger is set once in brokenOpen (line 171, only if going is not empty) and never changed. The only removal from retreating is reachedRetreat. finishMember, called on death and capture, starts with 'if (!physicalMode()) return;', and retreatStopped returns for the trial version. Line 253 drops the break after plugGiveUpTicks * 3 = 600 ticks. physicalMode() is Phase7Trial.active, which needs a defence layout; only TermiteDefenseScene.java:83 sets one. enableFlightGuards refuses a colony with a defence, enableDefense refuses one with flight guards, and FoodCycle.load throws when both are present. Daughters never get a layout either. Phase-2-retreat.md says openly that the old version 'can leave a gallery open if a worker goes missing. Reassignment ... remain open'. Soldiers.md asks: 'Worker lost while sealing: another worker must reach the site.' Phase 7 kept that promise, but only for its own scenes.

**Idea for a fix.** When joining the games, let every 2.0 colony use the Phase 7 closing-up with the 7.1 repairs. Remove the rule that flight guards and defence exclude each other, in all three places (both enable calls and the load check), so that no saved colony is refused.

**The attack on it.** The older closing might still work, the strictness might be meant, or raids might be off limits. The strictness is meant: the comment says giving up 'never supplies a missing worker'. Replacing a dead closer is already named as unfinished work in the idea lists, and the plan is to join Phase 8 with 7.1. The owner has also set raids aside for a redesign. The code facts still hold when followed: one closer chosen at the break, no replacement, a killed fleeing worker never removed from the waiting list, forgotten after 640 ticks. Two parts are overstated. 'In most raids' is not measured by anything I found. A save with both guard systems cannot arise, because each switch refuses the other.

**The checker.** RaidDefence.trySeal returns for a trial colony without its living closer, or while anyone else is still in 'retreating', and removes the break after plug_give_up_ticks * 3 (200 * 3 after a 40-tick delay). retreatStopped and finishMember return early outside physicalMode, so losses are ignored. physicalMode is Phase7Trial.active, switched on only by the defence scene, and FoodCycle.enableDefense and enableFlightGuards exclude each other. Turning the Phase 7 closing on for ordinary growing colonies changes how raids play, so it belongs with the joining and the raid redesign. No Matabele live in the Phase 8 scenes today.

## alarm-5: A daughter colony never raises more than one soldier, and never a big one

choice, B, proven, in phase8, same cause as young-2

**Where.** Soldiers.java:113-121 (wanted), 231-244 (rankForNewNymph); FoodCycle.java:39-48 (enableFlightGuards refuses daughters)

**What happens.** The rule of one soldier for every four workers is given only to the two parent families of a flight scene and to the defence scenes. A daughter colony falls back to an early experiment that replaces a single small soldier. However large she grows, she wants one small soldier and no big soldier.

**Steps.** 1. A new pair founds a colony and it grows. 2. At 12, 50 or 150 workers, look at the colony list: it wants 1 minor and 0 major.

**The player sees.** The mother colony has soldiers of both sizes, while her daughter has one small soldier for life. Big soldiers and their young never appear there.

**Natural colony or scene.** Every daughter colony. Natural once the games are joined.

**Evidence.** wanted: outside Phase7Trial.active and flightGuards, 'if (FoodCycle.active(colony)) return rank == Rank.MINOR && ... ? 1 : 0', with the comment 'The earlier first-soldier experiment only replaces one minor. No new major allocation.' Daughters run the food cycle (Phase8DaughterBinding.java:131, enableProcessing). enableFlightGuards refuses a colony with a birth record and needs food mode 1, while daughters have mode 2. rankForNewNymph uses wanted for them. README.md and Nursery.md give the 20% target for mature colonies, and I found no note that excludes daughters.

**Idea for a fix.** Ask the owner and Astra whether daughters follow the same one-in-four rule. If so, use Phase7SoldierDemand for every 2.0 colony. It changes how daughters grow, eat and fight, which is why it is listed as a choice.

**The attack on it.** Attack: a daughter might be given the soldier plan somewhere else, or the limit might be deliberate. I searched all callers. enableFlightGuards refuses any colony with a birth record and any colony not in mode 1, and daughters are mode 2. No other path gives them the plan. The limit is deliberate as trial scope: the FoodCycle comment says enrollment must never be inferred from a royal pair, and Soldiers says 'No new major allocation'. So this is an unfinished decision, not a fault.

**The checker.** Soldiers.wanted 113-121: without Phase7Trial or flightGuards, an active food cycle returns 1 for MINOR when the garden can support it and 0 for MAJOR, whatever the worker count. rankForNewNymph 231-248 follows that. Phase8DaughterBinding 131 only calls enableProcessing. It does not match the owner's decided 20% soldiers, so it needs an answer when the games are joined.

## care-1: A colony that reaches its full 200 workers fills its nursery with finished young who cannot grow up, so it stops raising new soldiers and new winged termites and can rarely launch a flight

choice, B, proven, in phase8, same cause as young-1

**Where.** Brood.java:1197-1198 (hatchLarva); NestLife.java:277-278 (growUp); Phase8Development.java:385-409 (fedBrood, recruit, earnedBroodCycle) and 541-543; Phase8FlightRuntime.java:226-228

**What happens.** In this build an egg is fixed as a worker early on. Once 200 workers are alive, a young worker that has eaten all its meals simply waits. The older rule, which turned a waiting one into a soldier if soldiers were short, is switched off for these colonies. The nursery holds only ten young. The waiting workers pile up until all ten places are taken, and then the queen lays nothing and no young are fed. The flight rule needs young to have been fed within the last 2,200 ticks (under two minutes), so a colony at its best strength counts as not ready. It picks no new winged young, and any winged adults already waiting may not leave.

**Steps.** 1. A colony of this kind grows to 200 workers. 2. Young workers finish eating but may not grow up, and one by one they take all ten nursery places. 3. The queen stops laying and nurses stop feeding young. 4. About 2,200 ticks after the last meal, the colony loses its flight readiness. 5. A place opens only when a worker dies. From old age alone that is about three a day at 200 workers.

**The player sees.** The biggest, healthiest colony sits with ten full babies and a queen who no longer lays. Soldiers lost in a fight come back only as fast as workers die. On a perfect rainy dusk the winged termites usually stay home, while a colony of 160 workers would fly.

**Natural colony or scene.** Yes in principle: ordinary growth, laying and feeding code runs it, with no guided scene needed. It needs 200 workers, though, and the best test colony so far reached about 107, so nobody has seen it yet. The normal game still turns waiting young into soldiers.

**Evidence.** hatchLarva returns false at max_workers for any committed worker before it reaches the soldierWanted branch. NestLife.growUp does the same for young that are numbers. brood max_young is 10 and max_workers is 200. QueenCare.layInStream (459-460) refuses while the brood is full. fedBrood is called only from Nutrition.java:54, when young are actually fed. earnedBroodCycle needs lastBroodMeal within one cycle, and tick (541) wipes the record otherwise. recruit, reproductiveReady and commitDeparture (241) all need it, and Phase8FlightRuntime.fed uses reproductiveReady as the launch gate. The only bypass is the prepared demonstration (controlledPrepared). Each death gives a short spell of feeding, so readiness comes back briefly; my rough figure is a small part of the day. Reproduction.md point 1 says a colony of 150 or more should raise winged young ahead of the rains and treats 200 as the mature target. I found no note about what happens at 200. The rule that a young one's caste is never changed looks deliberate.

**Idea for a fix.** For the owner and Astra to choose: do not count finished, waiting workers as taking a nursery place for soldier and winged young; or stop laying worker eggs near 200 and keep some places free; or let a full, well-fed colony count as ready to fly without a recent baby meal.

**The attack on it.** The queen lays no more than is needed, or a waiting worker turns into a soldier, or female eggs become soldiers first so the places never all fill with workers. I followed the choice at the first meal, the old redirect and the laying gate. The design notes (Code-review.md, 'Committed young') ask for the redirect to be off, so the waiting itself is meant.

**The checker.** Brood.hatchLarva at the worker cap: `if (committedWorker(...) || firstSoldierTrial()) return false`. NestLife.growUp has the same `continue`. chooseAtFirstServing fixes every male egg as a worker, and every female when no soldier is wanted. isFull = countBrood >= max_young (10), and QueenCare.layInStream needs !isFull. A full nymph is not fed, so fedBrood is not called. earnedBroodCycle needs a brood meal within 2,200 ticks (1,200 + 5 x 200). At 200 workers and a 60-day life, about 3 deaths a day free one place at a time, so a cycle of meals 2,200 ticks long will rarely form. Not seen in play: the best colony had 107 workers.

## care-2: The king's ordinary daily meal cancels the colony's readiness to fly every day

bug, B, proven, in phase8, same cause as flight-start-1

**Where.** KingCare.java:96 (wantsFood); Phase8Development.java:361-373 (recentlyCared, parentsReady), 385-397 (fedBrood) and 541-543 (tick)

**What happens.** The king asks for food only once a full day (24,000 ticks) has passed since his last meal. The flight rule says both royals must have been fed less than 24,000 ticks ago. These are exact opposites, so the moment he gets hungry the colony stops counting as ready, however quickly a nurse comes. The colony also loses the feeding record it had built up. After he is fed it must start again with a meal harvested from the garden and then keep the young fed for another 2,200 ticks.

**Steps.** 1. A colony has 150 or more workers, both soldier kinds and a steady food supply. 2. The king was last fed around sunset the day before. 3. A day later he wants food and readiness drops at once. 4. A nurse feeds him, but readiness takes at least 2,200 more ticks. 5. The dusk flight window is only 1,800 ticks long, so it can pass completely.

**The player sees.** After the right rain and on a clear dusk, a strong, fed colony with winged adults waiting launches late or not at all, for no visible reason. His next mealtime moves only by the time a nurse took to reach him, so the second and last dusk after that rain can fail the same way. New winged young are also not chosen during that part of every day.

**Natural colony or scene.** The daily loss of readiness happens in any lineage colony of 150 or more workers. Unguided flights run only in the flight scene for now, and none has yet qualified there. The prepared demonstration skips this check.

**Evidence.** wantsFood is now - lastFed >= mealIntervalTicks. recentlyCared is now - lastFed < interval, using the same worker meal interval. A failed parentsReady sets qualifyingSince and lastBroodMeal to -1, both in the once-a-second tick and in fedBrood, and earnedBroodCycle then needs a full new cycle (broodCycleTicks = 2,200). Phase8FlightClock allows dusk 12000 to 13800 and at most two windows. Phase8FlightRuntime.liveGate and commitDeparture (241) both check it. No guard gives the king's trip any slack. The queen is safe because her clock is refreshed while she is satisfied (QueenCare 656-658). By my arithmetic a whole dusk is lost only when his mealtime falls in roughly the 600 to 1,500 ticks before dusk; at other times near dusk the window is only shortened. The mismatch is also noted in one line in docs/plans/termites-2-ideas/colony-life.md, section E, but it is not in the known-bug lists.

**Idea for a fix.** Give the flight check some slack beyond the king's mealtime, for example a quarter of a day, so he fails it only when he is really being neglected. That leaves how and when he eats unchanged.

**The attack on it.** A nurse feeds the king before his day is up, or the readiness check allows some slack, or the design wants a pause while he is hungry ('living recently fed royals'). I looked for any earlier feeding of the king and for a second threshold.

**The checker.** KingCare.wantsFood: now - lastFed >= mealIntervalTicks. Phase8Development.recentlyCared: now - lastFed < the same mealIntervalTicks. The only feeding paths (FeedLarvaGoal near, fedAway far) both wait for wantsFood, so no meal can arrive in time. tick() runs once a second and sets qualifyingSince to -1 as soon as parentsReady is false. fedBrood then needs a fresh garden meal and 2,200 more ticks. So a king fed exactly on schedule still counts as not recently fed once a day, which the design cannot want. Same fault as flight-start-1. Judged B like it, because a whole flight can be lost.

## flight-land-1: In daylight, grass creeps into the nest the pair is digging, and the pair then gives the nest up

bug, B, proven, in phase8

**Where.** Phase8Settlement.java:249-263 (knownShell), 347, 368, 466-479 (releaseAltered); Phase8FlightScene.java:616-622; Phase8Arena.java:63-76; Phase8Household.java:63-64; client/TermiteSandbox.java:52-55

**What happens.** While digging, the pair keeps checking that every block around the new nest is exactly what it was at the start. The floors must be plain dirt. In Minecraft, grass in daylight turns dirt into grass up to three blocks below it when there is air above that dirt. The new nest's floors lie exactly three blocks under the surface grass. As soon as one floor block turns to grass, the check calls the site changed, the claim is dropped, and that place can never be used again because it is half dug.

**Steps.** Play the supplied sandbox (its sun is held at clear day, random ticks stay at the normal 3). Run lineage-flight-pair, lineage-prepare for both parents and lineage-flight-weather. A pair lands, meets, walks to a marked plot and starts digging. Within seconds to a minute or two a floor block turns to grass. The check runs every 30 ticks and the claim is abandoned.

**The player sees.** The pair stops in the middle of digging, leaves an open hole and lets go of each other. They may start again on another plot, where the same thing can happen, until all three plots are spoiled. If the private dawn has passed, both simply vanish. Often no daughter colony ever appears in the daylight sandbox.

**Natural colony or scene.** Only the guided flight today. It carries over when joined if the same exact-block check is kept. At real night the grass does not spread, so there it would hit pairs that start before full dark, are still digging after sunrise, or dig near torches.

**Evidence.** preparedState gives DIRT for every y below -1. The room is at y -3, so its floors are at y -4, and the surface grass is at y -1. Vanilla SpreadingSnowyDirtBlock.randomTick tries nextInt(5)-3, so down to -3, needs light 9 or more only at the source, and needs only a see-through block above the target. knownShell compares with 'actual != expected', so one GRASS_BLOCK fails it. releaseAltered then calls abandon and the scene calls dropPair. available() needs an untouched shell with mask 0, so the plot is dead. My estimate: 9 grass sources per floor block give about 0.0006 per tick per open floor block, with 13 such floor blocks (shaft bottom, 3 tunnel, 9 room). A dig of 400 to 1,000 ticks would then usually get at least one. Phase8Household.java:63 already knows this ('vanilla grass spreads three blocks down into lit rooms') and uses coarse dirt, but only round the parents, not in the daughter plots. No guard found: no spread event or random-tick block in the sandbox. Game tests would not show it, because GameTestServer sets RULE_RANDOMTICKING to 0. The long runs that did use random ticks 3 were hands-off growth runs, and I found no founding among them.

**Idea for a fix.** Let the check accept grass block wherever dirt is expected (both are diggable soil), in knownShell and in dig's target test. Nothing the termites do would change.

**The attack on it.** The grass might not reach the floor, the arena might be dark, random growth might be off, or the digging might be too quick. The room is one high at depth 3, so its floor is dirt at depth 4, exactly three below the surface grass, which is the farthest vanilla grass spreads. It needs light only at the grass, not at the target. The sandbox stops the day clock at clear day, and lineage scenes do not set night; the status text says 'clear day'. Random ticks stay at the default. With about 28 floor blocks opened over at least several hundred ticks, some block turning is close to certain. Astra knew the effect: Phase8Household swaps the parent's surface for coarse dirt for this reason and says 'never in daughter plots'. I believe the test server runs with random ticks off, which would explain why the guided tests pass.

**The checker.** Phase8Settlement.knownShell demands the exact prepared dirt for every block of the box. releaseAltered runs every 30 ticks and abandons on any difference, and seal() demands the same shell. The half-dug plot can never be reserved again. Lowered from A: only the guided scene runs it, and in a natural flight the digging happens mostly after dark, when grass does not spread. In a sandbox left at night by an earlier scene it does not happen either.

## flight-land-2: A pair walking to its nest site stops for good in front of anything about 8 blocks wide, such as the mother Cathedral

bug, B, proven, in phase8

**Where.** Phase8FlightScene.java:346-358 (nextWaypoint); Phase8Tandem.java:155-168, 234-263 (guide, lead, walkLocal); Phase8FlightRuntime.java:559-567, 573-577

**What happens.** The female walks toward the nearest free plot in straight steps of up to 7 blocks. If the spot 7 blocks ahead is inside something solid, she tries only one block further and one block to each side. If all four are blocked she stands still and asks the same question again, for ever. She never tries to go round. The ten-second release only counts when the two are apart, and the dawn ending only counts for single adults, so nothing ever ends it.

**Steps.** Guided flight at a colony whose Cathedral has grown. A pair meets on the north side of the mound. The plots are on the south side, so the straight line runs through the mound. She stops within 7 blocks of it.

**The player sees.** A tandem pair stands facing the mound (or later a rock, pond or building) and never moves again: not at dawn, not after days, not after reloading.

**Natural colony or scene.** Guided flight today. It will matter much more on natural land with ponds, rocks and trees. The same straight-line spot also ignores the height of the ground, so slopes would stop her too.

**Evidence.** walkLocal returns false when the target cell has a collision shape or water, so no path is even asked for. lead() tries target, target+1 ahead, and target 1 left and right. The Cathedral's dome has a radius of about 4.7 at full size (MoundPlan.java:421) plus buttresses, so a central crossing is 9 or more blocks and no spot 7 or 8 ahead is free. nearestSite picks the same plot again every time. observe() returns CONTACT each tick, which clears separatedSince. In ground() paired adults are skipped before the dawn test. release() works only on a DIGGING claim, which does not exist yet. A narrower obstacle is passed because the path itself may bend. I followed this in the code and did not see it happen. The Cathedral must be well grown, so a short guided trial may not show it.

**Idea for a fix.** When all four spots fail, try spots further to the left and right (3, 5, 7 blocks), or keep one chosen side until she is past the obstacle. If she makes no progress for a long time, choose another plot.

**The attack on it.** The shoulder tries, a new angle on the next plan, the separation release or dawn might free her. lead() tries only the point, one block beyond and one to each side. Each is refused when it lies in a solid block. She does not move, so the next question 10 ticks later is identical. The male stays touching, so there is no release, and dawn skips pairs. I also checked whether a pair can be there: landings reach 47 blocks, so in the two-parent scene one can land north of the second mound with the nearest plot straight behind it, and a pair west of the first mound sent to the center plot also crosses it.

**The checker.** Phase8FlightScene.nextWaypoint gives a point 7 blocks ahead in a straight line. Phase8Tandem.walkLocal returns false when that block has a collision shape, and lead() has only four tries. The full Cathedral is about 9 blocks wide at the ground (domeRadius 4.7 in MoundPlan), so from its edge the point and the one beyond are both inside. The scene's comment says the controller 'can try adjacent waypoints around an obstructed cell', so going round is intended. Today's mounds often stop small (part 1, bug 1), which makes it rarer for now.

## flight-land-3: When one pair closes its nest, a second pair digging on the next plot is thrown out of its half-dug home

bug, B, proven, in phase8

**Where.** Phase8Settlement.java:266-275 (available), 234-241 (foreignOccupant), 466-479 (releaseAltered); Phase8FlightScene.java:616-622; Colony.java:1035-1038; Phase8Arena.java:57-60

**What happens.** A finished daughter colony claims the land 24 blocks round it, and the plots are only 23 apart. That rule is checked only against finished colonies. A second pair may therefore reserve and dig the neighbouring plot. As soon as the first pair closes its nest, the second pair's site counts as somebody else's land and is taken away within 30 ticks.

**Steps.** lineage-flight-pair with two males and two females. One pair digs the center plot and another the west or east plot at the same time. The first pair seals.

**The player sees.** The second pair stops digging and lets go, leaving an open pit. If the private dawn has passed they disappear at once. Otherwise, if the center plot was taken, no plot is left for them and they stand about together for good.

**Natural colony or scene.** Guided two-parent flight today. Natural once joined, because flights from nearby mounds are meant to overlap.

**Evidence.** nestArea uses max(24, food radius), and the macrotermes food radius is 24. Site bounds reach 3 blocks each side, so neighbours 23 apart overlap. available() refuses only the same plot number, overlapping members, and existing colonies, never a neighbour that is already reserved. After the first birth, dig() is refused by foreignOccupant and releaseAltered's foreignSite is true, so the claim is abandoned and the pair dropped. docs/termite-phase8b.md says a center daughter excludes its neighbours and that pairs may stay without a plot. It does not say a digging pair should be evicted, and Reproduction.md says to reject claimed sites when choosing the ground.

**Idea for a fix.** When a pair picks a plot, treat a plot another pair is already digging as taking the same room a finished colony would. The second pair then chooses another plot at the start.

**The attack on it.** The second pair might never be allowed to start next door, or the finished daughter might be exempt like the parents. The site choice checks finished colonies and the same plot only, so while the first pair is still digging the neighbouring plot is open to a second pair. Only the parents are exempt in releaseAltered. The numbers are close, so I worked them out: nestArea reaches 24 blocks from the nest, plots are 23 apart, and the neighbour's box starts 20 blocks away. They overlap. West and east are 46 apart and do not affect each other.

**The checker.** Phase8Settlement.available checks foreignOccupant and occupied plots but not a nearby plot still being dug. Once bindSealed registers the daughter, releaseAltered finds c.nestArea().intersects(g.bounds) and abandons the second claim within 30 ticks; dig() refuses at once. The scene then drops the pair, and after dawn they fail and vanish. It needs two pairs digging side by side in the two-parent flight.

## flight-land-4: Standing close to watch the pair dig stops the digging, and after about two minutes they give up

bug, B, proven, in phase8

**Where.** Phase8Settlement.java:234-241 (foreignOccupant), 331-337, 363-368, 545-562 (release); Phase8DaughterBinding.java:189-193; TermiteSandboxCommands.java:223-228

**What happens.** Nothing may be dug while any living creature other than the pair is inside the plot's box, about 7 blocks wide and 10 long, from the room up to one block above the ground. The player counts, even as an invisible spectator, and so do animals and armor stands. After 2,400 ticks with no new bite the claim is given up and the half-dug plot is spoiled.

**Steps.** In the guided flight, walk up to the hole, or fly into the room in spectator mode, and stay to watch. At normal speed that is two minutes. With /termites speed 5 it is 24 seconds.

**The player sees.** The two termites freeze in their hole as long as you look closely, then climb out, separate and leave an open pit. Nothing explains why.

**Natural colony or scene.** Guided today. Natural once joined, and there passing animals would do it too.

**Evidence.** foreignOccupant uses getEntitiesOfClass(LivingEntity, bounds, own test). That form does not leave out spectators (EntityGetter only adds NO_SPECTATORS in the form without a test). dig() and seal() both refuse on it. release() starts a stall when row.last does not change and abandons at LEASE = 2400. available() then needs an untouched shell, so the plot is lost. The box starts 8 blocks north of the hole, and the game's own 'lookout plots' puts the player 9 north, only about 0.2 block outside it, so one small step forward stops the work. The closing block itself is already guarded against burying somebody only in part, so some check on people in the way is sensible, but a watcher on the surface is not in the way.

**Idea for a fix.** Refuse only when somebody is inside the exact block being dug or closed, ignore spectators, and do not count waiting for a visitor as giving up.

**The attack on it.** Waiting while somebody stands in the plot may be a meant safety rule, spectators might be left out by the game, and the wait might not count toward giving up. The rule is sensible for the moment of digging or closing. But the search with a filter does not skip spectators, and the filter leaves out only the two founders. The give-up timer runs on 'no new bite' and does not ask why. The scene's own lookout stands 9 blocks north, just outside the box, so watching from there is safe; walking up to the hole is not.

**The checker.** Phase8Settlement.foreignOccupant counts any living LivingEntity in the plot box, which reaches one block above the ground. dig() and seal() return without changing row.last. release() then abandons once 2,400 ticks have passed since the start and since the last bite. knownShell(…, 0, …) means that half-dug plot is never offered again. One correction: they let go inside or beside the hole and may pair again at once; they do not neatly climb out first.

## flight-land-5: A pair that finds no free plot stays for ever, and enough of them end the flights

choice, B, proven, in phase8

**Where.** Phase8FlightScene.java:313 (at most 8 pairs), 360-374; Phase8FlightRuntime.java:573-580; Phase8DepartureLedger.java:29, 119-148; Phase8Development.java:120-124

**What happens.** An adult still alone at dawn is counted as failed and disappears, as designed. A pair is never counted as failed, even when there is no home left for it. It does not get hungry, does not age and is never removed. Each such pair keeps one of 8 pair places and two of the mothers' 32 departure places.

**Steps.** Let several flight seasons pass once the plots are used up or spoiled. Every flight can add new pairs with nowhere to go.

**The player sees.** More and more pairs stand on the savanna for good. After eight of them no new pair can form, and with enough of them a mother colony stops sending out flights.

**Natural colony or scene.** Guided today. It needs a decision before the flight becomes natural.

**Evidence.** nearestSite returns null, so guide() stops the female while contact goes on, and ground() skips paired members before the dawn test. writePair refuses a new pair at pairs.size() >= 8. Only ended rows can be packed away to free one of the 32 places, and an active pair's rows are not ended. docs/termite-phase8b.md knows the first half ('may then remain linked indefinitely') and calls the limits fit for a throwaway test, so the open question is what a natural game should do.

**Idea for a fix.** Decide with Astra how such a pair ends, for example a paired couple without a claimed site also counts as failed at the next dawn.

**The attack on it.** The pair might be ended at dawn, by hunger, by separation or by the ledger, or the design may say what happens. Dawn only looks at loose adults, because paired ones are put in 'paired' first. Hunger covers only adults at home. With no target the female stands still and the male stays in touch, so the ten-second release never fires. The notes only settle unpaired adults at dawn. One part of the claim is wrong: at most 8 pairs can exist, so waiting pairs hold at most 16 of a mother's 32 places. The mother does not stop flying because of them. Instead no new pair can form, and later fliers all fail at dawn.

**The checker.** Phase8FlightScene.nextWaypoint returns null when nearestSite finds nothing; Phase8Tandem.guide then stops her. Phase8FlightRuntime.ground skips paired bodies in the dawn loop. writePair refuses a ninth pair. It can show after one flight, because one nest on the center plot makes both neighbouring plots unavailable. What a homeless pair should do is not written down, so it is the owner's call.

## flight-start-1: The king's ordinary daily meal switches the whole colony to 'not ready to fly', often right at dusk

bug, B, proven, in phase8, same cause as care-2

**Where.** Phase8Development.java:365-377, 541-543, 405-409, 390-392; KingCare.java:91-97; FeedLarvaGoal.java:128; Phase8FlightRuntime.java:194, 226-228

**What happens.** A colony may only fly while the king's last meal is less than 24,000 ticks (one day) old. But the king only starts asking for food when his last meal is exactly 24,000 ticks old. So on every meal round there is a time when he counts as 'not recently fed', from the moment he gets hungry until a nurse reaches him. The colony checks this once a second. The first check that sees it wipes the 'one full brood cycle with garden meals' that the colony had earned. That cycle must then start again with a fresh garden meal to a young one, and takes at least 2,200 ticks more. A dusk is only 1,800 ticks long, so one ordinary royal meal at the wrong time costs the whole dusk. His next meal comes about one day later, so the second dusk of the same rain is usually hit too.

**Steps.** 1. A healthy colony with 150 or more workers, both kinds of soldier, both royals and winged adults waiting. 2. It has rained and a clear dusk starts. 3. The king's last meal passes 24,000 ticks shortly before or during that dusk. 4. parentsReady() turns false, tick() resets qualifyingSince to -1, 'prepare' turns false, and the workers do not open the exits, or close them again. 5. A nurse feeds him. The colony still has to wait for a new garden meal to a young one plus 2,200 ticks, and by then the dusk is over. 6. About a day later the same thing happens at the second dusk.

**The player sees.** A large, well fed colony with winged adults ready lets a perfect evening after the rain pass. The exits stay shut, or close again halfway through the flight. For some colonies this repeats rain after rain.

**Natural colony or scene.** Yes. This is the rule for unassisted colonies. Only the prepared trial is exempt. No colony has reached 150 workers yet, so it has not been seen in play.

**Evidence.** recentlyCared() needs now - lastFed < interval, and interval is worker().mealIntervalTicks() = 24000 in macrotermes.json. KingCare.wantsFood() is true only when now - lastFed >= that same 24000, and FeedLarvaGoal:128 is the only place where a real nurse feeds him, so there is always a gap. Phase8Development.tick:541 resets qualifyingSince and lastBroodMeal when !parentsReady. fedBrood:391 then needs a 'harvested' meal to start again. earnedBroodCycle needs now - qualifyingSince >= broodCycleTicks = 1200 + 5*200 = 2200. DUSK_START to DUSK_END is 1800 ticks. Astra's field runs show how long the gaps are: 11, 11 and 14 king meals in 390,220 ticks, so one meal every 28,000 to 35,000 ticks (Phase-8-savanna-results.md). Guards checked: none bridges the gap. Only the prepared trial (controlledPrepared) skips the rule. The queen does not have this problem, because she is fed long before a day is over. The design (Reproduction.md, point 1) asks for both royals alive and a full brood cycle with garden meals. A king waiting for his normal meal is not the 'hungry colony' that rule is about.

**Idea for a fix.** Give the king's freshness check some room above his meal interval, for example count him as cared for until he has clearly waited too long. Or let a short wait pause readiness without wiping the earned brood cycle. His meals and the food numbers stay as they are. It does make flights somewhat more frequent, so tell the owner.

**The attack on it.** The loss is short and seldom meets the dusk, or the flight code ignores a brief gap once exits are open. I checked how the flight code uses readiness and how long the dusk lasts.

**The checker.** Phase8FlightRuntime.sampleAndPrepare: prepare needs fed() = reproductiveReady = parentsReady and earnedBroodCycle, every time it looks. With prepare false, prepareFlank closes an open exit and returns before any launch. commitDeparture checks the same two again. The dusk is 12,000 to 13,800 (1,800 ticks) and re-earning takes at least 2,200. Correction to 'often right at dusk': it costs the dusk only when his mealtime falls from about 2,200 ticks before dusk to its end, roughly one day phase in five or six. Because his mealtime moves only by the nurse's delay, such a colony is hit at both dusks and probably at later rains too. No colony has reached 150 workers yet, and the prepared trial is exempt.

## flight-start-2: Closing and reopening the world cancels the coming flight, up to two game days ahead

bug, B, proven, in phase8

**Where.** Phase8FlightClock.java:62-68, 75, 92-98, 112-114; Phase8FlightRuntime.java:161-163

**What happens.** The colony's flight clock must see the weather on every single tick. If even one tick is missing, it forgets the dry day it had counted. If the rain had already passed, it marks both remaining dusks as spoiled until the next dry day and rain. After a restart the game runs for a moment before the player is in and the nest's land is active again, so some ticks are always missing there. The design says a reload must preserve the flight window. The clock's own unit tests expect that too, but they test a reload with no missing tick, which does not happen in the real game.

**Steps.** 1. A colony is ready to fly. 2. During the dry day, the rain, the flight or the time between the two dusks, the player saves, quits and opens the world again. 3. The server ticks before the nest is active, so line 161 skips the clock for those ticks. 4. The first new sample is not consecutive: weatherTicks = 0, rainAfterDry = false, and interrupted = true if the rain had ended. 5. The coming rain no longer counts, or both dusks are lost. Adults that had not left yet stay at home.

**The player sees.** You stop playing for the night before the flight, or in the middle of it. When you come back the exits close, the remaining winged adults stay inside, and nothing flies until another full dry day and another rain. Somebody who never plays about 21 minutes in a row beside the nest never sees a flight.

**Natural colony or scene.** Yes, in every flight scene, prepared or not, and in the joined game.

**Evidence.** consecutive = gameTick - lastTick == 1. When false: weatherTicks = 0, rainAfterDry = false, interrupted |= spell != UNSET. Line 96 returns before any dusk opens while interrupted, mayPrepare returns false while interrupted, and only a new qualified rain clears it (line 80). The clock is only fed when isPositionEntityTicking(parent centre) and the colony is not away. Everything is saved correctly: the reading is lost only through the gap. Phase8FlightClockTest checks that a gap spoils a spell, and separately that reload() keeps the second dusk, where reload() leaves no gap. Reproduction.md line 47: 'Reload during emergence ... Preserve ... flight window'. That a long absence proves no dry weather is meant, and I do not report that part. The size of the gap after a restart is my reading of how Minecraft starts, not measured. If the nest lies in the few chunks that are always active at the world spawn, there may be no gap.

**Idea for a fix.** Accept a short gap right after loading (seconds, not minutes) if the sky and the rain are the same as in the last saved sample. Keep the strict rule for real absences.

**The attack on it.** Three attacks. (1) The nest may already be ticking on the first tick after a restart, so no gap occurs. Not so: line 161 needs the mound's own chunk to be entity-ticking. The sandbox mound is 36 blocks south and 20 sideways of spawn, outside the few chunks around spawn that tick without a player. The server clock moves on before the player has joined and the land is up. (2) A saved record might heal the gap. read() restores lastTick unchanged and nothing bridges a small gap. (3) The gap rule is meant: the comment says never award unseen weather, and the unit test aGapDoesNotProveDryWeatherOrReopenLostDusk demands it for real absences. But Reproduction.md also says a reload must preserve the flight window, and the clock's reload tests only cover a reload with no missing tick. In this scene the weather is worked out from the game tick anyway, so nothing is truly unknown.

**The checker.** Phase8FlightRuntime 161-163 skips the clock while the mound is not ticking. Phase8FlightClock 62-68: gameTick - lastTick != 1 sets weatherTicks = 0, rainAfterDry = false, and interrupted = true if a spell exists. Line 96 then never opens dusk, and mayPrepare (114) is false. Only a new full dry day plus rain clears interrupted (75-80). The same happens when the player walks out of ticking range, but that case is intended by the test, so a repair should only cover the short reload gap.

## flight-start-3: One moment with an empty garden wipes the right to fly, and grown colonies' gardens were empty in about nine out of ten looks

choice, B, proven, in phase8

**Where.** Phase8Development.java:376, 541-543, 391-392; Phase8FlightRuntime.java:194; Phase8Development.java:241-242

**What happens.** To raise winged young and to fly, the colony must have at least one uneaten food tip in the garden at every check, once a second, for a whole brood cycle (2,200 ticks) and on through the dusk. If the nurses take the last tip for one second, the earned cycle is wiped and must start again, and exits that are open are closed. In the best colonies so far the nurses use up tips as fast as they grow.

**Steps.** 1. A colony grows to 150 workers. 2. Nurses carry off the last tip in the garden, as they do all the time. 3. The next check sees 0 counted tips, parentsReady() is false, and qualifyingSince goes back to -1. 4. This repeats before 2,200 ticks have passed, so the colony raises no winged young, or loses the dusk if they already exist.

**The player sees.** The colony may reach 150 workers around day 22 and look healthy, but winged adults are not raised, or never leave.

**Natural colony or scene.** Yes, it applies to every unassisted colony.

**Evidence.** parentsReady() ends with colony.nurseFood().counted(level) > 0. tick() is run by the colony once a second and resets the cycle on the first failure. Measured (Phase-8-savanna-results.md): the field colonies with 104 to 107 workers had zero reachable tips in 85, 86 and 92 of 96 samples, while they still delivered 494 to 529 meals to the young. Those were snapshots, and the colonies were still growing, so a full-grown colony may have more spare food. That is not measured. I call it a choice because the design says 'require adequate food', and the owner has said the food numbers are right. How strict 'adequate' should be decides how often flights happen.

**Idea for a fix.** Ask the owner and Astra: should 'adequate food' mean 'never empty for one second', or 'the young and the royals were really fed during the last brood cycle'? The code already tracks the second one. The planned test with a prepared colony of 150 would show how much it matters.

**The attack on it.** The design asks for exactly this: counted food is one of the listed flight conditions and 'a hungry colony prioritizes recovery'. Also, the empty looks are snapshots from colonies of about 105 workers or fewer, not from one of 150. Both points hold, but they make it a choice, not wrong.

**The checker.** parentsReady ends with `nurseFood().counted(level) > 0`. tick() resets qualifyingSince at any one-second check where it is false, and the flight code asks the same at every look. FungusGarden.counted is simply the tips standing on the combs plus what is owed, so one moment at zero is enough. Astra's results show 85 to 92 of 96 late samples empty even with plentiful grass, so a run of 2,200 ticks with a tip at every check looks unlikely. The size of the effect at 150 workers is not measured. Whether to judge food over a longer time instead of at one moment is for the owner and Astra.

## forage-4: A parent colony left alone eats only plants its workers had already confirmed; nobody looks for new ones

choice, B, known, in both

**Where.** FieldLife.java:487-490, FieldLife.java:549, FoodMap.java:181, BarePatches.java:159, BarePatches.java:192-196

**What happens.** When no player is near, the colony lives on as numbers. Those numbers may fetch food only from plants a real worker has already cut and confirmed. Plants that were only reported do not count, and nobody scouts for new ones. Regrown tufts become known again only when their land is loaded.

**Steps.** 1. A parent colony has a few confirmed plants. 2. The player goes far away for many days. 3. The confirmed plants are used up. 4. No new food comes in until a player is back.

**The player sees.** After a long absence the store is much smaller than before, although unused dry grass stands all round the mound.

**Natural colony or scene.** Yes, in every parent colony left alone for long.

**Evidence.** FieldLife sends only majors out in the numbers and skips the general foraging by the land while the investigation rule is on. FoodMap.knows refuses unconfirmed reports for the numbers. This looks like a rule made on purpose (no anonymous harvest), so it is a question for the owner and not a bug. Part 1's choice A touches the same subject but names daughter colonies only; this is the parent side of it.

**Idea for a fix.** If the owner wants it: let the numbers confirm one already reported plant now and then, at the pace real investigators do.

**The attack on it.** Known already, or refuted by plants learned without a report: BarePatches.learn and food touched from inside enter 'known' without needing confirmation. I also compared it with part 1's full text.

**The checker.** Part 1 finding away-2 (choice A) already says it in its full text: 'Parent colonies are better off but also limited: only their big workers gather unseen, only from plants already known, and the older safety net is switched off for them as well'. The code agrees: FieldLife.forageWith asks knows(plant, null), which refuses an unconfirmed report, and forageByTheLand needs experiment == null. The only new detail is that a reported plant must also be confirmed by one real return.

## garden-2: In a daughter colony, a small worker that picks up a loose piece of grass can never hand it over if no big worker is younger than 3 days, and it starves with food in its jaws

bug, B, proven, in both, same cause as grass-story-1

**Where.** framework/entity/goal/StoreFoodGoal.java:69 and :164 (only a young big worker may collect), :203-206 (the carrier waits), :123-128 and :245-249 (retry for ever); savanna/colony/FungusGarden.java:62-65; framework/entity/goal/EatGoal.java:78; framework/entity/WorkerHunger.java:61-76

**What happens.** In daughter colonies only a big worker may chew grass and press it into the garden. A small worker that carries a piece has to wait at the bed until a big worker takes it. But the game lets only big workers under 3 game days old come and take it. Older big workers press their own pieces and ignore the waiting one. If no young big worker is alive, the small worker offers its piece, gives up after a minute, tries again two seconds later, and so on without end. It never puts the piece down. A worker with something in its jaws cannot eat, so it starves 3 game days after its last meal. Its piece then falls to the ground, and if it lies outside, the next small worker can pick it up and end the same way.

**Steps.** 1. A daughter colony has its first comb, so hunger counts. 2. No new big worker has grown up in the last 3 game days. This happens when growth stalls at the first five (little grass in the small plot, or few eggs), or after the queen dies. 3. A loose piece of grass lies near the nest: a forager was killed and dropped it, or the builders cut a tuft out of the way. 4. A small worker fetches it and carries it to the garden.

**The player sees.** A small worker stands at a fungus bed with a stalk in its mouth, walks off, comes back and offers it again, for days. Older big workers pass by without taking it. Then it slows down and dies next to the food.

**Natural colony or scene.** Colonies in the delayed handoff mode only. In Phase 8 that is every daughter colony born from a flight. In Phase 7.1 only game tests switch that mode on, though the same code is there.

**Evidence.** canUse for a collector: `if (processing == null || !processing.processing() || !processing.processor(ant, true)) return false;`. In processor() the true means getAgeTicks() < nurseUntilTicks (72000 in macrotermes.json). The PREFER_YOUNG_TICKS relaxation in ready() is asked only of the carrier itself, and a small worker is never a processor (secondWorkerForm is false), so the 'after 3 seconds anyone' rule never helps it. After GIVE_UP_TICKS, `processing.processing()` leads to waitForBed() and spot = null, and dropSeed is never reached for version 1. EatGoal.canUse needs !hasFullMandibles(). WorkerHunger kills at starve_after_ticks 72000, with no exception for a carrier. It also cannot be folded into the numbers while loaded (mayGoIntoNest needs empty jaws, and AwayLife.pending keeps carriers). Small workers do get loads: GatherFoodGoal has no worker-form check once the first comb exists, while FoodMap.cutterPlaces keeps them from cutting plants. Design: Fungus-gardens.md says 'Either worker form can carry it home', 'A lone major can do the entire job' and 'If the processor is busy, the carrier retains the load'. Holding the load is meant, but the only living big worker refusing it for good is not. When the colony has no big worker at all, that is the open 'losing the only cutter' question and is not reported here. How often a daughter goes 3 days without a new big worker was not measured.

**Idea for a fix.** Let any free big worker collect a piece that has been offered for a while, by the same 'young first, then anyone' rule the carrier already uses for itself. That keeps the young ones first, as designed.

**The attack on it.** Attack: an older big worker may take the piece after a while, the small worker may drop it, or the design may want her to keep it. The design does say a carrier keeps her load when the processor is busy. It also says a lone major can do the whole job and that age should be relaxed first when workers are short. In the code, collecting always asks processor(ant, true), which means young majors only. The 60-tick relaxation applies only to the carrier's own chewing, and that never helps a small worker. After 1,200 ticks she calls waitForBed and keeps the piece. EatGoal refuses full jaws. The attack failed. The usual rescue is a young major growing up, since 2 of every 5 eggs become majors, so it needs a pause in growth plus a loose piece.

**The checker.** StoreFoodGoal 69 and 172 (young only), 129-134 (gives up but keeps the piece), 199-202 (offers without end) and 253-257 (retry after 40 ticks). FungusGarden.processor 62-65 requires the major form. EatGoal.canUse requires empty jaws. WorkerHunger kills at starve_after_ticks 72,000. nurse_until_ticks is 72,000, which is 3 days. GatherFoodGoal does not ask about caste. Only colonies in processing mode do this: every Phase 8 daughter, and only tests in 7.1.

## grass-story-1: In a daughter colony that has lost its big workers, a small worker that picks up a loose piece of grass can never put it down, cannot eat, and starves beside the garden

bug, B, proven, in phase8, same cause as garden-2

**Where.** savanna FungusGarden.java:62-65 (processor: only a big worker may press a piece in); framework StoreFoodGoal.java:200-203 (ready), :131-136 (gives up but keeps the piece) and :253-257 (waitForBed); framework EatGoal.java canUse (needs empty jaws); GatherFoodGoal.java canUse/take (nobody asks whether a big worker is left)

**What happens.** In daughter colonies only a big worker may chew grass and press it into the garden. A small worker who brings a loose piece home stands at the bed and offers it. If no big worker is alive, nobody ever takes it. The game has no point at which she lets go of it, and a worker with full jaws is not allowed to eat. So she stands there with her piece until she starves, three game days after her last meal. Every loose piece can hold one more small worker this way. When she dies the piece falls in the underground garden, where nobody looks for it (see the next finding).

**Steps.** 1. A daughter colony has laid its first comb (before that, loose pieces are ignored). 2. Its big workers die; the first five have only two. A big worker killed on her way home at ground level drops her piece there. Pieces are also left lying when termites clear grass for a wall or a runway. 3. At night a small worker finds the piece and takes it (GatherFoodGoal asks nothing about caste). 4. At the bed ready() calls processor(ant, ...), which is false for a small worker, so she only renews her offer. 5. After 1,200 goal ticks tick() calls waitForBed and ends the goal with the piece still held; 40 ticks later it starts again. 6. EatGoal.canUse returns false because hasFullMandibles() is true. 7. WorkerHunger kills her at starve_after_ticks (72,000).

**The player sees.** In a small daughter nest that lost its big workers, the remaining small workers stand at the garden holding grass, become slow, and drop dead one after another although there may be food on the comb. The colony loses the nurses who could have raised a new big worker.

**Natural colony or scene.** Only daughter colonies from a flight run this today, so it is trial code now. It becomes natural once the games are joined.

**Evidence.** FungusGarden.processor: `termite.secondWorkerForm() && (!youngOnly || ...)`, with no exception when no big worker exists. StoreFoodGoal.tick: `if (++ticks >= GIVE_UP_TICKS) { if (phase6Return() || processing != null && processing.processing()) { waitForBed(); spot = null; } else dropSeed(); }`, and waitForBed only sets retryAt. EatGoal.canUse: `|| ant.hasFullMandibles()` returns false. Guards checked: WorkerHunger does not empty the jaws; AwayLife.pending keeps the carrier a real body with her load; FoundingJobs only shares out roles; GatherFoodGoal.canUse and take only check the first layer and store room. Processing mode is switched on for daughters by Phase8DaughterBinding.java:131 (enableProcessing); parent colonies use mode 1, where a small worker presses the piece herself. The design expects this case: Worker-intelligence.md, 'If no major is available, minors can bring back loose fragments.' The losing-the-only-cutter question itself is known to be open; what is new here is that the small workers die with full jaws. I did not work out how often a new big worker grows up in time to rescue her. Phase 7.1 has the same waiting code, but nothing there founds daughters.

**Idea for a fix.** Keep the two-caste handoff as it is. Only when a carrier has gone hungry, or no living big worker is left in the colony, let her lay the piece down beside the bed so she can eat. Whether a small worker may press the piece in herself in that emergency is a choice for the owner and Astra.

**The attack on it.** Attack: with no big worker alive, the game might let a small worker press the grass in, let her drop it, or not let her pick it up. None of the three exists. dropSeed is not reached in processing mode for a version 1 colony, because waitForBed always returns true. Worker-intelligence.md even expects small workers to bring back loose fragments when no major is left, so the pickup is meant and the dead end is not. The attack failed.

**The checker.** This is the same dead end as garden-2, in its worst case: nobody is left who may process. FungusGarden.processor is false for every remaining worker, StoreFoodGoal.ready only renews the offer, tick() ends in waitForBed with the piece still held, and EatGoal.canUse is false with full jaws until she starves at 72,000 ticks. FrameworkLoads then drops the piece in the garden, below the height findSeed looks at. How the repair works, for example whether a small worker may press grass in, should be checked with Astra.

## young-1: At 200 workers the nursery fills with finished nymphs that may not grow up, so eggs, new soldiers and winged young stop too

choice, B, proven, in both, same cause as care-1

**Where.** Brood.java:1197-1198, NestLife.java:277-278, Brood.java:1155-1157, QueenCare.java:458-460, Phase8Development.java:405-409

**What happens.** A nymph that is already set to become a worker waits, full and finished, while the colony has 200 workers. The waiting is intended. But each one keeps one of the ten nursery places. Eggs are given their path one by one, and most become workers, so soon all ten places hold waiting workers. The queen cannot lay while the nursery is full, so no egg comes that could become a missing soldier or a winged young one. Finished nymphs also do not eat, so the 'brood was recently fed' condition for a flight (a brood meal within the last 2,200 ticks, just under 2 minutes) runs out. The colony is only released one place at a time, when a worker dies.

**Steps.** 1. Let a trial colony grow to 200 workers with a well fed garden. 2. Wait until ten nymphs are in the nursery. 3. Kill some soldiers, or (in Phase 8) wait for rain and dusk. 4. Watch the nursery: no eggs, no new soldiers and no new winged young until workers die.

**The player sees.** A full, healthy colony with ten plump nymphs that never change, a queen that stops laying, soldiers lost in a raid that are not replaced, and a big mound that stops preparing flights just when it is at its strongest.

**Natural colony or scene.** Natural code: any trial colony that reaches 200 workers runs it. The flight part is Phase 8 only.

**Evidence.** Brood.hatchLarva at the cap: `if (committedWorker(larva.commitment()) || firstSoldierTrial()) return false;`. NestLife.growUp has the same test with `continue`. countBrood (Brood.java:810) counts eggs, larvae, numbers and carried eggs, finished or not, and isFull compares it with max_young 10. QueenCare.layInStream needs `!colony.brood().isFull(level)`. earnedBroodCycle needs `now - lastBroodMeal <= cycle`, where the cycle is hatch 1200 + 5 meals x 200 = 2200 ticks. Guards checked: soldiers themselves are not held by the cap, but only an egg that hatches can become one; at most two places can hold reproductive young, and none are reserved for them or for soldiers. Phase-4-eggs.md records the waiting itself as intended (a male major waited through a soldier shortage). I found no note about all ten places filling. No recorded Phase 8 run has reached 150 workers yet, so this has not been seen in play; it comes from reading the code.

**Idea for a fix.** Ask the owner and Astra. One option: stop laying worker-bound eggs a little before 200, or keep two or three nursery places free for soldiers and winged young.

**The attack on it.** Same attack as care-1: a guard that keeps places free for soldiers or winged young, or a redirect of waiting workers. None exists. The fixed path is Astra's design, so what to do with the waiting young (keep a place free, stop laying workers at the cap) is a rule for the owner.

**The checker.** Same lines as care-1: Brood.hatchLarva and NestLife.growUp hold the committed worker, Brood.isFull counts it, and QueenCare.layInStream stops. No egg means no first-serving choice, so no replacement soldier and no recruit() of a winged one until a worker dies.

## young-2: A daughter colony can only ever raise one small soldier and never a big one, so it can never send out its own winged termites

choice, B, proven, in phase8, same cause as alarm-5

**Where.** Soldiers.java:113-121, FoodCycle.java:40-48, Phase8DaughterBinding.java:131, Phase8Development.java:374-375

**What happens.** A colony founded by a flying pair is not given the soldier plan that the parent mounds have. It falls back on an early test rule that asks for one small soldier at most and no big soldiers, however many workers it has. A flight needs at least one soldier of each kind, so a daughter colony can never qualify to raise winged young. The family line ends with it.

**Steps.** 1. In the Phase 8 flight scene let a pair found a daughter colony. 2. Let it grow to 50 or 150 workers. 3. Count its soldiers, and wait for flights in the rainy season.

**The player sees.** A daughter mound with a single small soldier for its whole life. It has almost nothing to defend itself with, and it never launches a flight.

**Natural colony or scene.** Only daughter colonies, which today come from the guided flight scene. It becomes natural once flights and founding are joined to the normal game.

**Evidence.** Soldiers.wanted: full targets only for `Phase7Trial.active(colony) || FoodCycle.flightGuards(...)`; otherwise, with the food cycle active, `return rank == Rank.MINOR && ... ? 1 : 0`, with the comment 'The earlier first-soldier experiment only replaces one minor. No new major allocation'. The daughter gets only `FoodCycle.enableProcessing(staged)`, which is mode 2. enableFlightGuards refuses any colony with `mode != 1` or a birth record, and enableDefense is called only from Phase7Trial, so nothing can switch it on later. Phase8Development.parentsReady needs both MINOR > 0 and MAJOR > 0. The design notes ask for 20% soldiers at maturity (Species-and-castes.md:17, Nursery.md:299). I found no note saying daughters should be different.

**Idea for a fix.** When the two games are joined, give daughters the same soldier plan as other colonies. This changes how they grow and fight, so it needs the owner's and Astra's word.

**The attack on it.** Attack: the flight rule might not need a big soldier, or a daughter might get one another way. parentsReady requires at least one minor and one major. A major can only come from rankForNewNymph, which never returns MAJOR for a daughter. The population command also skips food-cycle colonies. The attack failed.

**The checker.** Phase8Development.parentsReady 365-377 needs getCount(MAJOR) > 0. Soldiers.wanted gives a daughter 0 majors. FoodCycle.enableFlightGuards 40-48 refuses colonies with a birth record or processing mode. The restriction was written on purpose for the trial, and lifting it changes how daughter colonies grow and fight. That makes it the owner's and Astra's call.

## alarm-2: A second bite nearer the nest on the same gallery is treated as the old one, so the seal ends up on the wrong side of the hole

bug, C, likely, in both

**Where.** RaidDefence.java:618-625 (reuse by route), 647-658; Alarm.java:277-283 (alarm place not moved), 511-514

**What happens.** In the Phase 7 defence each gallery has one record of a break, with one closing place four blocks inward from the first bite. If a raider then bites the same gallery open closer to the nest than that closing place, the game finds the old record and changes nothing. The closing place stays outside the new hole. Workers between the new hole and the nest are not told to flee, soldiers stay at the old spot, and no worker is sent to close the new hole.

**Steps.** 1. A colony with the Phase 7 defence. 2. A major bites a gallery open. 3. It, or another major, opens the next cover five or more blocks nearer the nest along the same gallery. Majors do open several covers round one spot. 4. The first closing place is, or gets, sealed, while the raiders enter through the second hole behind it.

**The player sees.** The termites carefully close the gallery, but the raiders are already on the nest side of the plug and walk in. The workers there carry on as if nothing happened.

**Natural colony or scene.** Guided defence scenes today. It becomes natural once the Phase 7 defence is given to all colonies.

**Evidence.** physicalBreak: 'found = breaches... b.plug.equals(newBreach.plug) || b.physical.route.equals(newBreach.physical.route)'. For a found record, at, plug, behind and deeper are final and never replanned. The only change is reopening the record when the old plug itself is air. enroll and affects take only cells from the old plug outward (route.tunnel().subList(i, size)). phase7Breach only refreshes the existing trouble when the anchor is known, and its place is not moved. Alarm.keeping asks defence.affects, so a cell nearer the nest is not alarmed. The load check for one live record per route also shows that a second record is never made. The older non-Phase-7 code compares places (lines 149-154) and does make a new one.

**Idea for a fix.** If the new bite's closing place lies nearer the nest than the old one, move the record inward: new closing place, new alarm place, enrol the workers there. Remember the old plug so it is still opened later.

**The attack on it.** Attack: a second mud cover at least five blocks nearer the nest on the same gallery may not exist. In the guided defence scene it does not. TermiteDefenseScene.prepareArm roofs the arm with cut sandstone and puts both biteable plates at the runway end, so every bite there gives the same closing place. In natural galleries, holes sit about 4 blocks apart and share tunnel cells. A bite beside shared cells makes physicalPlan 'tied', it returns null, and a normal alarm is raised at the right place, so the old record is not reused. The attack only half succeeds. A gallery stretch with a single mouth on sloping ground, with crust walls, would still hit the fault.

**The checker.** RaidDefence.physicalBreak 621-625 takes the existing record when only the route matches. Nothing then moves b.at, b.plug, b.behind or b.deeper. enroll and affects count only cells from the old plug outward. Alarm.phase7Breach 277-283 refreshes the old trouble without moving it. Phase 7.1 has the same lines (627-631). The mechanism is real, but the claimed steps cannot happen in today's guided scene, and raids are waiting for a redesign.

**Still open.** Not shown: a real gallery stretch with only one mouth that has a biteable mud cover 5 or more cells nearer the nest than the first bite. Shortest test: a defence colony on a slope with one single-mouth gallery and crust walls. Call brokenOpen at the mouth, then at a crust 6 cells inward, and look at the plug cell and at which workers are told to flee.

## alarm-3: Phase 8 lacks three Phase 7.1 repairs in closing up and alarm

bug, C, proven, in phase8

**Where.** RaidDefence.java:747-755 and 887-917 (shelter that cannot be reached); Alarm.java:788-797 (guard places); SavannaParts.java ALARM .notSaved together with RaidDefence.save

**What happens.** Three faults that 7.1 has mended are still in the Phase 8 code. One: a fleeing worker whose shelter is safe but cannot be reached is sent to the same place again and again. The passage waits for her and is given up after 30 seconds. Two: a soldier that cannot reach the five nearest guard places is offered the same five every time, so it answers the alarm but takes no place. Three: the alarm at a broken gallery is gone after a save and load, while the break itself is remembered.

**Steps.** One: raid with the inner gallery blocked, for example by a player's block, and a worker outside it. Two: a break where the nearest cells are cut off for that soldier. Three: save and quit during a raid on a defence colony, then load.

**The player sees.** A passage that stays open because of one worker who keeps trying the same blocked way, a soldier that drums and then stands about, or soldiers who calm down at once when the world is loaded in the middle of a raid.

**Natural colony or scene.** Guided defence scenes only, until the games are joined.

**Evidence.** One: retreatStopped keeps retreatTo, and checkRetreatDestination returns at 'safeShelter(level, member.retreatTo)' without asking whether she can get there. tickPhysical will not seal while any worker is RETREATING or WAITING, and expires at plugGiveUpTicks * 3. 7.1 sets retreatTo to null and plans again. Two: '.limit(5)' on a fixed order, then retryPost for 200 ticks with the same list. 7.1 adds nextPost. Three: 7.1 saves a 'signal' with each break and restores it. All three are in p71/RaidDefence.diff and p71/Alarm.diff.

**Idea for a fix.** Take the 7.1 versions of RaidDefence, Alarm and Phase7SealWork when joining. Nothing about looks or behaviour changes.

**The attack on it.** Attack: other code may heal each of the three. One: checkRetreatDestination could pick a new shelter, but it returns at once when the old shelter is still 'safe' and never asks whether it can be reached. Two: the retry after 200 ticks could offer other cells, but the list is sorted the same way and cut to five again, so it only changes if places are taken or the geometry changes. Three: a foe still in sight can raise a new alarm after loading, so this part heals when raiders are still near. The part's own note says a colony is calm after a load, but the later Phase 7.1 repair P7-06 chose to keep the signal for these incidents.

**The checker.** Phase 8 RaidDefence.retreatStopped sets only nextTry, while 7.1 also clears retreatTo. The seal waits for anyone RETREATING or WAITING and expires at 3 x 200 ticks, which is 30 seconds. Phase 8 Alarm.phase7Places uses limit(5) with no rotation, while 7.1 has nextPost. Phase 8 savePhysical has no 'signal' field and ALARM is notSaved. Only Phase7Trial colonies run this, so it is guided scenes today. The repair is to take the 7.1 lines when joining the games.

## alarm-4: An open flight exit cannot be closed once the colony has no soldier to stand by it

bug, C, proven, in phase8

**Where.** Phase8FlightRuntime.java:260-266 (needs a worker and a guard), 296-314; ForagingHoles.java:359, 395, 424 (ordinary workers keep off)

**What happens.** The two flight exits are opened and closed only while one builder and one soldier both stand at their posts. If the colony's last soldiers die while an exit is open, the closing waits for a guard who does not exist. The workers who normally plug holes at dawn are told to leave flight exits alone, so nobody closes it until a new soldier has grown up.

**Steps.** 1. A flight family opens an exit at dusk. 2. The last soldiers starve or are killed before it is closed again. The long tests did show colonies losing both guards to hunger. 3. The flight time passes: the exit stays open day after day.

**The player sees.** A hole in the side of the nest that stays open in daylight, while all other holes are plugged.

**Natural colony or scene.** Flight scenes today. Natural once the games are joined. Rare, because the colony must first be big enough to fly and then lose every soldier.

**Evidence.** prepareFlank: 'if (!work.present() || veto != null) { work.ticks = 0; return status(... "need-guard") }' comes before writeOutlet for opening and closing alike. Work.present() needs both. duty() accepts only a TermiteSoldierEntity as guard. wantsPlugged, pickHoleToPlug and plug all refuse when flightOwnsOutlet is true. NestWalls skips the colony's own holes when it looks for leaks. I found no other code that closes an exit. An alarm also lets the pair go with the hole still open, but that ends when the alarm fades.

**Idea for a fix.** Keep opening guarded. For closing only, let the builder finish alone when the colony has no soldier alive.

**The attack on it.** Another path might close the exit: the dawn hole pluggers, an alarm, the end of the flight window, or a guard not being needed for closing. ForagingHoles leaves flight exits alone in wantsPlugged, pickHoleToPlug and plug. An alarm only releases the crew. When the window is over, wantOpen is false but the code still goes through the same present() test, which needs both worker and guard. duty() accepts only a soldier as guard, so the guard stays empty and the status stays 'need-guard'. The only healer is a new soldier growing up. The notes ask for soldiers inside while the exit is prepared and 'close up after the flight'; they do not say to leave it open without one.

**The checker.** Phase8FlightRuntime.prepareFlank: 'if (!work.present() || veto != null) ... return', Work.present() needs worker and guard, and writeOutlet is reached only after that. The three flightOwnsOutlet checks in ForagingHoles exclude every other closer. Losing all soldiers while an exit is open is rare, and it heals when a new soldier is raised.

## care-3: When a young daughter colony fails before its first garden, the queen starves but the king lives on alone and the dead colony never ends

bug, C, proven, in phase8

**Where.** QueenCare.java:670-673 (royalsGetHungry); KingCare.java:157-168 (updateClock, hungerRunsOut); Colony.java:958-960 (isEmpty) and 975 (tick)

**What happens.** If a daughter pair loses its first five workers and then its two rescue workers before any garden food exists, the colony is finished. The queen has a special rule for this: she gets hungry and dies after about five days. The king has no such rule. His hunger clock is reset every second for as long as the colony has never had garden food, which is now for ever. These colonies are also told never to end while the king is alive, so the empty colony goes on running.

**Steps.** 1. A winged pair founds a daughter nest. 2. The first five workers die outside, for example to predators, before the first garden bed is made. 3. The queen lays her two rescue eggs and those workers die too. 4. The queen starves about five days later. 5. Wait any length of time.

**The player sees.** A king alone in a sealed room for ever, with no workers, eggs or queen. The nest is never given up or treated as abandoned.

**Natural colony or scene.** Any daughter colony can reach it without help. Today daughters exist only in the flight and founding scenes; once the versions are joined, every naturally founded daughter could.

**Evidence.** QueenCare.hungerRunsOut (656) counts a spent queen (isSpent 431-438) as hungry; KingCare.updateClock uses only royalsGetHungry, which needs hasSuccessorRoyals or hasHadFood. Daughters start with hadFood false; it is set by the first garden deposit (FungusGarden.java:92 and 131 and Phase8StarterGarden.java:63 all expect it to be false before that). Both the king's near check (starves) and his away check (liveAway) go through updateClock, so neither can fire. Colony.isEmpty returns false while kingDiedAt is NO_TIME, so tick never returns false. No new pair can be raised, because that needs both royals dead. Royal-succession.md says a surviving king stays and receives care, but here nobody is left to give it. An ordinary colony ends in this case because it has no such king check. This is not the known bug about royals frozen after a colony has ended: here the colony itself never ends.

**Idea for a fix.** Let the king get hungry under the same 'spent colony' rule as the queen: hunger on, no workers, no young and no batch left. He then starves after the same time and the colony ends by the existing path.

**The attack on it.** The king might starve by the queen's special rule, the colony might end some other way, or his living on might be asked for by the succession notes. The special rule isSpent is used only in QueenCare. For the king, royalsGetHungry is false while the queen lives (still founding) and false after her death (never had food), so his clock restarts every second. isEmpty returns false as long as his death is not recorded. The succession notes keep a lone survivor so workers can care for him, but here nobody is left. The code comment on the queen's rule says it was added because she 'lived on alone for ever, her nest never free', so the same outcome for the king is not meant.

**The checker.** QueenCare.hungerRunsOut uses 'royalsGetHungry || isHungerOn && isSpent'. KingCare.updateClock uses royalsGetHungry alone and resets lastFed. Colony.isEmpty returns false when royalLineage.kingDiedAt() == NO_TIME, and Colony.tick ends a colony only if it is queenless and empty. The dead colony also keeps its 24 blocks of land claimed. It needs all seven early workers to die before the first comb.

## flight-land-6: A flier that fails over water or in leaves hangs frozen in the air for good

bug, C, proven, in phase8

**Where.** Phase8FlightMotion.java:267-277 (hasSafeFailedLanding); Phase8Development.java:605-622, 625-647; TermiteAlateEntity.java:109-118; Phase8FlightRuntime.java:515-524

**What happens.** A flier whose way is blocked for 5 seconds is marked as failed and should sink to the ground and leave. It may only sink if the ground straight below is dry and solid and nothing is in between. If there is water, lava or leaves below, it is neither lowered nor removed. It is no longer updated at all, so it stays where it is.

**Steps.** During a flight, put a block in the flier's way above a pond, or let water or a grown tree cover its landing spot while it comes down. The same happens to a single adult that was pushed into water or stands on leaves at dawn.

**The player sees.** A winged termite hangs motionless in the air (or sits stiff in the water) for ever, also after reloading. Only killing it removes it.

**Natural colony or scene.** Guided today. Rare but possible once natural.

**Evidence.** hasSafeFailedLanding returns false on any fluid in the column. Leaves give no sturdy top (LeavesBlock.getBlockSupportShape is empty), so it looks past them to the ground, and then checkBox hits the leaves. allowFailedBodyGravity returns false, and retireUnownedBody does nothing because the row has no death, withdrawal or seal. tick() then returns without super.tick(). The row stays awaitingFailedLanding, which is not an ended state, so it also keeps one of the 32 departure places. The planned course checks the landing spot at departure, so the world has to change during the roughly 15 second flight. That makes it rare.

**Idea for a fix.** When there is no safe ground below, move it slowly to the nearest dry spot. If that fails, or after some time, count it as failed and remove it, as already happens on dry ground.

**The attack on it.** Something else might lower or remove the body: ordinary gravity, the retire step, the dawn rule or a reload. A FAILED row is no longer an active body, so TermiteAlateEntity.tick goes to allowFailedBodyGravity. That returns false when the ground check fails. retireUnownedBody only removes rows that are dead, withdrawn or sealed. tick() then returns without super.tick(), so there is no gravity and no movement. The row stays FAILED through a reload. I also checked leaves: they are not a sturdy top, so the search goes on below them, and the swept box then hits the leaves and is refused.

**The checker.** Phase8FlightMotion.hasSafeFailedLanding returns false at the first water or lava below, or when the box down to the ground hits leaves. TermiteAlateEntity.tick has no other branch that moves it. Phase8Development.retireUnownedBody has no case for a row still awaiting its failed landing. It needs water, or blocks and trees placed in a normally flat dry arena, so it is rare. Hitting it still removes it.

## flight-start-4: For joining the games: the flight only works with the test scene's private sky. With the real sky, landed adults freeze and '/time set day' ends flights

bug, C, likely, in phase8

**Where.** Phase8FlightProgress.java:87-101; Phase8FlightRuntime.java:57, 580-587; Phase8FlightClock.java:89-97

**What happens.** Two parts of the flight rely on the test scene's own weather, where the rain always ends exactly at the start of dusk and the sky never jumps. (1) The time of dawn is worked out by assuming that. In real weather rain ends at any hour, so the answer is usually 'unknown'. For 'unknown', the code stops every landed adult without a partner and never lets it search, pair or leave. (2) The clock remembers the highest day time it ever saw. If the time is set back, every later sample counts as a jump, and no dusk opens until the world's day count has passed the old value again.

**Steps.** Not possible in today's test scene. After joining, if the real sky is plugged in: (1) Rain ends at noon, adults leave at dusk 6,000 ticks later. dawnCutoff() sees 6000 % 24000 >= 1800 and returns -1. ground() line 581 stops the landed body and skips it on every tick. (2) On day 30 somebody types /time set day. dayTime becomes 1000, skyHigh stays near 720,000, jumpedSky is true on every tick, and openDusk never becomes true.

**The player sees.** (1) Winged adults land, drop their wings and stand still for ever, and no new colony starts. (2) After one '/time set day', the colonies in that world do not fly again for as many game days as had passed before.

**Natural colony or scene.** Not yet. The code is only run by the test scene. It becomes natural once flights follow the real sky.

**Evidence.** dawnCutoff(): 'the saved spell is the first clear dusk', and it returns NOT_SET when elapsed % DAY_TICKS >= DUSK_END - DUSK_START. Scope.firstDawn returns -1 by default. Runtime 581-587: 'if (cutoff < 0 || now >= cutoff) { stop(); if (cutoff >= 0) fail...; continue; }', so with -1 the adult neither searches nor fails. Clock 89-96: jumpedSky = dayTime < skyHigh, skyHigh = Math.max(skyHigh, dayTime), and it returns when jumpedSky. Guard today: Phase8FlightScene.weather() and firstDawn() use Phase8SceneWeather, whose rain ends exactly at 12,000 and whose sky follows game time, so neither can happen now. Sleeping a night after the rain also counts as a jump (line 92) and spoils the two dusks, but the comment there says that is meant.

**Idea for a fix.** When the real sky is connected: work out dawn from the sky time saved at departure, not from the end of the rain, and start skyHigh again when the day time is set back (keep the record of the flight already used, so nobody gets an extra one).

**The attack on it.** The strongest attack is that no game has this fault. The only host is Phase8FlightScene, which feeds its own private weather. dawnCutoff() says in its comment that it is only for the private arena. Dawn is supplied by the host through firstDawn, so whoever joins the games must write that part anyway. The claim itself says it is not possible today. The arithmetic does hold if someone plugs in the real sky unchanged: dawnCutoff gives -1 when a departure is not within 1,800 ticks of a whole day after the rain ended, ground() then stops and skips every loose adult, and a sky set backwards counts as a jump on every tick.

**The checker.** Phase8FlightProgress.dawnCutoff 96-98, Phase8FlightRuntime.ground (cutoff < 0: stop and continue, so no pairing and no ending) and Phase8FlightClock 89-97 (dayTime < skyHigh on every tick until passed) all behave as described. But Phase8FlightScene.weather() and firstDawn() are the only suppliers, and their sky never jumps. This is a note for the joining, not a fault in either game now.

**Still open.** No host with the real sky exists yet. When one is written: a unit test that ends rain at noon and expects a real dawn time, and one that sets the day back to 1000 and expects the next dusk to open.

## forage-1: The colony's list of 32 known plants never drops useless entries, so once it is full every new find is thrown away

bug, C, proven, in both

**Where.** FoodMap.java:51, FoodMap.java:263, FoodMap.java:323-332, FoodMap.java:114, FoodMap.java:232-239

**What happens.** The colony can remember 32 reported plants. A plant leaves the list only when it is eaten up or gone. A plant that is still standing but cannot be used (kept off because termites were attacked there, or with no way to walk to it) keeps its place for as long as it stands. If the list is full of such plants, a scout's new find is thrown away the moment it gets home, with no message, and a cutter that finds a plant itself is not allowed to cut it.

**Steps.** 1. A colony stands in thick dry grass. One scout sees nearly every tuft within 5 blocks, so a few trips can fill 32 places. 2. Many of those tufts become unusable: a predator hurts termites there (tufts within 6 blocks are avoided until the danger fades, which takes days), or the way to them is cut by water, a player's wall or a hole. 3. Scouts find good grass on another side and walk home to tell. 4. The list is full, so the news is deleted and nobody goes.

**The player sees.** Scouts keep going out and coming home, but the big workers stay idle although there is fresh dry grass in plain reach. The comb slowly shrinks. If the blocked plants stay blocked for long, the colony could go hungry.

**Natural colony or scene.** Runs by itself in every Termites 2.0 colony that scouts for food, parent and daughter. It needs more than 32 standing plants in scouting reach with many of them unusable, so it is likelier in a real savanna than in the small guided scenes.

**Evidence.** FoodMap.publish: `if (reports.size() >= MAX_REPORTS) break;`. tick() has already taken the finder's news out with `found.remove(id)`, so nothing is kept for later. cutterPlaces returns 0 for a private find when the list is full. Guards checked: reports end only through endReport, when the plant is used up or its block is gone; there is no age limit and no removal of the oldest. FailedApproaches only rests a failed plant for about 20 seconds and never unlists it. ClosedHoles.keepsOff uses danger.isAttacked (reach 6, half life 24,000 ticks) and does not unlist either. Regrown tufts (BarePatches to FoodMap.learn) and wood touched from inside bypass the limit, which softens it. The design says otherwise: Worker-intelligence.md line 72, 'Start with up to 32 active route entries per colony. Evict stale, unused entries first', and line 18, 'or the report expires'. Read from the code only: I did not see a full list in a log.

**Idea for a fix.** When the list is full, drop the oldest report that nobody is walking to or returning from and that is unconfirmed or cannot be used now. If every entry is busy, keep the finder's news until a place is free.

**The attack on it.** A full list is just the intended limit of 32, busy colonies in the field test cut over 800 times with it, danger fades by itself, and all 32 entries would have to be useless at once. I checked every place that removes a report, and the design note on the limit.

**The checker.** reports loses an entry only through endReport (plant eaten up) or when 'known' drops a plant that is gone. publish() stops at `reports.size() >= MAX_REPORTS`, after found.remove(id) has already taken the news. cutterPlaces returns 0 for a finder's own plant when the list is full. Worker-intelligence.md asks for more: 'Start with up to 32 active route entries... Evict stale, unused entries first', and reports that expire. That step is missing, so it is a fault against the design. Severity lowered to C. The list only blocks new food when all 32 plants are unusable together. For danger that heals in about 1 to 4 days (half-life one day, strength at most 12). Only plants cut off by water or a wall block it for good. With some usable entries left it merely slows the colony.

## forage-2: A daughter colony may cut grass 11 to 15 blocks away for its first comb, but that grass is never accepted

bug, C, proven, in phase8

**Where.** FungusGarden.java:95, FoodStore.java:482-513, FoodStore.java:866-876, StoreFoodGoal.java:75, StoreFoodGoal.java:260-287, Phase8DaughterBinding.java:132

**What happens.** For its first comb the young colony accepts only grass cut within 10 blocks of its centre. But its scouts walk out to 10 blocks and see 5 blocks further, so they also find and report plants up to about 15 blocks away, and the workers are sent to cut them. A piece from such a plant does not count as a first piece, so the worker drops it beside the plant at once. No other worker may pick it up before the first comb exists, and it vanishes after 5 minutes.

**Steps.** 1. A new daughter colony has no comb yet. 2. There is no dry grass left within 10 blocks, but some stands 11 to 15 blocks away. 3. A scout finds it and tells the nest. 4. A worker cuts it, drops the piece on the spot, and this repeats until the plant is used up.

**The player sees.** Young workers walk to grass, cut it and leave the pieces lying there. The first comb is never started, and the young colony lives only on what it was given until that runs out, unless grass grows nearer.

**Natural colony or scene.** Hardly in today's guided flights, because 12 tufts are planted close to each daughter. It becomes a real risk once daughter colonies settle on natural land, where the near grass is not guaranteed.

**Evidence.** witnessedFirstCut refuses a plant more than 10 blocks from the centre in x or z. Scouting spots reach 10 (enableTrialPlot(10)) and the find radius is 5. FoodStore.findGrass has no matching distance check. Without the first-fragment mark, resolveRejectedFirstPiece treats the piece as certainly invalid and drops it. findSeed and GatherFoodGoal refuse loose pieces before the first comb. I checked today's guided scene: Phase8FlightScene.foundingPlants puts 12 tufts 2 to 6 blocks from each daughter's mouth, and the plots are 23 blocks apart, so a daughter there normally has accepted grass near and should rarely meet this.

**Idea for a fix.** Use one distance for both choosing and accepting the plant: either do not send workers past 10 blocks before the first comb, or accept any plant the scouts may report.

**The attack on it.** The 10-block limit is Astra's bounded test plot, so workers should never reach plants outside it, or a dropped piece can be fetched later. I checked the scout's range, the search for a plant to cut, and the pick-up of loose pieces.

**The checker.** enableTrialPlot(10) limits only where scouts walk. FoodMap.tick notes every plant within 5 blocks of a worker outside, and findGrass has no 10-block test. witnessedFirstCut refuses a plant more than 10 blocks off in x or z, so the piece gets no first-piece mark. StoreFoodGoal.resolveRejectedFirstPiece then drops it at once (positivelyInvalidFirstCut is true when the mark is missing). findSeed and GatherFoodGoal both refuse loose pieces until the first comb exists. Severity lowered to C: nearer grass is worth more to a cutter, so it only bites when no dry grass is left within 10 blocks. Today's daughters stand beside planted tufts, and the worker, queen and king hunger clocks do not start before the first comb. It should be looked at again when daughters settle on natural land.

## forage-3: While a player watches the garden, hungry older workers can be stuck between a comb they may not eat and nodules they do not turn to

bug, C, proven, in both

**Where.** FoodStore.java:1532, FoodStore.java:1521, FoodStore.java:1475-1483, NestLedger.java:201-223, WorkerFood.java:57-66, EatGoal.java:122-133, FungusGarden.java:597-603, FungusGarden.java:721

**What happens.** Meals eaten by the uncounted part of the colony are written down first, and the comb blocks are taken away later, where no player can see it. While such a meal is still owed, real workers may not eat from the comb. But the comb is still offered to them as their food, so they walk to it, get nothing and go back again, and do not try the nodules. If the owed layers all sit in combs a player can see, the debt stays open as long as he looks.

**Steps.** 1. A household whose garden has glass windows. 2. A player stands where every comb with old layers is in view, and stays. 3. The hidden part of the colony eats, which leaves a debt that cannot be taken off a visible comb. 4. Older real workers get hungry and go to eat.

**The player sees.** Older workers walk to the comb again and again without eating. After about a day and a half without food they become slow, and after three days they would starve. It ends as soon as one comb with old layers is out of sight.

**Natural colony or scene.** Runs by itself in any colony of this kind, but only while a player keeps all old comb in view, which the windowed households make easy.

**Evidence.** FoodStore.eatSeedAt: `if (processor() != null && colony.ledger().storeTakenOff() > 0) return ItemStack.EMPTY;`. findMealPile has no such check and still offers the comb, and WorkerFood.findMeal returns the usual food before any other. NestLedger.takeFromStore pays only from a heap out of players' sight. FungusGarden.takeFoodAt also refuses nodules through unsafeSupport when a comb is no thicker than the debt. The windows are in Phase8Household.java:151-157. This is a different cause from part 1's item 7 (stranded or blocked bed). Not seen in a run; harm needs a long, unbroken watch, so I rate it small.

**Idea for a fix.** Offer the comb as a meal only when it can really be eaten, so the worker goes on to the other food; or count the owed layers as already gone and let the worker eat from what is left above them.

**The attack on it.** Hungry workers get food another way: from shares of a piece already started, from nodules, or because the debt is settled within a second. I checked WorkerFood.eatAt, EatGoal, the ledger and the sight test.

**The checker.** FoodStore.eatSeedAt returns nothing while storeTakenOff() > 0. findMeal still returns the comb, because layersToTake is not empty, so the nodules are never tried and EatGoal asks again until it gives up after 1,200 ticks. NestLedger.takeFromStore breaks off when no comb with an old layer is out of sight, so the debt stays. Softer than claimed: each piece the hidden part eats leaves 3 more shares, and eatAt hands those to real workers before the debt check, so many are still fed. Starving would need a player to keep every old comb in view for about two game days without a break, in a colony with only a few hidden workers. What is really seen is pointless walking at the comb.

## garden-3: A worker that dies before a daughter colony has its first comb is carried from bed to bed for ever

bug, C, proven, in phase8, same cause as life-story-1

**Where.** framework/colony/Refuse.java:120-122 and :137-146 (setDown); framework/colony/FoodStore.java:1373-1374 (refuses any layer before the first real grass); framework/entity/goal/CarryCorpseGoal.java:271-285 and :300-306 (putDown makes a new body)

**What happens.** Termites carry a fresh dead nestmate to the garden and eat it there. In a daughter colony the garden refuses everything until the first real piece of grass has been pressed in. The carrying job does not know that. A worker picks the body up, tries every empty bed spot, is refused each time, and lays the body down again. Laying it down makes a brand new body with its age back at zero, so it always counts as fresh. It is never buried or carried out, and the next free worker starts the same round again.

**Steps.** 1. A flight founds a daughter colony, its first workers are out, and there is no comb yet. 2. One of them is killed near the nest, for example by a hunter while looking for grass. 3. The nest has a dug garden or food room with empty floor. 4. A free worker picks up the body.

**The player sees.** One of the last four workers keeps carrying the same dead nestmate round the empty garden, puts it down, and another picks it up, until the first grass is brought in. The job comes before cutting grass, so it also takes a worker away from getting that first grass. If the grass never comes, it never ends.

**Natural colony or scene.** Daughter colonies from a flight only, between the first workers and the first comb. Guided scene today, natural once the games are joined.

**Evidence.** findLooseCorpse takes a fresh body when `colony.food().pickFoodSpot(...) != null`. pickFoodSpot and foodSpots do not ask needsPhysicalFirstLayer (findSeed does). setDown calls depositSeed, then deposit(first = null), then addLayerAt: `if (first == null && needsPhysicalFirstLayer(level)) return false;`. bringCorpse then calls errand.notThere(spot) and walkToSpot until every spot is marked no good. After that done = true and stop() calls putDown, which calls spawnCorpse: a new AntCorpseEntity with age 0. isFresh is getAge() < eatFreshTicks, so it is fresh again and the carry-out or bury rule for old bodies never applies. Goal order in TermiteWorkerEntity: CarryCorpseGoal has priority 3, ClipGrassGoal priority 4. The claim limits it to one worker for each body. Nothing is lost or doubled, and it stops with the first comb. Phase 7.1 has no first-comb rule.

**Idea for a fix.** While the first comb is still missing, treat the garden as having no room for a body: leave the body where it lies, or let it age and be carried out as usual.

**The attack on it.** Attack: the worker may not pick the body up when the garden cannot take it, or the body may grow too old and be carried out. findLooseCorpse only asks whether a free bed cell exists (pickFoodSpot), not whether the first comb is there. putDown spawns a new AntCorpseEntity, so its age starts again at zero and it never becomes 'old'. Its new identity also gets past the leave-alone list. The attack failed. It ends as soon as the first grass is pressed in.

**The checker.** Refuse.setDown calls depositSeed. addLayerAt then returns false when first == null and needsPhysicalFirstLayer is true. CarryCorpseGoal.bringCorpse marks that spot no good and tries the next until none is left. stop() then calls putDown, which calls spawnCorpse. The job has priority 3 and cutting grass has priority 4, so it can take a worker away from the first grass. Daughter colonies only: a guided scene today, natural after joining.

## grass-story-2: A piece of grass dropped below the level of the nest entrance is never picked up again

bug, C, proven, in both

**Where.** framework FoodStore.java findSeed (about lines 400-425: `item.getY() < center.getY() - 0.5`, and the search box that only reaches upward); same line in Phase 7.1 at FoodStore.java:385. Pieces are dropped by savanna TermiteWorkerEntity.java onFallParalysed and die, framework FrameworkLoads.java:37, StoreFoodGoal.java resolveRejectedFirstPiece, FoodStore.java cutAwayForTheForagers

**What happens.** When a carrier is killed or stung, her piece falls to the ground so another worker can carry it on. But foragers only notice loose pieces at the height of the nest entrance or above it. A piece that falls in a gallery, in the garden, or on ground one block lower than the entrance is invisible to them. It lies there for five minutes and disappears. Pieces cut away to make room for a wall or a runway are set never to disappear, so on lower ground those lie there for ever.

**Steps.** 1. The nest stands on a slope, or a carrier is already underground on her way to the garden. 2. She is killed or paralysed, or a daughter colony's carrier has to release a first piece that no longer counts. 3. The piece becomes a loose item at her feet, below the entrance's floor level. 4. Every forager's search (GatherFoodGoal calls findSeed) skips it. 5. After the normal five minutes the item is removed.

**The player sees.** A piece of grass dropped in a tunnel or a little way downhill stays there while workers walk past it, and then vanishes. On a hillside, small heaps cut away for a runway can lie there for good. Each time the colony loses one piece (or the few that were left on that plant).

**Natural colony or scene.** Natural colonies run this now: any carrier death in a tunnel or on lower ground.

**Evidence.** findSeed builds `new AABB(center).inflate(radius, 0, radius).expandTowards(0, 8, 0)` and skips `item.getY() < center.getY() - 0.5`. Plants themselves are accepted one block below the entrance, and rich food up to 24 below (scanColumn: `dy >= -1 && dy <= 4 || rich && Math.abs(dy) <= RICH_HEIGHT`), so carriers do cut and drop on ground where loose pieces are ignored. StoreFoodGoal starts only from pieces already in the jaws, and no other goal picks up food items. The search line itself is older than Termites 2.0, and it was probably meant to keep foragers away from stored food. Termites 2.0 now runs into it because it adds new drops made for recovery (onFallParalysed, 'paralysed-cargo-released') and its notes promise that a dropped piece stays accountable (One-trip.md, Worker-intelligence.md).

**Idea for a fix.** Let the search look as far below the entrance as the plant scan does, and also inside the colony's own tunnels. The colony's garden is made of blocks, not loose items, so stored food would not be taken by mistake.

**The attack on it.** Attack: the height rule is deliberate, because the comment on findSeed says 'only on the surface (not what is already stored below)'. Another goal might also pick up pieces lower down. The rule was meant for food already stored, but grass is stored as comb blocks, not loose items, so for termites it only hides lost loads. GatherFoodGoal is the only goal that picks up loose food, and it uses findSeed. The attack failed. One step of the claim is off: a first piece released by a daughter before her first comb is ignored at any height, by a separate rule.

**The checker.** FoodStore.findSeed skips items with getY() < center.getY() - 0.5, and its search box only reaches upward from the entrance. FrameworkLoads.ITEM drops a dead carrier's piece where she stands. Galleries run two blocks below the entrance, so those pieces are always skipped. cutAwayForTheForagers gives its pieces unlimited lifetime (line 1079), so on lower ground they stay for good. Phase 7.1 has the same line at 385. This is older shared code, and each case costs one piece.

## grass-story-3: Quitting the game while a worker is taking a bite turns her bite into a whole new piece of food

bug, C, wrong, in both

**Where.** framework EatGoal.java:125 (the bite is put in the jaws as an ordinary piece); FrameworkLoads.java ITEM (saved as CarriedSeed); StoreFoodGoal.java canUse (after loading, any piece in the jaws is stored); WorkerFood.java eatAt/look (one layer feeds four, but each eater holds a full piece)

**What happens.** A worker eating old comb holds a normal piece of grass in her jaws for about a second and a half. If the world is saved and closed in that moment, the game remembers the piece but not that she was eating it. When you come back she carries it to the garden and presses it in as fresh comb. One bite, a quarter of an old layer, has become a whole new layer, and she is still hungry.

**Steps.** 1. A worker reaches old comb and EatGoal puts the food in her jaws. 2. The player saves and quits within those 30 goal ticks. 3. On loading, goals start afresh and the worker has 'CarriedSeed'. 4. isCarryingSeed() is true, so StoreFoodGoal walks her to a bed and depositCarried adds one fresh layer.

**The player sees.** Practically nothing: now and then one extra layer of comb after loading a world. It matters mainly for the promise that each piece exists exactly once.

**Natural colony or scene.** Natural colonies run this.

**Evidence.** finishMeal() is called from EatGoal.stop and from AbstractAntEntity.eatUpItsMeal, which only Frozen.adult in AwayLife uses. That covers chunks going out of range and folding into the numbers (older review R6-21). A normal quit saves the entity as it stands, with no such call. My rough estimate: a worker eats once per 24,000 ticks, so with 50 real workers one quit in roughly 10 to 20 catches somebody mid-bite. The fault is older than Termites 2.0, but the new garden accounting still accepts the piece, only without the 'cut by us' mark.

**Idea for a fix.** Do not save the piece as cargo while the eat goal is running, or mark it as a meal and count it as eaten on load.

**The attack on it.** Attack: something may finish the bite before the worker is saved. It does. When the world closes, Minecraft first drops all chunks and only then saves the insects. Each insect leaving the world fires EntityLeaveLevelEvent. ModEvents.onLeaveLevel calls AwayLife.freeze, then Frozen.adult, which calls mob.eatUpItsMeal(). That runs EatGoal.finishMeal, which empties the jaws and marks her as fed. The same happens when chunks unload. The comment there (review R6-21) names this same case for the fold into the numbers.

**The checker.** ModEvents.java 58-73, AwayLife.freeze and frozenOf, Frozen.adult (first line: mob.eatUpItsMeal()), AbstractAntEntity 573-579 and EatGoal 145-155. On a normal quit or unload the bite counts as eaten and no 'CarriedSeed' is written. Step 2 of the claim, saving and quitting during the bite, therefore does not lead to step 3. Only a crash after an autosave inside that second and a half could leave the piece, and the claim does not describe that. The order in which Minecraft closes a world is from my knowledge of 1.21.1, not read here.

## life-story-1: In a new daughter colony, a dead termite is carried round and round and never gets eaten, buried or cleared until the first comb is laid

bug, C, proven, in phase8, same cause as garden-3

**Where.** FoodStore.java:1382 (addLayerAt), CarryCorpseGoal.java (canUse, bringCorpse, stop, putDown at :293), Refuse.java:48 (spawnCorpse) and Refuse.java (findLooseCorpse, setDown), FungusGarden.java:73 (needsPhysicalFirstLayer)

**What happens.** Termites eat their fresh dead on the garden: a worker carries the body to a garden spot and it becomes one layer of comb. A daughter colony has a special rule that its very first comb layer may only come from a freshly cut and chewed piece of grass. Until that layer is down, the garden refuses the body at every spot. The part of the code that picks work does not know this rule, so it sees an empty garden and says there is room. The worker picks the body up, walks to the garden, is refused at spot after spot, and puts the body down. Putting it down makes a brand new body with age zero. So it always counts as fresh: it never becomes old enough to be dragged out (2,400 ticks) or to crumble away (6,000 ticks), and an idle worker soon takes it up again. This goes on until the first comb is laid. The same happens with a paralysed nestmate that is fetched home to be eaten.

**Steps.** 1. A daughter colony has its first workers and at least one dug garden spot, but no comb yet. 2. A worker or soldier dies near the nest (a hostile, a player, drowning), or a nymph starves, which also leaves a body. 3. An idle worker finds the body, because it is fresh and the empty garden counts as room. 4. It carries it to the garden. Every spot refuses it. 5. It gives up and puts the body down, which makes a new body of age 0. 6. A few seconds later the same thing starts again.

**The player sees.** In a young daughter nest, one of the very few workers keeps carrying the same dead termite to the empty garden, putting it down and picking it up again, possibly for the whole first day or longer. The body never disappears. That worker does nothing else while it carries.

**Natural colony or scene.** Daughter colonies only, so today it needs the guided flight and founding scene. It becomes natural once the games are joined. After the founding it needs no guidance, only a death before the first comb.

**Evidence.** FoodStore.addLayerAt line 1382: 'if (first == null && needsPhysicalFirstLayer(level)) return false;'. Refuse.setDown calls food().depositSeed(level, spot), which goes through deposit(..., null) to that line, so 'first' is always null for a body. FungusGarden.needsPhysicalFirstLayer is true for DORMANT and HELD, which is every daughter colony (one with a birth record) before its first comb. Refuse.findLooseCorpse asks only 'roomToEat = eats && food().pickFoodSpot(...) != null', and pickFoodSpot/foodSpots list every empty dug garden cell with a floor and never ask needsPhysicalFirstLayer. findParalysed uses the same test. CarryCorpseGoal.bringCorpse: when setDown is false it calls notThere(spot) and walks to the next one; when none is left, done = true and stop() calls putDown(), which is colony.refuse().spawnCorpse(...). fetchCorpse discarded the old body, and spawnCorpse makes a new AntCorpseEntity with age 0 and a new id. Guards checked: the goal's 'left alone' list works by body id, so the new id is never in it, and it is only filled when there is no way to a body; Errand.begin() clears the refused garden spots each time; mustCarryOut and the crumbling both need the age that is reset; the canUse branch for a carried body only checks that destinations() is not empty, which it is not. The other places that do know the first-comb rule (FieldLife:118, FoodStore:401, GatherFoodGoal:71 and 106) show the check was simply missed here. macrotermes.json: eat_fresh_ticks 2400, corpse_decay_ticks 6000. It ends once the first comb is laid; then the body is eaten as designed. Found by reading, not run. Not in part-1-found, OPEN-BUGS or the round 22 notes. Phase 7.1's FoodStore has no such rule.

**Idea for a fix.** In Refuse.findLooseCorpse, findParalysed and destinations, count the garden as having no room while colony.food().needsPhysicalFirstLayer(level) is true. The body then lies where it fell and is dragged out or crumbles by the rules that already exist. Separately, letting a body that is put down keep its age would stop any endless pick-up of this kind.

**The attack on it.** The body crumbles by itself after 6,000 ticks, the worker remembers a body it could not deliver, or the garden check already knows the first-comb rule. I followed the pick, the drop and the age counter.

**The checker.** Refuse.findLooseCorpse asks pickFoodSpot. foodSpots lists empty garden cells and does not ask needsPhysicalFirstLayer. The worker discards the body and carries it. setDown -> depositSeed -> addLayerAt returns false at `first == null && needsPhysicalFirstLayer(level)` for every spot. With none left, stop() calls putDown -> spawnCorpse, a new entity with age 0 and a new id, so neither the 'left alone' memory nor the 2,400 and 6,000 tick limits ever apply. It needs at least one dug garden cell and a death before the first comb. It ends when the first comb is laid. Daughter colonies only.

## young-3: Eggs and winged-to-be nymphs of a colony that died out while you were away stay in the old nest for ever

bug, C, proven, in phase8

**Where.** AntEggEntity.java:119-122, AntLarvaEntity.java:283-286

**What happens.** When a colony dies out while its land is unloaded, the bodies left in the nest should disappear when the land loads again. For the Phase 8 egg types and the nymphs growing into winged adults, the code stops at 'my colony is gone, do nothing' before it reaches the two places that remove them. They stay as frozen leftovers and are saved with the world every time.

**Steps.** 1. In a Phase 8 world have a colony with eggs in the nursery. 2. Go far away until its land unloads and the colony starves and dies out. 3. Come back and dig into the nursery.

**The player sees.** A dead nest with eggs, and sometimes a pale nymph, that never hatch, never starve and never go away.

**Natural colony or scene.** Yes, for any Phase 8 colony that dies out while its land is unloaded: all eggs its queen lays after the founding clutch are of this type.

**Evidence.** In both tick methods: `if (LineageBrood.isProtected(commitment)) { var c = ...getColony(colonyId); if (c == null || ...) return;` runs before AwayLife.backFromFrozen, which discards for `colony == null && manager.endedAway(colonyId)` (AwayLife.java:638), and before the later `if (colony == null) { discard(); }` (egg line 142, larva line 326). The branch for big-soldier nymphs just below handles this correctly: it returns for a missing colony only when `manager.inactiveVersion(colonyId)`. Guards checked: while the nest is loaded this cannot happen, because Colony.isEmpty counts loaded eggs and young, so the colony does not end before they are gone. COLONY_ENDED listeners do not remove brood, and ModEvents.beforeColonyMemberTick only holds back entities. This is the young ones' version of part 1's bodies-3, which covers only the queen and king.

**Idea for a fix.** Do as the big-soldier branch does: when the colony is missing, hold still only if it is an unreadable saved version; otherwise fall through to the normal removal.

**The attack on it.** Something else should clear the bodies: AwayLife.backFromFrozen discards a body whose colony is in endedAway, the once-a-second block discards when the colony is null, and /antcolonies kill sweeps them. I checked whether a stream egg can reach either cleanup. I also checked whether holding unknown bodies still is meant (it is, for unknown or unsupported owners).

**The checker.** AntEggEntity.tick: for a protected commitment, `if (c == null || ...) return;` comes before backFromFrozen (the endedAway discard) and before super.tick and the `colony == null -> discard()` block. AntLarvaEntity.tick does the same. Brood.streamEgg turns every stream egg of a lineage colony into LINEAGE_*_OPEN, which isProtected accepts. ColonyManager.colonyEnded puts lineage colonies in endedAway, so there is positive proof the colony is gone, but it is never read. No other join or tick handler I found removes them. Same pattern as bodies-3 in part 1, but in two other classes that part 1 does not name, so it needs its own repair. Correction: only unfed young and winged-to-be nymphs are held. A nymph fixed as a worker or soldier is cleared normally. Nothing living is lost, only leftovers stay.

## Promises found kept

**young.** Followed through the code and found kept:
- The founding clutch gives three small (female) and two big (male) workers, and the two-egg rescue gives one of each.
- Later eggs follow the female, male, female, male, female pattern.
- What a young one becomes is fixed at hatching or its first serving and never changes afterwards, also not at the worker cap.
- A soldier shortage counts living soldiers and those still growing (seen, as numbers, or frozen) once each.
- A carried egg keeps its identity and remaining hatch time through being dropped, the carrier's death, going into the numbers, and saving.
- The ten-place nursery count includes carried and frozen young, so an eleventh egg cannot be laid.
- Two nurses cannot both serve the same portion.
- The two-second hardening before a molt survives a reload, and a full young one never starves.
- Fungus comb does not bury or drop a nymph.
- At most two reproductive young and eight waiting winged adults.
- A daughter's first seven young may only grow up as real bodies. I checked whether this could block them for ever out of sight. It cannot: an unwatched colony still wants 50 real workers.
- A queenless colony does not end while eggs or young are still loaded.

**forage.** Followed through the code and found kept: a scout's find stays its own until it is home; one investigator goes first and more places open only after a successful return. A finder or cutter that dies, is carried off or is paralysed frees its find and its place. A claim on a plant runs out after 600 ticks and is freed when the job stops; claims are not saved, while private finds and returning cutters are. A worker in unloaded land stays pending and is not turned into a number, also when it is on a hidden trip under the ground. A plant's report ends with its last piece. A load moves from carrier to processor once, and the jaws are emptied only after the comb layer is really placed. A dropped piece loses its harvest credit. Failed ways rest for 20 seconds (2 for scouts) and open again when a wall opens. Regrown grass becomes known again. Harvest bed marks reset safely on any mismatch, and what is saved matches what is loaded. Matabele scouts: a scout that is dead or long missing leaves the count, a recheck's spot is freed when the scout comes back or gives up, only a trip really searched counts as empty, and the last three empty directions are saved, avoided, and cleared on a find.

**garden.** Followed through the code and found kept. (1) One grass piece makes exactly one fresh layer: the piece stays in the jaws until the block really stands. A refused placement keeps the load, and a first bed that is not accepted is taken back. (2) The handoff between two workers: load and garden place move together, the offer runs out after half a second, and the collector gives up after ten seconds, so neither waits on a partner who has gone. A lone big worker does the whole job itself after three seconds. (3) A nurse interrupted with fungus carries on or puts it back, a second nurse cannot feed the same portion twice, and an interrupted meal counts as eaten once. (4) Comb ageing: fresh, ripe, old, one step a second, one tip uses one ripe layer, eaten from the bottom, and tips go with the last layer. (5) The record of which layers and tips came from real grass (HarvestBeds) stays consistent through adding, ageing, picking, returning, saving and loading. I found no ordinary path that writes a record the loader would refuse. (6) The meal counters save and load consistently. (7) The first-comb record: a used first piece cannot be used again, one that is too old or was dropped is put down and not lost, and hunger starts only with the first comb. (8) A daughter whose parent colony has died out keeps its garden, because the ending is recorded. (9) Food carried by frozen workers is not turned into stored food behind the first comb's back. (10) A body becomes one layer of comb, which is the design. (11) Dead termites counted while away give no food. (12) Mushrooms after rain only read the comb and take nothing from it.

**care.** All by reading only; nothing was run. Followed and found kept:
- A carer who dies or leaves cannot hold a job for good. Claims on feeding the queen, the king and the young run out by themselves and are released when the job stops. Wound care and grooming holds also run out.
- A nurse who is interrupted carries on or puts the food back. No meal is made from nothing.
- The egg the king carries has one owner. If he dies, times out or the colony goes far away, it is put down or counted once. It keeps its hatching time.
- The founding pair alone: five eggs come one by one before the first worker can be grown, and the king hands over to the first real nurse. The two-egg rescue batch happens once. A queen with no batch left starves.
- Who is fed first while the player is away: queen, then king, then young.
- A home-grown new pair starts with fresh hunger clocks and does not inherit the old pair's starvation.
- The choice of first nurse and first cutter does not pull diggers or finders off their work.
- King dead, queen alive: her new eggs stop being viable after one brood cycle, and no new king comes. Queen dead, king alive: laying stops. Both match Royal-succession.md, so I did not report them.
- The king saving spent shells is not in this code yet, so I did not report it as missing.

**alarm.** Followed through the code by reading only and found kept:
- Alarms end by themselves. Strength fades, an enemy that only stands there counts for at most one game day (stillFelt), and a branch alarm is cleared when its passage is opened or given up.
- A soldier answers one trouble at a time, and a place it cannot reach is released.
- In the Phase 7 defence nobody is buried by the plug. A sealing job is a short lease (140 ticks) that passes to another worker. A worker or soldier who dies or is carried off is taken off the list. An unloaded worker is kept as absent, not counted as dead.
- A plug that only dries is still recognised as the colony's own. A player's block is never dug away.
- The seal opens at the next foraging time after quiet, at the latest about a day later, provided the gallery beyond it is clear and a worker can reach it.
- Shut-out soldiers get their ordinary beat back after opening.
- Flight attendants give up their post after a bounded shift, when stuck, or in an alarm. The post is not saved, so none stays bound after a load.
- Soldier demand counts living soldiers and growing young once, and falls with the number of workers.
- With the present numbers (crew 50, cap 50) soldiers do not vanish into the numbers just because no player is near.

**flight-start.** Followed through the code and found kept:
- One adult leaves once. The home record is removed and the departure record added in the same step, with nothing in between that could interrupt it, and the same member can never be entered twice. A male's fungus starter has one fixed token and cannot be spent twice.
- One burst of at most 600 ticks per rain, at most two dusks, one release per mound every 20 ticks. A reload does not buy another burst.
- Failed checks (alarm, a blocked mouth, a missing royal, an eaten bed, no landing place) spend nothing. The adult stays at home and can try again.
- Saved flight clock: I went through every condition in valid() against every way observe() can change the clock, and found no real state that would make a saved colony refuse to load. The departure list and its archive also load back what they save.
- Limits: the 32 working places are freed again from dead or withdrawn fliers, and nothing is dropped while a plot still claims it. The full limits (1,024 archived departures, 2,048 home histories, 3 plots) are written in Astra's guide as limits of the test scene, so I do not report them.
- The walk to the exit: all six gardens, side passages, both flank tunnels and ramps come to about 107 cells, under the limit of 160, and the longest walk fits the step and time limits. An adult resting on a comb bed is lifted when a new layer is laid, so it is not buried.
- Exit crews are dismissed when they are too slow, hungry, alarmed or no longer watched, and a new pair is found. An adult waiting under the exit does not stop the lid from closing. If the player walks off with an exit open, the workers close it on return.
- Fliers in the air keep their place through a save. A chunk that is not loaded is never taken for a death.
- The food fields of the test scene do not grow over the exits (I calculated the four exit spots).
- Phase 7.1 has none of these files, so there is nothing to clash when the games are joined.

Already described in Astra's guide, not reported: a male often finds no usable bed, a source that gets eaten, and pairs left without a plot.

**flight-land.** Followed by reading only, nothing was run.
- Leaving or unloading mid-flight: the flier waits in place and goes on later. No death is invented, and its saved stage is kept.
- A partner's real death in the air, on the walk or while digging ends the pair and frees the claim once.
- Ten seconds apart releases both, counted only over ticks where both are really there.
- A single adult at the first dawn, or on a late return after it, fails once and leaves without a corpse.
- Siblings may pair, and pairing needs real contact with a clear line between them.
- Digging survives saving: claim, dug blocks, who dug and the starter are all checked on loading. An absent partner never ends a claim.
- One daughter per seal: the child is made only after both new royals stand in the world, a failed try removes only the new royals and is tried again, and a repeated or torn save cannot make a second child. The two fliers are removed only once the child is confirmed.
- The male's starter is handed over once, gives no food, and cannot be spent twice.
- The first comb: its ledger allows one fresh layer from a real cut within 6,000 ticks, and lost or late cuts are cleared so a new cut can count.
- Household: preparing and undoing the parent sites is self-contained, and setup failure rolls back.

**life-story.** Followed through the code and found kept, for small and big workers, small and big soldiers and winged adults:
- Egg: laid, carried, put down or dropped, it belongs to exactly one place at a time. A carrier that dies, is paralysed, freezes in unloaded land or becomes a number gives the egg back with its remaining hatch time. The king's egg gathering settles the same way.
- Hatching and caste: decided once, small and big workers in turn, soldiers branched off at hatching or at the first serving. The number form and the body form choose alike.
- Growing up: a full nymph waiting for a free place does not starve. Soldiers harden first. The new adult is counted once.
- Going into the numbers and coming out: keeps small or big form, age, last meal and lost legs. Termites travelling hidden in galleries still count as real.
- Jobs by age, hunger and old age: real workers and counted workers follow the same rules. Old age takes workers only.
- Death: a worker or soldier leaves the headcount once, and lets go of its find, building claim, soil pellet, food or egg. It leaves one body. A winged adult's home or flight record is closed once, and its unloaded body is removed when seen again.
- Building, plant, store, hole and leak claims all run out by themselves if the holder is turned into a number, so none stays taken for good.
- A meal in the jaws counts as eaten when the eater is interrupted or becomes a number, never as new food.
- Winged adults' meals are not miscounted as brood meals, and their saved times cannot run ahead of the saved clock.
- All rooms of the one-level nest lie inside the area where eggs, nymphs and bodies are looked for.
- I suspected that a builder holding a soil pellet it can never place would starve. The 240,000-tick log shows 393 pellets let go for lack of a spot and none dropped by a death, so I do not report it.

**grass-story.** Followed step by step through the code; these promises are kept:
- Finding and telling: a small worker's find stays hers until she is inside, is saved with the colony, and is dropped if she dies (FoodMap found, lostFinder, wentHome). She cannot cut it herself, stops scouting and goes home to tell.
- Confirming: one big worker investigates, and more places open only after loaded returns inside the nest. A dead cutter frees her place, and a worker without a load clears her own old entry within a second.
- Cutting: a garden place is reserved before the piece comes off, and the piece is made only after that. Dawn, the end of rain, the plant being eaten by an animal or broken by the player, or another cutter taking the last piece all end the job with no piece made and the reservation freed.
- Carrying: dawn does not stop a loaded worker. Fleeing or retreating interrupts the walk but keeps the piece, and she goes on afterwards. A closed way or full bed makes her wait with it.
- Handing over: the piece moves in one step between two living workers of the same colony who stand close and see each other. Partner death, a stale offer or a busy partner leaves it with the carrier, and a big carrier does the job alone after 60 ticks.
- Pressing in: the jaws are emptied only after the layer is really in the world. A full bed, an egg on the bed or a missing floor sends her to another bed.
- A daughter's first piece: a copy that was already used is not counted twice, a refused piece is dropped only once the loose item really exists, and the five-minute limit simply leads to a new cut.
- Garden: ripening, tip growth, ageing and crumbling keep the marks for plant-fed tips in step with the blocks, and I found no path that would save garden data the game then refuses to load. A tip leaves the comb exactly when a nurse takes it.
- Feeding: if the young one was fed by someone else, died or is full, the nurse returns the tip, and an interrupted nurse carries it on to the queen or puts it back. One serving is one meal.
- Two colonies: each reserves for itself, and a loose piece is taken by one worker only. The small amount of food from nothing where two ranges meet is the known R5-74.

## Not read

- young: The guard-post half of Soldiers.java, the second half of FungusGarden.java, the end of the Phase 7.1 differences in Brood.java, the Phase 7.1 files themselves beyond the differences and the lines named above, and the test classes. Nothing was run: all three finds come from reading the code, not from seeing them in the game.
- forage: FoodWays and ScoutMemory only through their diffs; Claims only by how it is used; the Matabele scout goal that drives Scouts; FleeGoal and RetreatGoal; the saving part of HiddenTrips; most of DangerMap; AwayLife, Errand, Population and Phase8Settlement only in part. The Phase 7.1 versions were read through diffs, not as whole files. Nothing was run (read only), and I looked for no log that shows the 32-plant list full, a far first cut or the watched-comb case, so findings 1 to 3 rest on the code alone.
- garden: Read only in part: FoodStore (deposit, eating, room, claims and first-comb parts; not plant searching and mud casts in full), FeedQueenGoal (not its last lines), ClipGrassGoal, GatherFoodGoal, NestLife, Meals, AwayLife, QueenCare, Nest and FoodMap (as far as the food cycle needed), FeedingGallery (all but its last lines; it is unchanged by 2.0). KingCare and MouthToMouth were not opened. The Phase 7.1 differences of FungusGarden and FoodCycle were only partly read. OPEN-BUGS.md was searched by keyword, not read through. The design notes were searched for the subject; only parts of Fungus-gardens.md, First-workers.md and Phase-5-integration.md were read. Not followed up: whether a player who stands in sight of every old comb bed for a long time can hold up the hidden workers' bookkeeping enough to stop feeding (same rule as finding 1, but it needs a colony of more than about 50).
- care: Read only in part: Brood, Colony, RoyalLineage, FungusGarden, Soldiers, SavannaParts, Phase8Development, Phase8FlightClock, Phase8FlightRuntime (launch gates only), Phase8StarterGarden and Errand.
Not followed: most of AwayLife, Population and AbstractAntEntity, the path-finding behind the care jobs, and what happens to a winged pair between landing and sealing their room.
The long design notes (Phase-8B6, Royal-pair, Nursery, Fungus-gardens, README) were searched for feeding, king, queen and worker-cap words, not read through.
Phase 7.1 was checked only through its differences in QueenCare, FeedQueenGoal, KingCare, FoundingCareGoal and TermiteKingEntity.
Nothing was run in a game. The share of time a full colony is ready to fly, and the chance of a missed dusk, are my arithmetic, not measurements.
- alarm: - Only the parts my subject touches: Phase8FlightRuntime (about lines 60-560), Phase8FlightScene, FoodCycle, Phase7Trial, Phase8Trial, ForagingHoles, Nest, NestWalls, Population, AwayLife, GalleryUpkeep, MatabeleEntity, TermiteWorkerEntity.
- Not read: PlugHoleGoal, ClosedHoles and the danger memory (which holes stay shut after an attack), Raid.java and RaidRules beyond search hits, HeldCells.
- OPEN-BUGS.md was searched for alarm, seal, soldier, retreat and guard, not read in full. The long design notes were searched the same way; Soldiers.md, Phase-7.1.md and Phase-2-retreat.md were read in part.
- One loose end, not reported because I could not show ordinary steps to it: a sealed gallery whose outer part is blocked by water or fallen soil is never opened again (routeOpens), so soldiers shut out there would wait until they starve.
- Nothing was run or tested. All findings come from reading the code.
- flight-start: Phase8Settlement, Phase8Tandem, Phase8DaughterBinding and Phase8StarterGarden (pairing, digging, founding) belong to others; I only looked at how the flight calls them. I did not work out the case where only the nest or only the scene was saved before a crash: an exit could then stay open for good, but I did not prove it. I did not check how long a busy colony's foragers near the mouth can delay closing an exit. Nothing was run, so all findings come from reading and from Astra's recorded numbers.
- flight-land: Phase8DepartureAuthority and Phase8HomeRoute (the way from the bed to the exit), the workers' side of the first comb (GatherFoodGoal, StoreFoodGoal and FoodStore with the marked cut), and what the daughter's royals do after the birth beyond the binding itself. OPEN-BUGS.md was not read through, and the other design files were only searched for this subject. No measured time for a real dig was found, so the odds in finding 1 are my own calculation.
- life-story: Read only in part: StoreFoodGoal (most), Soldiers (about three quarters), Colony, ColonyManager, AbstractAntEntity, FoodStore, FoodMap, Mound (claims and pressing), Errand, Phase8StarterGarden, NestPlan and NestLayout (room depth only), ClipGrassGoal (first half). Not read: the flight, tandem and settlement classes beyond the winged adult's own records, RaidDefence, Phase7SealWork, Alarm, HarvestBeds, GardenAway, Strays, RoyalLineage and Phase8Trial in full, and the goals Scout, Dig, Gather, Retreat, GoInside, PlugHole and Seal. The Phase 7.1 differences were read only for the egg, nymph, away, king and refuse classes, and for the worker, soldier, population and founding ones. OPEN-BUGS and the round 22 notes were searched by keyword or skimmed, not read through. Nothing was run in the game.
- grass-story: Not followed in detail: how RaidDefence chooses and closes passages, Alarm, ForagingHoles and FoodWays (I relied on their answers to 'closed', 'open tonight' and 'reachable'), FleeGoal, Brood's choice of what a young one becomes and the last step from full young to adult, Population's swapping between bodies and numbers, FieldLife's unseen foraging, Nest's bed reachability, and Phase8Development. The three animated ideas lists were not read through. Nothing was run; every finding is from reading only.
