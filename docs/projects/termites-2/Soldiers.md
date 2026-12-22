# Soldiers and defense

Termites 2.0 • Design proposal • 12 December 2026

[Play the gallery storyboard](Soldier-watch.html) · [Explore the Cathedral channels](Inside-cathedral.html) · [Inspect the rooms below](Nest-walk.html)

![Western gallery sealed while workers continue in the east](Soldier-watch.png)

**Follow the last carrier home.** The most telling moment in a raid is when the food stops moving in one gallery, the carrier squeezes past the responding soldiers, and a worker plugs the passage behind them. Inside the garden, a nurse still has a hungry larva to feed.

## One colony, two soldier forms

| | Minor soldier | Major soldier |
|---|---|---|
| Recognizable shape | Amber head, compact body, quick turns | Broad russet head, heavier step and slower turn |
| Quiet behavior | Short walks near active exits and feeding trails. Turns outward, pauses to groom, comes in after the carriers | Stays near the royal approach, occupied garden doors and shaft junction. Leaves a passing space for a nurse |
| Local alarm | Briefly drums and turns toward the disturbance. Holds a reachable place without piling onto a nestmate | Moves to an accessible opening when called. A major already attending a separate incident keeps its own assignment |
| Afterward | Waits near the sealed passage, returns when it opens, then resumes escort work | Checks the nearest open route and returns to an occupied room. Yields to a feeding nurse when safe |

The [review of termite sociality](https://www.iee.unibe.ch/e54478/e384613/e639025/e777381/files797925/Korb2_eng.pdf#page=6) describes the escort and nest roles in M. bellicosus. [Drumming experiments in M. natalensis](https://pubmed.ncbi.nlm.nih.gov/23926309/) document relay behavior, worker retreat and soldier movement toward a disturbance. Exact positions, colors, timing, feeding costs and responses below are game choices.

### Where the approved architecture matters

Both soldier forms use ordinary open passages. The [current soldier](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteSoldierEntity.java) cannot enter the narrow channels carved inside solid mound blocks. Keep that distinction. If a high buttress breaks, a minor worker repairs it through a channel. A soldier can respond at the nearest reachable open passage. Never send a soldier into a solid wall or leave it repeatedly trying to climb a worker-only spire.

In the [lower nest](Underground.md), keep the crossing between the royal room and G1 clear for egg and feeding trips. Let unloaded carriers use the available side route. Reserve a spot beside the doorway when possible. When access to G6 is cut, its occupants remain there until the route is restored. Use the original single path for nests without side passages.

## First behavior sequence

1. **Forage.** Keep existing patrols. Place minor soldiers where workers are actually traveling. A quiet room needs very little movement. A hungry soldier that a nurse approaches holds still long enough to receive its meal.
2. **Drum.** Keep a brief response to a physical disturbance distinct from a real breach. A footstep can cause a pause and antenna lift. A nearby soldier braces, taps its head and lifts again. Use a short dry sound and visible motion at the source. Keep unrelated workers working when safe.
3. **Retreat.** A worker with a fragment remains its owner through an interruption. A worker can reach shelter, get blocked, become incapacitated, or be released because the incident ended. Track each result separately. Stop assigning new outbound work to the affected route.
4. **Seal.** Prefer a minor worker already on the nest side. Reserve one work face. If she cannot reach it, release the claim and try a reachable helper. Require an actual worker at the site and clear space before the plug appears. Never place soil through an insect. A stranded worker remains outside in the colony record. Keep the existing possibility that soldiers are shut out.
5. **Wait.** Keep outside survivors on the correct side after saving or leaving the area. Repeated disturbance renews only the affected incident. Maintain care and food processing in safe rooms. If another gallery breaks, preserve both records.
6. **Reopen.** Keep the current quiet interval and foraging window for a first trial. Check the route again before reopening. Workers remove the seal, survivors return and occupied places are released. A carried fragment counts exactly once at a real handoff. A lost worker remains a loss.

## Population and Minecraft cost

- Preserve the mature target of **200 workers and 50 soldiers**. Start with 38 minors and 12 majors. Calculate one total first. The current profile still requests 20 soldiers at 200 workers. Do not raise the rate globally during founding. Use [the nursery decisions](Nursery.md) and count committed young once toward replacement demand. Presoldiers cannot take posts.
- Keep the current 50-body setting for the first test. [Soldiers.wantReal](../../../savanna/src/main/java/com/antcolonies/savanna/colony/Soldiers.java) budgets a quarter of that for soldiers, giving up to 12 requested bodies, typically nine minors and three majors when both have enough work. The remaining colony members continue in the simulation. Those 12 are part of the 50 soldiers.
- Reuse [Alarm](../../../savanna/src/main/java/com/antcolonies/savanna/colony/Alarm.java), existing patrols and finite places. Reconsider a place on arrival, sustained failure or a meaningful local change. Avoid new scans by every insect each tick. Keep the animation a short client action. Preserve travel time through transitions to and from population counts.
- Each soldier currently asks for one meal per game day. Fifty soldiers imply up to 50 routine meals a day at that interval, 30 above the current mature target. Compare actual nurse trips, nodule consumption, missed meals and brood survival before changing the diet. Keep the current hunger slowdown in the baseline.

## Implementation order and checks

**Start with the retreat outcome.** [RetreatGoal.stop](../../../savanna/src/main/java/com/antcolonies/savanna/entity/goal/RetreatGoal.java) calls the same cleanup on interruption as on arrival. [RaidDefence.retreated](../../../savanna/src/main/java/com/antcolonies/savanna/colony/RaidDefence.java) removes a non-plugging worker from multiple retreat lists. A seal can also progress after a timeout without a confirmed worker behind it. These are source findings. Reproduce them in a named test before changing behavior.

| Scene | Required observation |
|---|---|
| Ordinary night and covered daytime feeding | Both soldier forms can receive meals. The last minor returns after the last successful carrier. |
| Footsteps, then quiet | The local response ends without a new plug, permanent post or cancelled royal meal. |
| Marked carrier stopped on the way home | Arrival requires physical clearance. A timeout cannot count as arrival. No duplicate food on reload. |
| Two separate incidents | Closing or reopening one leaves the other intact. Releasing a worker from one incident does not cancel a valid second task. |
| Worker lost while sealing | Another worker must reach the site. If none can, record an open breach. |
| Damaged Cathedral tip | A worker can repair from below. Soldiers stay on usable routes. Failed paths do not repeat every tick. |
| Mature nest, then return from absence | Reconcile both soldier ranks, meals, brood, lost workers and cargo. Compare server tick times and path attempts at the same population. |

Start with the relevant cases in TermiteSoldierTests, TermiteAlarmTests and TermiteRaidDefenceTests. Expand to TermiteAwayTests and TermiteRepairTests as those systems change. Leave Matabele raid size, frequency and combat values unchanged until the outcomes are trustworthy. The storyboard illustrates design intentions and has no live game simulation.
