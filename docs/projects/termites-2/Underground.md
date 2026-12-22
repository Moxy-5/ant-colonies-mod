# The underground nest

Termites 2.0 • 12 December 2026 • Proposed layout for a separate test world

[Explore six stages of growth and a blocked passage](Nest-walk.html) · [Floor plan](Nest-plan.png) · [Depth section](Nest-section.png)

![Roof removed from the six gardens, showing the royal room and outer routes](Nest-cutaway.png)

**Give returning carriers a way around the queen.** Keep the existing seven small chambers. Let workers excavate a pair of side passages once the colony has enough food and room to use them. The preferred destination for a returning major is a free bed in a side garden. The direct path to the queen remains available to nurses and the king.

## Growth

The [planned rooms](../../../framework/src/main/java/com/antcolonies/colony/NestPlan.java) and [species profile](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) give us a 3 × 3 royal room and up to six 3 × 3 gardens. The [room count](../../../framework/src/main/java/com/antcolonies/species/SpeciesProfile.java) sets eligibility. Workers still have to excavate each room. The earlier [9 × 8 garden](Fungus-gardens.md) sets the visual style. Here its 22 bed sites fit across six rooms.

| Workers | Eligible space | How it is used in the proposal |
|---|---|---|
| 0 | Royal room | The pair seals the entrance and cares for the first clutch. |
| 1–3 | G1 | Dig this room before the foraging tunnels. Keep two near corners for brood and the far corners for comb. |
| 4–7 | G2 | Start a receiving garden to one side. Keep the door clear. |
| 8–11 | G3 | Open the opposite side. When loaded carriers repeatedly wait behind nurses, start the busier side passage first. |
| 12–15 | G4 | Join the first outer garden to G1 if both rooms are open and safe. |
| 16–19 | G5 | Complete the other side for a second route around the royal room. |
| 20+ | G6 | Keep the rear room for additional comb. Avoid putting the only nursery or food supply beyond its single door. |

Use the corners as preferred placement sites. The central cross in each room stays free of comb for the first test. Check available storage before enforcing this as a permanent limit. Twenty-two sites hold up to 88 layers at four layers each. The current game can use more of the 54 garden floor cells. If the test colony regularly runs out of space, allow additional beds along dead ends before enlarging the nest.

## Route experiment

![A carrier turning west at the junction before reaching the queen](Nest-plan.png)

Take the queen as (0, 0), increasing the second coordinate toward G6. The shaft is at (0, −5). For each side, dig four cells outward from (0, −3), one cell at (±4, −2) and one joining door at (±2, 4). Start from a reachable face. Keep a full cell of soil over each addition, check for water and existing galleries, and skip a link when the terrain is unsuitable. Preserve the original route. A shallow nest needs its own clearance check.

The [study script](Nest-study.cjs) checks sideways movement one square at a time. The original 73 floor cells include the foot of the shaft. The 85-cell version adds 12 excavations. Excluding all nine royal-room cells, the shaft can reach zero of the 22 bed sites in the original layout and all 22 in the proposal. Closing the west approach increases the route to the center of G4 from 13 to 21 steps. The detour crosses G1. Give nurses priority there and prefer an available nearer garden.

Closing the door to G6 isolates that room. Preserve any stranded comb and send a repair worker when safe. Both side routes still depend on the shaft. During a breach, stop traffic through the dangerous section and account for any returning carriers before closing it.

## Depth and construction

![Longitudinal section through the main shaft and central chambers](Nest-section.png)

At normal depth the two shallow foraging tunnels leave the shaft two blocks below the entrance cell. They run eight blocks to either side before the wider gallery network branches. The room floor plan uses the next level down. The [current nest](../../../framework/src/main/java/com/antcolonies/colony/Nest.java) can move up one block in shallow ground. Keep the shaft aligned with the future mound and its 13-block height target. Preserve closed stretches for hidden travel and the rule that a breach reveals travelers.

## Before implementation

The existing room check follows each chamber's prescribed entry path. A new tunnel alone will not make a blocked chamber count as reachable. For termite nests with added links, cache connectivity from actually excavated cells, updating when a door, passage or room changes. Check real clearance and the shaft state. Reuse that result for food, repair and evacuation. Avoid a separate search for each worker each tick.

Keep this optional on new test nests. Retain saved layouts, original entrances and ant behavior. Compare the two layouts with the same population and food supply, including a full-size queen, loaded carriers and guards. Measure blocked time at the queen, feeding delays, successful deliveries, available storage and server tick cost. Repeat with a sealed door, a breached gallery and a reload. The drawings verify grid connectivity only. Collision, navigation and performance still need in-game tests.
