# Matabele interactions | The last carrier

[Termites 2.0](README.md) · Approved by the owner on 12 December 2026 · Implementation pending

**Approved scope.** Keep the existing raid system and exposure rules. Refine soldier roles, physical retreat and sealing, reload continuity, compatibility with the new nest and recovery after raids. Keep raid balance unchanged during initial implementation.

**Watch the same raid from both sides.** A scout finds a line of termites working under a mud cover. By the time she returns with the column, one worker is carrying the last piece of grass toward home. Can the ants get a meal and can the termites save the route?

## Keep what works

- Keep the owner's [mound clue](../../DESIGN.md) idea. A living Cathedral draws a scout to search the surrounding ground. An abandoned one may eventually house Matabele. Keep these distinct from a confirmed food source.
- Keep [the raid sequence](../../plans/raid-rewrite.md) in [Raid.java](../../../savanna/src/main/java/com/antcolonies/savanna/colony/Raid.java), including the checks before muster and at the halt, deadlines, return trail, rescue and prey delivery. Keep the [two soldier roles and retreat rules](Soldiers.md). Start with current raid frequency, recruitment, damage and seal timing.
- [Field research on scout decisions](https://www.sciencedirect.com/science/article/abs/pii/S0003347217301859) connects raid size with termite abundance at the feeding site. [Rescue observations](https://pubmed.ncbi.nlm.nih.gov/28439543/) support bringing injured nestmates home. The precise limits below are game proposals.

## One raid in play

| Moment | Matabele | Termites |
| --- | --- | --- |
| Discovery | A major scout checks a mud-covered branch, a trail or a feeding opening. Only actual local activity justifies recruiting. | A passing scout may cause a nearby escort to turn or pause. Distant workers keep feeding the garden. |
| Return | The scout leads the column back. Recheck activity at the halt. If the site has emptied, return home. | The workers may have finished the food or moved to another patch while the scout was away. |
| Breach | Majors open the mud cover. Minors enter the exposed feeding space. Only termites present there can be caught. | A minor soldier drums. Stop new trips on this route. Carriers turn home. A major can respond from a reachable junction without blocking nursery traffic. |
| Closing the passage | Fight at reachable feeding ways and exposed mouths. Recheck shelter as workers move. An accessible soft plug may be reopened under the existing rules. | Keep the existing seal logic for the baseline. Test a real worker placing the plug separately. A late escort can be stranded. Never move a straggler through the plug. |
| Regroup | Collect actual prey, help injured nestmates and return. A carried termite becomes food only on delivery. | Sheltered carriers still owe a real deposit. Track stranded, captured and returning individuals separately. Keep unaffected routes active. |
| Recovery | A remembered patch needs fresh evidence before another raid. | Recheck at the existing quiet interval and foraging window. Reopen, recover survivors, repair cover and follow the first successful delivery. |

## How far can they go?

**Option B, bounded by the current game.** Keep fighting in feeding galleries, runways and exposed mouths. Drop the proposed chase to a junction. The existing boundary follows exposure, which can change as passages open or close. No new chase stage, tunnel mapping or room targeting. [Kronauer Lab field photographs](https://www.rockefeller.edu/research/kronauer-laboratory/160993-our-ants/) show small workers entering galleries and larger workers carrying prey. The two-step rule is a game choice. I found no basis here for a routine march to the royal chamber.

## Source check in the playable workspace

Reviewed 12 December 2026 on `claude/drylands-plants` at `d78f0410`. The relevant raid and combat files matched the Astra branch. These are source observations. The new Cathedral layout still needs its own test.

| Existing behavior | Consequence for Termites 2.0 |
| --- | --- |
| [Nest.isFeedingWay](../../../framework/src/main/java/com/antcolonies/colony/Nest.java) recognizes food galleries and runways. [AbstractAntEntity.shelteredAt](../../../framework/src/main/java/com/antcolonies/entity/AbstractAntEntity.java) protects ordinary interior workers beyond two open steps and protects structure cells outside feeding ways. [FightGoal.usable](../../../framework/src/main/java/com/antcolonies/entity/goal/FightGoal.java) rejects sheltered targets. Soldiers holding alarm positions have an exception. | Check that new room and side-passage cells are classified correctly. Never label a whole route as a feeding way just to let an ant enter it. Two steps measures exposure of a target, not the distance a raider can walk. |
| [Raid](../../../savanna/src/main/java/com/antcolonies/savanna/colony/Raid.java) checks living entities and feeding records. It can bring simulated feeders into play. Its attack leash measures horizontal distance. [RaidReach](../../../savanna/src/main/java/com/antcolonies/savanna/colony/RaidReach.java) checks reachable space at the halt. | A horizontal leash cannot protect a room directly below a breach. Test vertically stacked rooms. Preserve the population accounting when a feeder becomes visible. Do not deduct the same loss again in the away simulation. |
| [MatabeleEntity](../../../savanna/src/main/java/com/antcolonies/savanna/entity/MatabeleEntity.java) restricts which covers a major can bite and where it can stand. [RaidDefence.planSeal](../../../savanna/src/main/java/com/antcolonies/savanna/colony/RaidDefence.java) picks a nearby tunnel cell and steps back along its stored path. A break too close to the nest can have no plug location. | Test two adjacent paths and a break near the nest. A missing seal does not remove shelter. Check whether a major can reach a soft plug before treating the route as permanently closed. |
| [RetreatGoal.stop](../../../savanna/src/main/java/com/antcolonies/savanna/entity/goal/RetreatGoal.java) calls retreated on interruption too. This can remove a non-plugger from retreat assignments. The method does not itself deposit food. | First test a worker blocked on the wrong side. Require actual arrival before crediting safety or a food handoff. Check cancellation separately from loss. |
| RaidDefence.trySeal checks for an occupied cell but can place soil without a present worker or after waiting for a distant worker. Only completed seals persist. Active retreats and outside assignments are transient. | Treat physical worker placement and reload continuity in [Soldiers](Soldiers.md) as separate proposed changes. Test each independently. Avoid saving an entire combat scene just to restore one assignment. |

**Build order.** First run the existing defense tests. Next test the new geometry with unchanged raid logic, including two and three steps from an opening, a worker moving into shelter, and an adjacent protected room. Then test interrupted retreat, followed by missing plugger and reload cases one at a time. Keep scouting, recruitment, raid stages, navigation and balance unchanged while isolating these outcomes.

## Baseline and follow-up tests

**12 December 2026 baseline.** All seven [TermiteRaidDefenceTests](../../../savanna/src/main/java/com/antcolonies/savanna/gametest/TermiteRaidDefenceTests.java) passed on six GameTest servers in 1 minute 41 seconds in the playable workspace. The opening test kept a breach clear and placed two stationary workers. The minor stung the worker one cell inside at tick 1464 while the worker four cells inside remained sheltered. This does not verify a moving carrier, a contested plug or the new layout. The daytime raid measures outcomes without requiring a particular balance.

**Proposed follow-up scenes**

1. Run the same two-route colony with an early plug, a delayed plug and an empty feeding site. Follow a marked carrier and a marked raider. Record actual contacts, escapes, captures, ant injuries, rescues, prey delivered and time until grass reaches the garden again.
2. Interrupt the last carrier before the seal, then reload. Check [the retreat issue](Soldiers.md) first. A stopped movement goal cannot count as a safe return. No duplicate insects, meals or grass. Compare the same incident while away.
3. Keep a second feeding route active and a nurse at work. Check that the alarm stays local. Repeat with a single food route to see how the interruption affects the next brood.
4. Over repeated raids, compare ant food gained and injuries with termite losses and garden recovery. Only then reconsider balance. A successful raid can feed the ants while the termite colony survives.
