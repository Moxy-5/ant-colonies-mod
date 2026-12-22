# Bringing Termites 2.0 into the world

[Project index](README.md) · 13 December 2026 · Deferred by the owner. The sequence below is Astra's proposal for the first world trials.

**Start with one walk from the river into the drylands.** Pick a seed where the walk crosses woodland edge, open grass and thorn country. Mark a living mound, a weathered mound and a stretch of empty ground. Return along the same route after rain, a raid and time away. Ask whether the colony can feed itself here and whether its neighbors can still find it.

Leave natural spawns, old worlds and shared terrain alone during isolated development. Resume this plan when the landscape is approved and the colony is ready for a real-world trial. Recheck the current terrain branch and coordinate with the landscape developer then.

## 1. Record the world before adding the new colony

Use a fresh test world and keep an untouched copy. Record build, terrain settings, seed, coordinates, season, weather, camera route and simulation distance. Pick one ordinary walk and two difficult sites, such as shallow soil over rock and a slope beside water. Include an unsuitable site where a mound should be rejected. Keep empty stretches in the sample.

Map the existing candidate sites, accepted sites, actual living colonies, dead mounds and occupied Matabele nests separately. Record rejection reasons and nearby food in its current growth state. Compare repeated generation in different travel directions. Count a queued site separately until its colony exists.

**Code checkpoint.** [MoundPlaces](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/MoundPlaces.java) handles spacing, terrain suitability and relationships between dead and living sites. [TermiteMoundStructure](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/TermiteMoundStructure.java) uses 32 distribution stages. [NewLandMounds](../../../savanna/src/main/java/com/antcolonies/savanna/colony/NewLandMounds.java) establishes the population and builds the nest. Preserve these separate responsibilities. On 13 December the playable drylands-ground tree at 63128a5f already used Turf.is for vegetation on old mounds. Check the live version before changing that path.

## 2. Change one site at a time

| Trial | What stays fixed | What to watch |
|---|---|---|
| Place the approved Cathedral at a marked site in a disposable copy | Same terrain and neighboring sites | Check the tip against the 13-block cap, downhill exposure, buttress support, aligned shaft, dry chambers, repair access and unobstructed entrances. Compare a young mound and a mature one. |
| Let a founding pair start on the same ground in a separate copy | Same local plants, clock and weather | Follow the [first five](First-workers.md) to the first genuine deposit, meal and next adult. Count available dry pieces, reachable pieces and harvested pieces separately. Record failures without supplying free food. |
| Establish a mature colony directly | Existing site selection and raid rules | Verify both worker forms and soldier ranks, plausible ages, working gardens, protected brood and queen clearance. At maturity check 200 workers and 50 soldiers with the ordinary shared body setting. Keep initial stores separate from local harvest. |
| Age a dead mound and test Matabele occupation | Same nearby living sites | Preserve the entrance and usable interior as the exterior wears down. Follow a scout to actual feeding activity. Check prey delivered, survivors returning and the next garden deposit after a breach. |

A naturally generated mature nest bypasses founding. Passing either route leaves the other to verify. For a failed site, record whether the cause was terrain, food state, route choice, garden capacity or initial population before changing density.

## 3. Try natural generation in new test chunks

Keep the current candidate distribution for the first comparison. Map the existing maturity scale to the new shape separately from worker count and room eligibility. Check small, intermediate and full stages. A different silhouette should not silently change how many colonies are mature or how far apart they appear.

- Compare candidate and completed sites on identical seeds. Check neighboring chunks generated in reverse order, a structure spanning a boundary and a shutdown while placement is queued. Expect one colony identity per completed living site and no duplicated royals.
- Repeat the [performance walk](Performance.md) first through new chunks, then through the same loaded terrain. Separate generation time, placement delays, ordinary ticks, rendering and recovery after absence. Repeat with several active colonies and two viewers.
- Follow one dry-to-wet transition and the return to dry conditions. Verify reachable food, changing exits, garden recovery and a local [Matabele raid](Matabele.md). Keep current raid balance. Test natural flights separately when that milestone exists.
- Start from [TermiteNewLandTests](../../../savanna/src/main/java/com/antcolonies/savanna/gametest/TermiteNewLandTests.java) and [MatabeleNewLandTests](../../../savanna/src/main/java/com/antcolonies/savanna/gametest/MatabeleNewLandTests.java). Recheck the current testing guide and run only affected cases.

## 4. Keep existing worlds separate

Proposed first policy for evaluation on copies only. Preserve old layouts and colony identities. Try new layouts only at newly selected sites. Record which layout each site uses, including pending placements. Inspect a border between old and new chunks for overlapping footprints, orphaned gardens, changed entrances and duplicate nests. Reload during a delivery and after a raid. Compare royal history, brood, cargo, population by form, comb and seals before and after.

If the comparison fails, stop the trial and restore the untouched copy. Turning off new generation cannot undo blocks or colony records already written. Existing-world migration remains an owner decision.

## Bring back for review

Show the same walk before and after, one cutaway on the difficult slope, a map of accepted and rejected sites, and a short record of food, population, raid recovery and the worst timing spikes. Include one failure if observed. Decide placement frequency, habitat preferences and migration separately after seeing those results. Wildlife distribution, large kopjes and new animal interactions remain outside this plan.
