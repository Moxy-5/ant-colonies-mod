# Astra | Termite and Matabele audit

Phase 1 • 12 December 2026 • Gameplay baseline c2d8e108 • Static review

## Decision

**Keep the colony framework and the raid stages. Redesign how jobs finish and how progress survives an interruption.** The strongest evidence points to different parts of the game answering different questions about the same event. A termite can become unavailable for pickup, disappear from a list, and be described as collected. A raid can record food delivered even when the carrier never reached the pile. Fixing walking speed cannot resolve either discrepancy.

The [first pass](astra-colonies-phase-1.md) documents targeting, distant food, raid clocks and defender balance. This report adds the worker, soldier, construction, movement, delivery, performance and test review. References use the source at the gameplay baseline. F means [framework Java](../../framework/src/main/java/com/antcolonies), S means [savanna Java](../../savanna/src/main/java/com/antcolonies/savanna). Tests are under S/gametest. The [bug history](../BUGS.md) is historical evidence. No new runtime results or biological claims are implied.

## What deserves attention first

| Priority | Area | Recommendation | Player-visible reason |
|---|---|---|---|
| 1 | Raid pickup and delivery | Correct what the observer counts before changing behavior | A successful raid can conceal an abandoned termite or an invisible deposit. |
| 2 | Target selection, rescue and regroup | Redesign who can keep a target and when another ant may try | A column can crowd one termite or keep assigning a failed job. |
| 3 | Worker retreat, sealing and soldier return | Separate arrival, interruption and route failure | A worker can lose its retreat order before it is safe. A blocked soldier needs a reason to wait or a route back. |
| 4 | Loading, hidden trips and changing distance | Preserve one consistent record through each transition | The same colony should not restart a march or change its food supply merely because the player moved. |
| 5 | Food and population balance | Revisit after the counts are trustworthy | Hunger and reproduction settings can mask missing food or food from nowhere. |
| 6 | Walking, climbing, animation and construction | Keep existing mechanisms, investigate individual failures | These systems already handle special terrain. Replace a piece only when a repeatable scene isolates it. |

The order is investigative. No feature, tuning change, save-format change or removal of a fallback has been approved or implemented.

## A. Follow one termite worker

**Food collection.** F/entity/goal/ClipGrassGoal.java:65–93, 204–215 checks the schedule, alarm and plant. It reserves store capacity before cutting. GatherFoodGoal.java:80–105 releases a loose seed claim on stopping. StoreFoodGoal.java:41–120 carries an acquired load to a spot, deposits or drops it, then releases capacity on those terminal paths. Its ordinary stop clears the walk and destination. F/colony/FoodStore.java:163–191 reserves by worker identity and prunes by time. This distinction makes sense. Releasing every claim unconditionally on interruption would let another forager take a place still needed by the loaded worker.

**Risk to verify.** A new store attempt resets its elapsed counter. A reservation ages independently. Interrupt a loaded worker with an alarm, let the reservation expire while another worker fills the last space, then resume. Record the carried piece, capacity, plant debit and deposit or drop. A repeatable duplication or loss has not been established.

**Retreat has a concrete ambiguity.** S/entity/TermiteWorkerEntity.java:92–113 gives fleeing and breach retreat the same priority and both request movement and looking. F/entity/goal/FleeGoal.java:99–118 seeks shelter, with a less restrictive fallback. S/entity/goal/RetreatGoal.java:45–102 follows a specific breach assignment. Neither priority alone nor two goals existing proves that both control a worker at once.

- The retreat can end on timeout or when the worker is downed. Failed route attempts add 20 to its counter. Reaching the destination instead stops walking and holds position.
- On stop it calls retreated(worker) without checking arrival. S/colony/RaidDefence.java:308–325 removes the worker from **all** retreat lists where it is not the plugger. The comment describes an arrival. The actual call can also mean an incomplete attempt.
- A second breach is a useful discriminating case. Assign one ordinary worker to both, obstruct the first, and check whether the second assignment disappears. Confirm both assignments actually exist before interpreting the result.
- S/colony/RaidDefence.java:222–253 can seal after waiting even without the designated worker behind the plug. It checks occupancy of the plug cell. A completed block therefore does not prove that every retreat succeeded. This may be an intentional emergency fallback.

**Keep** the distinction between fleeing a nearby threat and retreating behind a planned seal. **Redesign candidate** — identify which breach a worker answered and record whether it arrived, became unable to continue, or no longer had a reason to run.

### Why the young-mound alarm test can stall (492)

TermiteAlarmTests.java:75–118 closes side holes, opens the central shaft and teaches the colony a dead bush 9 blocks across and 1 sideways. The enemy only appears after a worker gets near the bush while a minor is outside. The bush is about 9.06 blocks from the shaft.

[Macrotermes profile](../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) lines 86 and 149 give the bush ordinary food status and a grazing radius of 6. F/colony/FieldLife.java:562–583 permits 6.5 horizontally for ordinary food. F/colony/FoodStore.java:309–328 checks the active holes or feeding from inside, even for known food. S/colony/HoleTurns.java:123–135 builds the list from rotating holes, runways and active new holes. An open central shaft alone does not establish access.

**Strong setup explanation, pending replay.** First log the eligible holes and inside-feeding result. Even if the shaft qualified, it is too far. Verify one reachable food source and assert the alarm actually fires in a separate test from natural foraging. Avoid widening the entire species' range to satisfy this scene.

## B. A soldier that stays outside (548)

S/colony/Soldiers.java:331–352 lets minors escort workers until they are in or the escort period ends. S/entity/TermiteSoldierEntity.java:171–185, 227–241 also allows alarm work. Defence outranks going inside, which outranks patrol. F/entity/goal/GoInsideGoal.java:25–92 occasionally tries a valid inside cell excluding doorways, or a room where required. Failure delays another attempt by 200 game ticks. S/entity/goal/WalkBeatGoal.java:84–126 can independently try a patrol post.

**Important diagnostic distinction.** GoInsideGoal passes a condition for arrival and a point below the colony center to guide the search. The point printed by F/nav/AntNavigator.java:739–745 need not be the only acceptable destination. AntPathFinder.java:77,379–406 can return no route if it exhausts the search or reaches its 6,000 expansion limit. That message does not distinguish the two. Different logged coordinates could also belong to different jobs. The old reports do not prove the soldier could enter a hole merely because the ground at its feet was clear.

Recreate the day change with an open return, then a closed one, then a new opening. Log the job requesting the path, whether escort or alarm still applies, reachable entrance cells, accepted inside cells, expansion count and termination reason. Try a minor already outside when a seal closes. Preserve the historical seeds and sites from bug 548. Its original per-incident reports are listed as unavailable.

**Save boundary.** S/colony/RaidDefence.java:397–434 persists packed seals. Unpacked plans, retreating workers and the individual shut-out list do not round-trip. Raid.java does persist raid progress. Compare saving immediately before sealing and immediately after it with a continuous run. Verify who guards the gap and who can get home. This asymmetry is documented behavior. Its contribution to 548 is unknown.

## C. From scout to prey pile

1. **Discovery.** S/entity/goal/MatabeleScoutGoal.java:765–794, 970–997 reports the find with a trail on return. S/colony/Raids.java:765,865,1108 evaluates interest, stores the discovery and constructs the column. Distinguish a bad find, an expired one and a reachable site that became empty. Losing the scout is different from checking an empty site.
2. **Travel.** Raid.update handles muster, outward march, halt, attack, regroup and home. RaidMarch steers the moving column. MatabeleRaidGoal.java:137–236 consumes orders. Preserve this separation. See first pass for 461, 462 and 635. A leader's position after reload and the right to continue pursuing an old target need separate checks.
3. **Regroup.** S/colony/Raid.java:2185–2269 gives priority to injured ants for empty jaws, then prey for carriers with room. Its available prey list excludes pinned and temporarily unreachable termites. It can leave when gathered and no one is fetching, or at the time limit.
4. **Pickup.** Raid.java:2279–2305 checks assignment, reach, live paralysis and capacity. Successful pickup removes the insect, increases the load and clears the assignment. This gives a useful point at which to count an actual transfer.
5. **Delivery.** S/entity/goal/BringPreyGoal.java:56–145 waits until the carrier is out of the column. It can deliver at the pile, seek a way home when far out, or credit the load out of sight after repeated local failures or timeout. S/colony/PreyPile.java:117–150 increments broughtIn before physical placement. Partial layers and counted deposits are legitimate. A higher total alone does not prove a walk to the pile.

### Two specific paths worth reproducing

**The diary can overstate success.** Raid.noWayTo marks the target unavailable for 200 ticks. The departure message counts leftovers in the already filtered list. With one live, paralyzed, unreachable termite, no other eligible targets, everybody gathered, and no outstanding fetch, the message can say “everything stung is picked up.” Check the raw stung list, status of each insect, assigned carriers and actual loads at departure. This is a code-level counterexample, not a measured frequency or a proven explanation for every long regroup in bug 453.

**An unreachable rescue can be assigned again.** MatabeleRaidGoal.java:211–215 reports a failed walk for an order with a target ID. Raid.noWayTo clears the assignment and records a wait against that ID. preyLeft checks the wait. hurtWaiting at lines 2350–2358 only checks the injured ant's state. Another assignment can therefore be made before the wait expires. The carrier also has its own retry delay. Compare one blocked rescuer, a second with a clear path, and a casualty nobody can reach. A delay shared by every rescuer could prevent a good rescue. Record failed ant and target pairs before choosing a fix.

### What the test actually proves

MatabeleRaidChainTests.java:302–303 calls the ordinary chain for the test named everyTermiteStungInTheOpenIsCarriedHomeAndNobodyFightsPastTheSpot. At lines 553–568 and 830–835 the normal case requires at least one credited prey item, no tracked termite still alive and paralyzed, and the other stage, return and watch checks. It does not match every stung ID to a pickup and every bundle to a delivery. A recovered termite would also pass the final paralysis check. The six-worker comparison at 316 is a separate test.

**Preferred evidence.** For a controlled raid, follow unique stung insects through pickup, recovery, death, abandonment or continued uncertainty. Reconcile collected units against physical deposits, fallback credits, loads still carried and losses. Count each transfer once. Track injured nestmates separately. Preserve the original test as a broad journey check.

## D. Colony continuity and construction

**A hidden trip is a third state.** S/colony/HiddenTrips.java:184–199 removes the body from the world while keeping a trip and its colony count. It can reappear at an opening or be folded into the colony on departure (203–241, 287–296, 372–384, 494–527). F/colony/AwayLife.java:356–364,459–470 handles the adult and carried food. If the saved body cannot be recreated the trip falls back to caste alone. That branch has less information than an intact body. It does not establish that valid saves routinely lose cargo. F/colony/Population.java:179–218 distinguishes adding a member from changing where it is represented.

Count each adult once across active, hidden, frozen and inside states. A useful test cuts a gallery open while a loaded worker is travelling, saves at the transition, then moves the player away. Check identity while represented individually, caste totals after conversion and a single food credit. Existing tunnel reload and hidden-break tests are good starting points.

**Garden.** S/colony/GardenAway.grow estimates ripening, nodules, ageing and crumbling. F/colony/NestLedger.java:122–149 applies bodies, additions, nurse food, ages and removals in order, subject to visibility and work limits. Preserve this order. Compare mature comb with equal incoming and outgoing food, then break one comb while changes are pending. Check outstanding changes as well as visible layers before declaring a mismatch.

**Building.** S/entity/goal/BuildMoundGoal.java:226–267 restricts attempts per tick and remembers failed sites. S/colony/MoundAwayBuilding.java:39–67 uses digging credit, limits passes and sorts the plan from low to high. GalleryCatchUp.growNow uses existing tunnels and the gallery plan. The two building paths have different opportunities to place a block. Compare final connected rooms, usable exits, soil and unfinished work after equal time. Exact block-by-block timing is unnecessary. Include player damage and a blocked repair. Profile repeated plan copying and sorting on return before deciding whether to change it.

## E. Movement, animation and cost

- Ground movement reaches F/nav/AntMoveControl.java:37 through a requested pace and movement attribute. Climbing uses AntNavigator.java:2566–2602 with a minimum, climb multiplier and pace. Doorway motion temporarily scales the pace (2382–2385). A route, a requested pace and actual displacement are different observations.
- F/entity/AbstractAntEntity.java:3525–3536 derives visible walking from displacement, includes vertical travel while climbing and smooths changes. Separate start and stop thresholds reduce flicker. The worker animation file has explicit stride notes for walk_slow, walk and walk_fast (91, 6477, 12178), despite the older fallback comment near 3468. Check the active clip and whether the stride was read before changing fallback speed.
- Use three synchronized views of one ant on flat ground, entering a vertical shaft and returning with a load. Record order, route step, actual position, surface, body orientation, clip and foot contact. Track the passenger separately for bug 176 and the slow-to-fast transition for 308. A leg pop with smooth world movement belongs in the visual review. No new film was recorded.
- The [November 28 comparison](../soaks/2026-11-28-review-fix-b10-raid-4x5.txt) shows 32 watched raids in each run, 16 then 15 home with prey, but 186 then 101 termites credited. Several changes landed together. This is **not** a causal estimate for any one change. Track both frequency and amount. The four servers reported middle tick times of 7.69, 9.24, 6.98 and 10.00 ms in their sampled summaries. One summary reached 63.51 ms. These are historical samples, not a current benchmark or individual-frame measurements.
- For the next baseline compare the same seed, weather, population and player route. Capture median and slowest 1% of server tick times, route searches and expansions per job, catch-up work, save size and client frame times separately. Compare quiet mound, alarm, raid, return after absence and repeated failed routes. A large save alone does not prove lag.

## Test inventory and proposed acceptance scenes

The reviewed source contains 186 @GameTest declarations in S/gametest files named Termite*Tests.java or Matabele*Tests.java. This is a source count, not a pass count. Shared framework and other suites are outside this count. The examples below describe the particular tests inspected or located, not an assertion that no other coverage exists.

| Existing evidence | Additional discriminating scene | Measure |
|---|---|---|
| TermiteAlarmTests, young shaft | Confirm eligible food first, then introduce the foe directly in a second scene | Did the threat spawn, did the worker hear it, where did it go? |
| TermiteRaidDefenceTests, seal behind soldiers | Two breaches and a blocked retreat, save either side of sealing | Worker assignment, position and seal ownership |
| TermiteSoldierTests, minors go in last | Close the final exit before the last guard returns, then reopen | Active job, route failure reason, time to enter |
| TermiteAwayTests and tunnel/hidden-trip scenes | Loaded worker, breach, reload and departure together | Count, cargo and store credit once |
| TermiteRepairTests and mound construction scenes | Remove a block during deferred work | Connectivity, soil and pending repairs |
| MatabeleRaidChainTests, slow tail and full journey | Retreating prey, blocked casualty, one unreachable stung termite | Who kept a target, who arrived, what the diary said |
| MatabeleRaidChainTests, flat and uneven journeys | Save at a bend, then compare leaving without saving | Leader, distance, remaining time, roster |
| Watched/away catch comparison | Same defended mound in both modes, repeated across seeds | Losses by caste, incoming prey and survival |
| Climbing and body tests | Slow-to-fast turn, wall transition, carried nestmate | Displacement, orientation and visible feet |

## Phase 1 conclusion

The review supports selective redesign. The strongest first experiment is a small raid with one reachable termite and one that becomes unreachable after being stung. Watch the departing column, record the diary, and reconcile the pile. It exercises a known reporting gap without introducing another species or tuning the ecosystem.

Before implementation, settle three design decisions in phase 2.

1. **What counts as a successful return?** Recommend a physical deposit when observable. Preserve food through an explicit recovery mechanism when simulation must take over. Report the two separately.
2. **When should a pursuer give up?** Recommend allowing a brief overlap as prey moves, then redistributing persistent excess chasers. Derive timing from footage.
3. **What can a distant colony assume?** Recommend separating unexplored terrain from terrain known to be depleted. Preserve observed scarcity and compare outcomes over several days.

This closes the architecture and source review at the stated baseline. The runtime causes of 453, 461, 462, 492, 548 and 635 remain unconfirmed. No builds, game tests, new soak runs, visual playthroughs or save migrations were performed. No code, assets, existing test expectations or shared issue records changed.
