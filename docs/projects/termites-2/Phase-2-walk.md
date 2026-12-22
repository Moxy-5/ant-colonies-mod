# Phase 2 · Time and danger on a saved return

[Index](README.md) · [Previous distance control](Phase-2-distance.md) · [Finder tests](Phase-2-finders.md) · [Cumulative patch, run logs and worlds](phase2-walk.zip)

13 December 2026 · Isolated implementation on codex/termite-phase2, based on 63128a5f. These trial settings are provisional. Unversioned colonies retain the original behavior.

## What changes for a worker

When a version 1 worker has a private find or cargo, it can save up to 32 consecutive flat floor steps from its current navigation plan. A food delivery qualifies even when its underground bed is farther from the nest center than the carrier. Other walks must end closer to home. Fleeing, retreating and paused workers do not start a new saved walk.

When the original frozen body ticks again, the trial allows one whole step per eight game ticks beyond the ordinary 1,200-tick grace period. This uses the existing FieldLife pace. It checks each step in order and stops before an unavailable chunk, a wall or a missing floor. It never grants a deposit or publishes a discovery for elapsed time. The ordinary worker resumes from the last verified position.

An exposed crossing uses the highest existing DangerMap loss chance along the traversed segment. Only outside cells at or above nest height qualify. The first positive exposure gets one draw per unfinished return. A surviving worker saves the outcome so another unload cannot repeat the draw. On loss the same worker dies at the risk location, drops the item and loses its private discovery. No worker is removed from the simulated population for that death.

## What the checks cover

- The six-step fixture spent 1,226 ticks away. It advanced three steps. A wall added on step two stopped it after one. A remembered threat alone had zero effect on loaded terrain.
- A nearby husk and six sightings reached the profile's 0.5 cap. Controlled random seeds exercised both outcomes. A loss left five of six workers, exactly one dropped forage item, no private report and no credit. The survivor crossed another dangerous stretch after a second save and reload with a shorter grace and a draw that would otherwise have killed it.
- The original Phase 0 cut was replayed with the worker's own delivery goal active. The runner removed real chunk tickets, waited through grace and measured the worker before allowing a deposit. A separate server reopened the completed delivery.

The final walk3 run unloaded at tick 4, remained uncredited at 1,254 and reappeared five blocks along its route at 1,276. It deposited at 1,445 and remained stable for 200 ticks. The afterWalk3 server read one food unit, one layer, one cut and four workers at world time 2,338. No replay in 200 more ticks.

The build passed with 384 unit tests passing and three skipped. The final trips8 run passed 14 selected GameTests. Earlier trips5 and trips6 exposed that the fixture started off the test floor. The earlier walk1 completed the walk without unloading because the deep garden failed the initial distance heuristic. The corrected fixture extends the floor and the delivery goal now qualifies independently of depth. The archive includes these earlier logs and the intermediate trips7 and walk2 passes.

## Limits

This is a bounded catch-up on reload. It uses terrain and danger evidence available on return and cannot reconstruct earlier changes during absence. It does not move through climbs, diagonal moves, channels or blocked terrain. Reaching a route limit leaves the remaining work for the live worker. Hidden gallery travel retains its separate timing. The tests do not establish balance, long-term survival or performance at population scale.

## Replay

Apply phase2.patch to a clean disposable checkout of 63128a5f. It includes the preceding trial changes. Extract the archive to build/walk-input and use fresh names for repeat runs.

```powershell
$env:ANTCOLONIES_TESTS='=trialEmptyFinderSurvivesRepeatedSwaps,=trialDeadFinderLeavesNoReport,=trialCapturedFinderLeavesNoReport,=trialFinderForgetsDepletedSource,=aCrewWorksWhileNobodyIsNearAndMoreComeOutWhenAPlayerIs,=aWorkerFindsAHayBaleAndTheForagersGoForItRatherThanTheGrass,trialwalk,=termiteNumbersAreLostOutOfSightOnlyWhereAHostileReallyIs,=trialHiddenCarrierKeepsGrassUntilReturning,=trialFinderKeepsGrassUntilReturning,=aTermiteColonyAwayFoldsItsFrozenInsectsIntoTheNumbersAndPutsThingsBackOnReturn'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/trips8 runGameTestShard1
./tools/termite-phase2.ps1 walk walk3 build/walk-input/cut
./tools/termite-phase2.ps1 verify afterWalk3 build/journey/walk3/1/checkpoint
```
