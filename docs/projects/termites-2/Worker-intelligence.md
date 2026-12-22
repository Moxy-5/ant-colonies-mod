# How workers find food and call for help

Termites 2.0 • 12 December 2026 • Minecraft design and implementation plan

**Build the first experiment around a fork in a tunnel.** A minor finds food down one branch and returns. One major investigates, cuts a piece and comes back. Traffic builds along that branch while a few minors keep exploring. Break the route and watch the traffic change. The player should be able to explain the change by following individual termites.

## What the animals suggest

The [comparison of two Macrotermes species, page 33](https://uieis.univ-tours.fr/colloques/2000_UIEIS_Dijon/2000_UIEIS_Dijon_actes.pdf#page=33) describes mostly minor explorers in M. bellicosus. Recruitment of majors followed a major's own contact with food and return. In a trail choice experiment both worker forms even preferred a trail made by minors over a mixed one. The reason remains uncertain. Keep exploration useful when traffic is heavy. Avoid assuming that every passing termite makes a trail more attractive.

[Excavation experiments in two other Macrotermes species](https://pmc.ncbi.nlm.nih.gov/articles/PMC5474063/) suggest that actively digging neighbors help draw workers to a site. [Vibration experiments in M. natalensis](https://pubmed.ncbi.nlm.nih.gov/23926309/) document alarm relays, retreating workers and approaching soldiers. Use these as behavioral references. The thresholds, workload limits and travel rules below are Minecraft design choices.

## What a worker can learn

| Cue | Where it is available | What changes | When it ends |
|---|---|---|---|
| Antenna contact with food | At the food, including wood reachable from inside a gallery | The finder remembers the source and can sample it | The finder reports it, dies or discovers it is gone |
| Returning explorer | At the nest entrance or local gallery junction | A nearby available major can follow the route to check the find | One investigator takes the place, or the report expires |
| Returning major with evidence of food | Along the actual return route, especially at forks | Additional cutters and carriers become eligible as space opens | Successful returns stop, the patch is exhausted or the route closes |
| Workers digging or fresh unfinished edges | On the same accessible work face | Another minor joins if there is room | The face is complete, full or unsafe |
| A hungry dependent, unattended egg or delivered plant piece | Inside the relevant chamber | A free nurse or processor takes one job | The recipient is fed or the item is transferred |
| Local alarm or direct encounter | Where the existing danger signal reaches | Exposed workers retreat. Soldiers approach. Nearby minors seal from safety when possible | Each incident clears independently. Recheck the route before resuming |

Use a brief antenna sweep when workers meet at a junction and a head turn before committing to a branch. Allow workers to pass without lining up for a paired animation. Show increasing traffic, actual cargo, digging and drumming in normal play. Reserve colored routes and labels for a developer display.

## One decision at a time

Keep the current Minecraft goals for walking, digging, eating, feeding, carrying and hiding. Add a termite-specific choice of work before a goal takes a target. A worker keeps its form and age, a current job and target, any cargo, a private discovery and a short memory of failed approaches.

1. **Respond to immediate danger.** Keep the identity of the breach and the direction of safety. Hold cargo through a retreat where possible. A real drop transfers ownership to the dropped item once. A blocked retreat is still unresolved.
2. **Resolve obligations.** Finish a safe handoff or move toward a safe place to put the load. Meet urgent hunger without deleting cargo. A birthday or fresh recruitment signal can wait.
3. **Continue useful work.** Keep a reachable assignment until completion, failure or a meaningful interruption. A carrier with a legitimate destination can finish after the foraging window closes.
4. **Choose among nearby opportunities.** Filter by caste, reachable opening, weather, safety, available place and receiver capacity. Prefer urgent care and repairs, then age-appropriate work, stronger evidence of food, shorter trips and less crowding. Break ties by stable worker and target IDs. Try a route only for the best candidate.
5. **Recover from failure.** Release only this worker's place. Remember the failed approach briefly. Another worker can still reach the opposite side. With no useful task, inspect nearby surfaces, groom or rest before reconsidering.

Young minors nurse, older minors build and scout. Young majors process, older majors cut. Both carry. Preserve minimum care coverage when recruiting. In the [first five](First-workers.md) and two-worker recovery, relax age first. A lone major can investigate, cut, carry and process in succession. No second major or physical meeting is required. If no major is available, minors can bring back loose fragments. Keep the shortage of cutters visible.

## A route has memory, a delivery has a receipt

Keep three questions separate. Does the colony know food was there? Can another worker reach it now? Has the garden actually received food?

| Event | Server action |
|---|---|
| Minor finds a tuft outside | Save the discovery on the finder. Other workers can independently encounter it. They cannot recruit from this discovery yet. |
| Finder returns to a connected entrance | Publish the patch and the actual way back. Offer one investigation per patch across all exits. A major that independently found food can supply its own confirmation. |
| Major reaches the food | Record verified contact for this trip. Cut only with a real source and a destination. A reservation or an outbound walk proves neither. |
| That major returns | Confirm the route once if the source is still usable. Start with one more cutter when space allows. Let successful returns open more places up to available cutting positions, remaining pieces, free workers and garden capacity. |
| Carrier deposits a piece | Transfer that piece once into the existing garden system. Only this event credits a delivery. An interrupted carrier can confirm a route without depositing. |
| Last piece is cut | End recruitment immediately. Let loaded workers finish. Retain the physical gallery under existing upkeep rules. Regrowth needs a fresh observation. |
| A branch floods, closes or comes under attack | Suspend new departures through that branch. Preserve other exits to the same patch. Reopen cautiously after a local check. Unknown unloaded terrain is not proof of destruction. |

Keep one small record per active exit and food patch. Store the existing patch key, exit, last report and confirmed return times, and a bounded strength. Associate the route with existing gallery junctions and runway ends. For an exposed stretch remember only essential turns. At a fork, offer the next connected branch to the existing navigator. Avoid plotting a straight line through walls. If the test shows workers bypassing the fork, add a waypoint there before considering broader navigation changes.

Use the current trail half-life as the first memory baseline. Compute decay from elapsed game ticks on access. A closed exit or verified missing source overrides even a fresh trail. Keep checking other branches with the existing occasional scouting trips. Ordinary footsteps never renew confirmed food evidence.

## Minecraft implementation

| Existing code | Change in order |
|---|---|
| [TermiteWorkerEntity](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteWorkerEntity.java), [Colony](../../../framework/src/main/java/com/antcolonies/colony/Colony.java) | Keep the worker population count and existing goals. Store minor or major separately from age and current job. Allow termite goals to consult a shared choice for that worker. Preserve the shared role defaults for ants. |
| [FoodMap](../../../framework/src/main/java/com/antcolonies/colony/FoodMap.java), [FoodStore](../../../framework/src/main/java/com/antcolonies/colony/FoodStore.java) | Preserve private outdoor discovery and direct contact with food inside. Expose termite-specific checks before target selection. Apply the same checks to automatic gathering and scouting so blocked known food cannot suppress exploration. Keep plant claims and storage reservations authoritative. |
| [ForagingTrails](../../../framework/src/main/java/com/antcolonies/colony/ForagingTrails.java), [FoodWays](../../../framework/src/main/java/com/antcolonies/colony/FoodWays.java) | Preserve traffic counts used by sentries. Both claiming and cutting currently record visits. Add confirmed returns separately in a termite colony component. Use existing holes, galleries and covered runways to index choices. Keep Matabele raid scent separate. |
| [Alarm](../../../savanna/src/main/java/com/antcolonies/savanna/colony/Alarm.java), [GalleryWeb](../../../savanna/src/main/java/com/antcolonies/savanna/colony/GalleryWeb.java) | Reuse the local drumming system and planned gallery shapes. Let nearby work attract helpers within free working positions. Keep a repair from sealing an occupied return path. |
| [HiddenTrips](../../../savanna/src/main/java/com/antcolonies/savanna/colony/HiddenTrips.java), [AwayLife](../../../framework/src/main/java/com/antcolonies/colony/AwayLife.java) | Preserve the same worker and its trip across hidden movement. Audit conversion to population counts before enabling recruitment away from the player. |

### Keep the server work small

See the [blocked fork experiment](Worker-performance.md) before changing job timing or failed route memory. Measure the existing protection against repeated searches first.

- Use server game time. Clients render the chosen action and existing entity movement. Send action changes only. Scent needs no placed blocks, block entities, cloud entities or per-tick network updates.
- Keep urgent danger and active movement responsive. Stagger optional job reviews by worker ID over 20 ticks. Try at most three local candidates per review from cached chamber or junction lists. Recheck sooner when a target disappears. Measure these starting limits before tuning.
- Start with up to 32 active route entries per colony. Evict stale, unused entries first. If every entry is busy, defer additional recruitment. Keep current trips and loads intact. Expire claims by game time. Never force-load a chunk to check a rumor.
- Preserve the current 50-body setting. At a distance use counts by form and age with the same limits on available food, travel, losses and garden space. Preserve actual shortages by caste. When a specialist exists only in the counts, bring that worker into view at a valid transition point as space opens. Never invent a second worker. Keep the soldier allocation within the shared body budget. Do not grant a free delivery when switching simulation modes.

### Save, distance and recovery

The current food map saves reported discoveries and drops unreported ones on reload. Preserve pending termite reports with their actual finder. Save the form, trip identity, origin, contact evidence, cargo and whether return or deposit has already been counted. Rebuild temporary claims from valid jobs. Keep old saves readable and test migration on copies before adopting it.

The current away conversion can call `wentHome` and credit held food together. For a trip still outside, retain a pending return with remaining travel time and risk. One owner at a time holds the piece, whether visible, hidden or simulated. On reappearance settle only completed events. A breach during hidden travel must reveal the worker at its current progress. A dead finder cannot report. An unloaded finder remains pending.

## First implementation and acceptance tests

1. **Observe first.** In a separate test world use two equally long connected branches, one returning route and a known garden with room. Start at night. Record the current one-worker-form behavior before changing it. Log worker ID, form, job, patch, exit, claim, contact, return, cut, deposit and failure reason. Use the same seed and clock for comparisons.
2. **Build the fork experiment.** Add persistent worker form and the report and confirmation checks. Put food on one side, then mirror it. Hold the explorer outside, then hold the first major outside. No shared recruitment before the report and no group of cutters before confirmation. Independent discoveries are logged separately. A single tuft with one piece left must never attract a queue.
3. **Interrupt the route.** Block one branch, introduce a second source, exhaust the first, and sound an alarm at one exit. Confirm an unaffected nurse keeps working, returning loads survive and other routes remain available. Repeat with one minor and one major.
4. **Prove continuity.** Reload before a report, during hidden travel and between return and deposit. Repeat watched, distant and unloaded. Reconcile cut pieces against carried, dropped, deposited and lost pieces. Verify the same worker totals and no duplicated reports. Check that sentry placement still follows real traffic.
5. **Expand only after the fork works.** Apply the same job rules to nursery care and construction. Check two simultaneous breaches. Compare the old and new behavior with AI active in matching mature nests of 200 workers and 50 soldiers using the normal 50-body setting. Use TermiteStressTests for separate 60- and 100-body comparisons. The film scenes disable AI and measure rendering only. Record server tick time including the slowest 5%, route searches, retries, completed deliveries and waiting time. Investigate any slowdown or loss of productive work before rollout.

Use [project testing guidance](../../TESTING.md). Start with affected cases in TermiteFoodTests, TermiteForagingTests and TermiteJobsByAgeTests. Add TermiteAwayTests, TermiteAlarmTests, TermiteSoldierTests and repair cases as those systems change. Coordinate shared framework edits before implementation. This experiment needs no Drylands terrain or final assets.
