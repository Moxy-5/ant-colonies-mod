# Astra | Colony audit, phase 1

First pass • 12 December 2026 • codex/astra-colonies • baseline c2d8e108140abe914d04072bff5153309dd90cd3

## Recommendation

Keep the raid stages, navigation tools, physical fungus comb and separate colony framework for now. Investigate the moments when an insect changes jobs, a player leaves or a world reloads. The code can make two reasonable decisions at different times that add up to visibly wrong behavior. Replacing the walking code first would make it harder to isolate those cases.

This is a source review with historical evidence. I have not run a new game, replay, benchmark or test suite. Findings below distinguish code paths from past observations and untested explanations. No gameplay changes are proposed for this phase.

## 1. Why several ants can chase one termite

**Code confirmed, exact cause of bug 635 still open.** The original crowding issue 483 was marked fixed. Bug 635 records four and five chasers in the slow-tail test, with a failure in one of three isolated runs. That test's name is misleading for diagnosis. Its observer checks the attack too.

- Framework entity/goal/FightGoal.java lines 96–101, 210–222 and 353–390. A normal new choice counts nestmates in a box around the fight spot. Two hunters usually close that option. Retaliation returns before this count. A termite within striking reach is also exempt.
- The ant can keep its previous target through goesFor even when a new choice would reject it for crowding. That check covers eligibility, distance to the fight spot and whether pursuit is worthwhile. It does not check how many others are chasing.
- Savanna gametest/MatabeleRaidChainTests.java lines 83–86 and 678–691. The observer counts living colony fighters outside striking reach every tick. It allows two plus one retaliator. It does not check why each ant chose the target. The comment near 678 says two while the executable limit is three.

**Concrete scenario to replay.** Several ants are close enough to strike. The termite moves away. Those ants are now chasers, although nobody selected a new target. The test can reject that situation even if each initial choice passed. Multiple retaliators or hunters outside the search box are separate explanations. None is proven to have caused the recorded failure.

**Deciding evidence.** For each ant follow target ID, distance, strike reach, choice reason, nearby hunter count and time held. Compare a stationary termite, a retreating termite and one that bites several ants. Separate a one-tick overlap from sustained pursuit down a gallery. Do not raise the test limit to hide the symptom. Decide in phase 2 whether the rule governs choosing, continuing, or both.

## 2. A colony can get food from empty land

**Code confirmed, current size of effect unmeasured.** Framework colony/FieldLife.java lines 275–292, 542–544 and 631. When away, outside work is allowed, a gallery system exists, workers are free and none were assigned, the fallback converts worker time and travel distance into food. It credits the food store and nest ledger without consuming a specific plant. Assigning some workers to actual plants suppresses that fallback. The gate is successful assignment, not simply the existence of grass.

The earlier termite review R5-73 records 12 distant colonies near the worker cap. That observation alone cannot tell us how much this fallback contributed. It was introduced to prevent starvation when distant land was unknown. Simply deleting it risks bringing that problem back.

**Deciding evidence.** Compare copies of one colony with unknown land, surveyed exhausted land, one accessible plant and abundant food. Keep starting workers, stores, weather and elapsed game time equal. Compare watched, distant loaded and unloaded conditions. Count actual plant debits, estimated food, comb, meals and population separately. Verify the return to visible blocks. Do this before changing hunger, queen production or raid frequency.

## 3. A raid has several ways to leave the screen

**Reload, bug 461.** A historical run recorded four of 35 watched raids restarting near home with most of their time spent. Savanna colony/Raid.java lines 1175–1188 and 1248–1279 save and restore stage time AND front distance. RaidsAway.java lines 487–539 holds saved raids for restoration. RaidMarch.java lines 238–245 sets the restored front and head, then lines 336–338 measure the front from the leader or first available ant. A saved distance does not guarantee that the first ant is physically there. The cause of the misplaced bodies remains open.

Compare uninterrupted travel, leave and return, and save and reopen at the same bend. Capture leader identity, positions, route, saved distance, first measured distance, head, members still emerging and time left. Check the first divergence before extending any time limit.

**Disappearing during attack, bug 462.** Raid.java lines 1413–1465 adjusts clocks after long gaps and when every body is missing but membership remains. RaidRules.java lines 119–129 calculates age from game time minus stage start. The old observation of 150 seconds against 120 does not prove the attack continued for 150 active seconds. Compare the last update and observer sample on the same tick, including partial disappearance, all missing and conversion to numbers. Keep this separate from loading a saved world.

## 4. A watched raid and an unseen raid can cost different amounts

**Different mechanisms confirmed.** Raid.java lines 1984–1987 and 2034–2072 estimates responding soldiers from both castes when simulated, around 60 percent up to 12, with a 25 percent chance per responder of being stung. Physical defence involves local alarms, soldiers and sealing the breach (Alarm.java, RaidDefence.java lines 222–285). R5-68 reports different resistance. The existing comparison in MatabeleRaidChainTests.java starting at 316 sets up six lone workers. It cannot establish parity for a defended mound.

**Additional accounting question.** The simulated soldier loss selects minors if any are inside, otherwise majors. It credits the rolled catch without using the returned loss. Framework colony/Population.java lines 410–435 converts physical units to represented units probabilistically and limits loss to available members of the selected caste. Different totals are expected under that scaling. Check whether scarce minors alongside abundant majors bias losses across many raids. Never equate one represented worker with one prey item without checking the conversion.

Compare identical defended mounds with zero, few and many guards. Measure distributions of prey, casualties by caste, injuries, remaining workers and future site use. Include bugs 491 and 497 before tuning survival. Identical random outcomes are unnecessary.

## What to preserve and what still needs tracing

Paths above and below use framework/src/main/java/com/antcolonies and savanna/src/main/java/com/antcolonies/savanna. Line numbers refer to the baseline.

| Area | First assessment | Remaining check |
| --- | --- | --- |
| Colony and population | Keep the split for now. ColonyManager.tickColonies selects near or away. Population.tick and tickAway both call meals. HiddenTrips.tickAway folds travellers back and clears trips. | Follow one worker and its load through a hidden trip, a breach, unloading and saving. Verify it is accounted for once. |
| Worker jobs | Inspect interruption first. TermiteWorkerEntity.registerGoals puts escape and retreat above eating, storing and construction. Equal priorities alone do not prove conflict. | Trace job start, stop, carried items, reservations and return to work after alarm. |
| Walking and animation | Keep AntNavigator's route following, stuck recovery and diagnostics pending evidence. RaidMarch also sets movement intent. | Compare requested and actual speed, failed paths, wall transitions and visible foot motion on the same timeline. Separate bug 176 from path failure. |
| Galleries and mound | Galleries.tick plans growth and holes. tickAway runs a smaller rotation. GalleryCatchUp.cameBack and MoundAwayBuilding handle deferred work. | Trace a broken, plugged and reopened gallery across absence. Test whether a soldier can actually return, including bugs 361 and 548. |
| Garden | Preserve the layered comb. GardenAway.grow records ripening, nodule growth, ageing and loss in the ledger. | Reconcile ledger, physical layers and meals after a return with missing comb blocks. |
| Raid lifecycle | Keep the stage sequence and independent diary tests. | Follow scouting, loss of a target, regroup, wounded transport, return and prey deposit. Inspect unreachable stung prey in bug 453. |
| Performance and saves | No fresh measurements. A day-one mound sample in the November 27 raid-prove after report attributed 176 of 368 kB to hidden trips. | Measure typical and worst tick times, save size and return latency separately. File size alone says nothing about lag. |

## Evidence and next pass

- [Bug history](../BUGS.md) and [open index](../OPEN-BUGS.md). Historical reports are leads, not fresh reproductions.
- [Termite review](full/round-05-termites.md), [Matabele review](full/round-06-matabele.md) and [raid review](full/round-11-raids.md). Check each against current source before adopting older recommendations.
- [Recorded raid run](../soaks/2026-11-27-raid-prove-6x4-after.txt). Preserve existing evidence and use isolated copies for any future experiments.

Next read-only pass should trace worker interruptions, soldier return paths and scout-to-deposit ownership in detail. Record which existing tests actually exercise those transitions. Leave balance changes and preferred behavior for phase 2, and new baseline experiments for phase 3. This first pass is not sign-off on the full systems.
