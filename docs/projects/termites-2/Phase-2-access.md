# Phase 2 · Remembering a failed approach

[Index](README.md) · [Original fork](Phase-2-fork.md) · [Worker performance proposal](Worker-performance.md) · [Patch and logs](phase2-access.zip)

13 December 2026 · Isolated version 1 trial on codex/termite-phase2 at 63128a5f. The size limit and repair signal below are experimental choices. The playable colony keeps its existing behavior.

## How the trial decides

After a real failure the clipping goal gives FoodStore the worker's current position, the plant and whether feeding was from inside. The trial separates that failure from the ordinary harvest cooldown. For a single-claim source it examines up to 16 connected air cells at the failed position. If full blocks surround the entire space away from the plant, workers in those cells share the 400-tick wait. A worker beyond those walls may select the same plant. The test starts workers inside the arms, so there is no known last exit. This uses direct evidence of separation and never guesses a nearest entrance.

The first selection from the affected cells after a wall becomes air can try again. This is permission to check a route. It does not guarantee passage. Another failed search can renew the wait. The ordinary single claim serializes competing probes. An individual clipping goal keeps its own avoidance even when the shared restriction has lifted. A successful cut still imposes normal plant rest.

For larger spaces, missing land, partial blocks or plants allowing multiple simultaneous claims, a failure stays shared for that plant and feeding mode. The fallback counter is transient, as is the failure memory. Indoor and outdoor failures are separate. No path is copied between workers. No extra path search runs to classify an approach.

## Checks

All 30 selected GameTests passed in access2, including 11 fork scenarios. The build passed with 384 unit tests passing and three skipped. The fork uses the same dry midnight setup as before with gallery rotation disabled. Every fork case required a delivery of one piece, a nursing goal and a fed nymph. The figures below are individual runs, not averages.

| Case | Selection outcome | Completion tick |
| --- | --- | ---: |
| West isolated | East immediately eligible | 551 |
| East isolated | West immediately eligible | 538 |
| Opposite worker active immediately | No shared exclusion | 536 |
| Connected | Original detour still works | 616 |
| West repaired | West eligible at 80 | 594 |
| Both fail | East eligible at 240 after repair, west still blocked | 732 |
| No repair | Failed side eligible at 400 | 894 |
| Partial slab boundary | One shared fallback, eligible at 400 | 929 |
| Version 0 | Original shared wait until 400 | 938 |
| Same worker moved to other arm | Selector accepts the arm, original errand still avoids it, other worker delivers | 501 |
| Last piece | One pickup exhausted the tuft | 510 |

The two-tick release in the mirrored cases is fixture scheduling. The test asserts eligibility before releasing AI. The last-piece case also injects an indoor failure with simulated unavailable land and verifies that the outdoor selector remains usable. The retry test holds a claim during a second selection to check exclusion. These checks do not measure autonomous retry rates under load.

## Limits

This handles small sealed passages. It does not identify distinct outdoor routes from recorded junctions, solve crowding or change the worker's personal avoidance. The cutoff bounds the cells visited per observation. Wall checks still cost time when a worker in the affected area asks again. A mature-colony comparison with active galleries, local alarms and measured search volume is still needed before rollout.

## Replay

Extract the archive into build/access-input in a disposable checkout at 63128a5f and apply its cumulative phase2.patch once. Use a fresh output name.

```powershell
$env:ANTCOLONIES_TESTS='trialfork,trialterrain,trialwalk,=trialTwoBreachesLeaveTheThirdTunnelClosed,=trialFinderKeepsGrassUntilReturning,=trialHiddenCarrierKeepsGrassUntilReturning,=aWorkerFindsAHayBaleAndTheForagersGoForItRatherThanTheGrass'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/access2 runGameTestShard1
.\gradlew.bat --offline --console=plain build
```
