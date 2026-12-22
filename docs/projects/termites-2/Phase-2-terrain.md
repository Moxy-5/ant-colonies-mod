# Phase 2 · Returning across uneven ground

[Index](README.md) · [Saved returns](Phase-2-walk.md) · [Performance plan](Performance.md) · [Cumulative patch and logs](phase2-terrain.zip)

13 December 2026 · Experimental colony version 1 on codex/termite-phase2, based on 63128a5f. No default opt-in or migration.

## How far can the worker go?

The previous trial followed consecutive flat steps only. ReturnWalk now also records which wall a worker would hold. Earlier flat paths have no extra face array and still read as floor steps. The same 32-step limit includes wall transitions. The trial begins on an ordinary floor. A worker already climbing or inside a channel does not start a new saved walk.

On reload the verifier checks the saved moves against the live navigator's movement rules. A flat step still takes eight ticks after grace. For a ramp or wall move, the trial multiplies the planner's movement cost by eight and rounds up per move. This is a provisional timing approximation. It does not run a new path search. The worker reappears on the last stable floor it can reach within budget. If an exposed crossing costs the worker its life, the load drops at a stable floor instead of inside a ramp.

Seven trials cover ascent and descent on a two-block wall, ascent and descent on a ramp, a reversed ramp, a missing wall hold and insufficient time to finish the climb. Each uses an actual navigation plan with a supplied item, an in-memory body and colony reload, and a shortened grace. Each checks the exact landing cell, original carrier, headcount and zero store credit. These fixtures stop before deposit. The [flat replay](Phase-2-walk.md) separately used real chunk unloading and a restart.

## Cost of checking a group

The test starts with 200 workers and 50 soldiers, a nearby observer, normal swaps and the normal shared cap. At tick 600 it copies the active workers without spawning extra entities. Each copy receives a supplied item and one of three conditions. The timed operation is resumeReturn alone, with route planning, NBT loading and assertions outside the timer. The cases rotate order. Each has ten warmups and 40 measured batches. The reported p95 uses the nearest rank.

Both servers had 42 active workers and eight active soldiers. Another 158 workers were inside. Times below are milliseconds per batch of 42 workers.

| Case | First median | First p95 | Repeat median | Repeat p95 |
| --- | ---: | ---: | ---: | ---: |
| No saved path | 0.004 | 0.008 | 0.003 | 0.005 |
| Flat | 0.255 | 0.318 | 0.220 | 0.279 |
| Wall | 0.900 | 1.132 | 0.759 | 0.941 |

The first sample preceded the risk drop placement adjustment. The second used the final code. Neither sample included danger. The build passed with 384 unit tests passing and three skipped. All 24 targeted GameTests passed, including the seven new terrain cases. The cost fixture passed separately on both servers.

These are quiet, repeated checks on the same terrain. They do not estimate whole-server tick time, the cost of an active raid, or concurrent world loading. The wall route covers six horizontal blocks with a two-block rise. No user performance target is inferred from these observations.

## Still open

Check a real terrain unload and restart during a climb, exposure on uneven routes and a hidden gallery breach. The new verifier does not simulate travel around wall corners, across ceilings, through channels or during falls. The colony remains isolated from the playable checkout.

## Reproduce

Apply phase2.patch once in a clean disposable checkout of 63128a5f. The patch includes the previous trial changes. Use fresh output folders for repeats.

```powershell
$env:ANTCOLONIES_TESTS='=trialEmptyFinderSurvivesRepeatedSwaps,=trialDeadFinderLeavesNoReport,=trialCapturedFinderLeavesNoReport,=trialFinderForgetsDepletedSource,=aCrewWorksWhileNobodyIsNearAndMoreComeOutWhenAPlayerIs,=aWorkerFindsAHayBaleAndTheForagersGoForItRatherThanTheGrass,trialwalk,trialterrain,=termitesWalkUpAndDownRampsWithoutClimbing,=termitesClimbASpireHuggingItAndGoRoundIt,=aBigTermiteColonyShowsNoMoreThanTheCap,=termiteNumbersAreLostOutOfSightOnlyWhereAHostileReallyIs,=trialHiddenCarrierKeepsGrassUntilReturning,=trialFinderKeepsGrassUntilReturning,=aTermiteColonyAwayFoldsItsFrozenInsectsIntoTheNumbersAndPutsThingsBackOnReturn'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/trips11 runGameTestShard1
$env:ANTCOLONIES_TESTS='=stressTermiteReturnCost'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/trips12 runGameTestShard1
```
