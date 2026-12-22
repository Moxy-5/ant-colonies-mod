# Worker performance at a fork

[Performance plan](Performance.md) · [Worker intelligence](Worker-intelligence.md) · [Code review](Code-review.md) · 12 December 2026

**First experiment proposed.** A worker on the west side loses access to a plant. Can an east-side worker still bring a piece home without sending every other worker to search the blocked side? Keep a nurse feeding brood throughout. Use today's single worker form first so the cost of adding two forms can be measured separately.

## What the code already does

| Decision | Current behavior | Consequence |
|---|---|---|
| Look for work | [AbstractAntEntity](../../../framework/src/main/java/com/antcolonies/entity/AbstractAntEntity.java#L633) samples randomly per eligible check and looks more often just before becoming idle. Loose pickup asks with 1 in 20 odds. Clipping and scouting ask with 1 in 40. | A fixed review every 20 ticks could increase work. Count actual reviews, including idle bursts, before changing cadence. |
| Select a plant | [FoodStore.findGrass](../../../framework/src/main/java/com/antcolonies/colony/FoodStore.java#L291) counts claims, walks the plant list and scores eligible targets. [ScoutGoal](../../../framework/src/main/java/com/antcolonies/entity/goal/ScoutGoal.java#L69) also asks for a best plant to decide whether to explore. | Measure selection time separately from walking. A limit of three candidates saves little if every worker still scans all plants to choose those three. |
| Walk | [AntNavigator](../../../framework/src/main/java/com/antcolonies/nav/AntNavigator.java#L62) remembers a matching failed request for 10 ticks and limits replans. [SearchMemo](../../../framework/src/main/java/com/antcolonies/nav/SearchMemo.java) caches block facts within a single search. [Errand](../../../framework/src/main/java/com/antcolonies/entity/goal/Errand.java#L281) can search several receiving spots together. | Reuse these protections. Do not share a complete footstep sequence across workers with different starts, clearances or cargo. |
| Fail to reach food | [ClipGrassGoal](../../../framework/src/main/java/com/antcolonies/entity/goal/ClipGrassGoal.java#L157) passes a 400-tick failure to [FoodStore.noWayTo](../../../framework/src/main/java/com/antcolonies/colony/FoodStore.java#L346). Every worker selecting that plant through findGrass sees the same exclusion. | This prevents repeated expensive searches. A single inaccessible approach can also hide another usable one for 20 seconds at 20 ticks/s. Reproduce that effect before changing it. |
| Harvest | [FoodStore.clippedGrass](../../../framework/src/main/java/com/antcolonies/colony/FoodStore.java#L634) uses the same busyGrass collection for a 200-tick rest after a cut at a single-cutter plant with pieces left. Claims and cuts both record trail visits. | Keep that rest and the plant's shared capacity across all exits. A visit is neither successful delivery nor major confirmation. |

## Run the fork twice

Use a known, uncut short dry tuft and an empty receiving bed at night. Give both approaches equal length and verify both are eligible under the current hole rotation. Exclude loose items and shortcuts. Keep the same weather, worker ages and initial hunger. Log actual paths. The existing clipping goal asks for a suitable foothold near the plant and can choose another way around.

1. **Connected fork.** Start with both arms open. Close west after a worker commits. If it takes east successfully, record a useful detour. A closure alone does not prove that a search failed.
2. **Isolated approaches.** Put the first worker on the west side with no path back to the fork after closure. Keep the east worker connected to the plant and garden. Establish a real failed west request before releasing the east worker. Verify the west plant claim has been released, the plant has pieces left, there has been no recent cut and the east worker knows the source. Compare east eligibility immediately before and after failure, at 399 ticks and at expiry. Use a separate copy to let east harvest normally. This distinguishes selection delay from walking and cutting time.

Mirror the sides. Replay with both closed, with the west door reopened early, with one piece left and with a local alarm. Repeat at ordinary colony size under the [paired protocol](Performance.md#first-comparison). For sustained throughput use several replenished test patches and record each replenishment. Keep the single tuft for exact accounting.

## Trial changes, one at a time

**A. Limit repeated failures without closing good approaches.** Only if the isolated case shows a lost opportunity, separate failed access from plant rest in the termite trial. Share a temporary failure for the observed approach and patch. Distinguish indoor feeding from an outdoor approach. Use the actual last junction or exit when known. A guessed nearest exit is weak evidence. If the approach is unknown, retain the current conservative fallback during the comparison and count those cases.

- Keep one probe in flight per failed approach when its wait expires. A confirmed local repair can release that wait early. Invalidate only affected approaches. A busy doorway, missing chunk or search reaching its expansion limit cannot establish permanent closure.
- Preserve [Errand's own avoidance](../../../framework/src/main/java/com/antcolonies/entity/goal/Errand.java#L46) in the first comparison. Test the same worker switching sides separately, because its personal memory can still suppress the plant. Keep claims, cut cooldowns, depletion and actual losses authoritative across both sides.
- If both sides fail, count repeated searches as the crowd grows. More waiting workers should not cause a fresh failed search each. If the existing navigator already detours reliably and the second case is rare, keep today's behavior.

**B. Reduce repeated selection work if the scans dominate.** Share a short list of possible patches by junction. Apply private discovery, role, local danger, available pieces, claim limits and receiving capacity per worker before committing. A scout needs to know whether usable food exists. Measure an early exit against the full ranking pass. Retain occasional exploration and indoor access. Recheck claims at pickup. The [loose-item goal](../../../framework/src/main/java/com/antcolonies/entity/goal/GatherFoodGoal.java#L49) remains a separate case.

**C. Smooth optional decisions only if spikes remain.** Compare current timing with the proposed 20-tick stagger, three local candidates and one selected destination per review. Rotate candidates so a fourth valid patch cannot starve. Try the existing proposal of 32 active route records per colony. Test the 33rd with all 32 busy. Preserve loads, active trips and urgent danger responses. Do not stack a new random wait on top of the stagger. Add a fork waypoint only if footage shows workers bypassing the intended junction.

## Staggered worker decisions

13 December 2026 · Trial C · Proposed, pending baseline measurements

**When night falls, a free worker can wait briefly to look for a new patch. A carrier at the garden door should put down its load. A worker caught in a breach should turn back immediately.** Only the first decision belongs on the new schedule.

### Keep the first change narrow

[The current idle check](../../../framework/src/main/java/com/antcolonies/entity/AbstractAntEntity.java#L2475) already spreads work across ticks using entity IDs. After three and four idle checks, [looksForWork](../../../framework/src/main/java/com/antcolonies/entity/AbstractAntEntity.java#L633) lets a worker look at every opportunity. At five, other age roles become available. Preserve the existing idle counter and role rules. Measure how many selection calls occur in each of those states.

Start with new termite clipping and scouting choices only. Leave loose pickup, digging, brood care, hunger, escape, returning loads, repair, ongoing movement and the shared ant defaults unchanged. [TermiteWorkerEntity](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteWorkerEntity.java#L92) already gives urgent goals priority. A local alarm or lost target still interrupts immediately. A subsequent optional search can wait. Keep daytime feeding from inside a gallery eligible under the existing rules.

### One review, one choice

1. Give each visible worker a stable slot from 0 through 19 using its UUID and colony ID. Use server game time. A free worker is due on the first eligible goal check at or after its slot. Being busy never interrupts a trip or earns a backlog.
2. Let clipping and scouting consult one decision. Only the selected goal may claim a target. A failed clipping check must leave scouting available within that review. Preserve occasional exploration even when food is known. Discard an unclaimed choice if its conditions change.
3. Once reviewed, advance to the next future slot. After a long absence skip missed intervals. Spread returning workers across the next window. Restore carried items and existing jobs immediately. Never run this scheduler for each simulated worker in the distant population.
4. Start with the current candidate selection. Replace the random entry checks for these two choices only in the scheduled trial. Keep the ordinary game as the control. Measure a separate variant with three local candidates only after timing alone has been evaluated. Rotate the starting point and test a fourth valid candidate behind three blocked ones.

**Why a due time matters.** In a synthetic check of 20 slots over 400 ticks, a goal polled every fourth tick reached only five slots with an exact tick match. Taking the first eligible check after the deadline gave all 20 slots 19 or 20 reviews each. This demonstrates a scheduling edge case. Actual Minecraft polling and frame times still need measurement. Slot collisions are possible. Log the busiest tick instead of assuming a uniform spread.

### What the player should see

| Test | Expected behavior | Measure |
|---|---|---|
| Dusk after an idle day | Workers leave in small groups while care continues. | Peak reviews per tick, total reviews, time to first cut and deposit. |
| Three workers become idle together | Each gets a chance to work before a change of role. | Reviews during idle seconds three and four, jobs accepted and longest eligible wait. |
| Last carrier meets an alarm just after its slot | Retreat starts on the ordinary danger check. Cargo stays accounted for. | Reaction delay against the current game, safe arrival and actual deposit. |
| One cutter and one nurse remain | The cutter can finish a full trip and the nurse continues feeding. | Missed meals, worker waiting time and time to next surviving brood. |
| Reload at dusk or return after a day away | No burst of overdue searches or duplicated claims. | Reviews and route searches for the first 100 ticks, plus pending loads and claims. |

**Decision rule.** First check whether the original spikes coincide with optional selection. If so, compare identical runs using current timing and a 20-tick schedule. Record both peak and total work. A lower peak can hide more searches overall. If total work rises, compare a longer interval matched to the observed baseline review rate. If useful jobs wait too long, test a shorter interval. Retain the simplest option that improves slow ticks without reducing deposits, care or alarm responsiveness. If selection is already cheap, keep existing timing.

## Evidence for the decision

Record a bounded trace for the marked workers and aggregate counters for everyone else. Include tick, worker, job, patch, actual approach, claim owner, eligibility or rejection reason, path request, search result, cut, return and accepted deposit. Track nurse meals and the longest gap between them. Keep one trip ID through hidden movement.

| Measure | Why it matters |
|---|---|
| Selection calls, candidates inspected, time selecting and time spent maintaining shared lists | Detect work moved from each worker into an equally expensive colony scan. |
| Requests, actual searches, expanded nodes, retries and failures by approach | Separate a cached refusal from a new search. [AntPathFinder](../../../framework/src/main/java/com/antcolonies/nav/AntPathFinder.java#L344) already reports expansions to Perf for its timed route search. Per-trip attribution is proposed. |
| First east eligibility, first cut, first deposit, pieces delivered, nurse feeds and oldest waiting job | Expose a fast but idle colony. Keep zero-delivery runs visible and leave cost per delivery undefined there. |
| Whole-server p95 and p99, worst tick, searches per deposit, searches per 400 ticks with both arms shut | Check ordinary work and the worst blocked case separately. |

**Keep a change** when the paired runs show a repeatable benefit, no duplicated food or claims, no missed essential care, and no burst of failed searches as the crowd grows. If the remaining cost is walking or collision handling, bring the measured trace to the shared navigation review before changing framework behavior. Repeat the relevant termite food, foraging, age, alarm and away tests plus shared ant behavior wherever touched.
