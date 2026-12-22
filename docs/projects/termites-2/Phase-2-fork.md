# Phase 2 · The blocked fork

[Index](README.md) · [Worker performance proposal](Worker-performance.md) · [One trip](One-trip.md) · [Cumulative patch and logs](phase2-fork.zip)

13 December 2026 · Isolated version 1 trials on codex/termite-phase2, based on 63128a5f. This round adds tests and a read-only claim check. Foraging rules are unchanged.

## What delays the second worker

With the back of the fork open, the clipping goal planned a detour through the other arm. Closing the front and back of one arm instead produced a failed search. Its claim was released. The other worker could still plan a route to the known, uncut tuft, but the food selector excluded it through tick 399 in both directions. Selection returned at tick 400. That delay is shared by the colony even if the failed approach reopens at tick 80.

The second closure experiment sealed both arms and gave the opposite worker the first retry at tick 400. That failed too. Restoring its path at tick 480 did not restore selection until tick 800. The test calls the clipping goal for those two attempts and probes selection every tick. These are controlled failures, not measurements of autonomous search volume under crowding.

## Test conditions

The arena uses a single four-piece dry tuft, six registered workers, a hungry nymph and one existing comb layer with nodules for nursing. The two starting paths are checked for equal length. The colony knows the plant, the clock stays at midnight, rain is off and gallery rotation is disabled to isolate surface selection. The tester pauses other workers, closes the first door after the clipping goal claims the plant, calls its first search and stops the goal. The connected scenario releases that worker again. The live scenario releases the opposite forager immediately after failure. The other scenarios wait for the controlled eligibility check. Workers choose their own tasks and walk normally once released.

In fork6 a worker walked outside the loop, climbed onto the roof and cut the tuft from above. A persistent leaf block over the tuft now prevents that shortcut while letting the plant scanner see it. Logs contain the planned paths and actual cell changes. Delivery requires a crossing of the open arm before pickup, one cut, an empty carrier, a net gain of one stored unit and no pending credit. The final checks also require the nurse to run its feeding goal and the nymph to receive food.

## Results

All six fork cases passed in fork7. With explicit claim and nurse-goal checks, fork8 passed all 22 targeted GameTests. The table reports fork8 ticks after the initial closure and nymph meals observed by completion.

| Scenario | Shared exclusion in ticks | Completion tick | Meals |
| --- | ---: | ---: | ---: |
| Connected west detour | 0 | 612 | 1 |
| West isolated | 400 | 944 | 2 |
| East isolated | 400 | 1455 | 2 |
| West reopened at 80 | 400 | 935 | 2 |
| Opposite forager active immediately | 400 | 1276 | 1 |
| Both closed then east reopened | 800 | 1288 | 3 |

Times include wandering, selection, clipping and delivery. They are individual observations, not performance estimates. The two-tick release in the connected case is test scheduling. The plant stayed selectable immediately.

## Remaining comparisons

The shared wait now has a measured cost in this controlled geometry. A proposed local alternative still needs reliable evidence of the approach. No change to the shared wait, harvest rest or claims is implied. A single remaining piece, local alarm, active hole rotation and crowded retries remain untested here.

## Replay

Extract the archive into build/fork-input in a disposable checkout at 63128a5f, apply the cumulative phase2.patch once and use a fresh output name.

```powershell
$env:ANTCOLONIES_TESTS='trialfork,trialterrain,trialwalk,=trialTwoBreachesLeaveTheThirdTunnelClosed'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/fork8 runGameTestShard1
```
