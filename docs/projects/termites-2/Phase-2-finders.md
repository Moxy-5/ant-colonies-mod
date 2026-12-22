# Phase 2 · Empty-handed finders

[Index](README.md) · [Distance checkpoint](Phase-2-distance.md) · [Worker design](Worker-intelligence.md) · [Cumulative patch and logs](phase2-finders.zip) · 13 December 2026

## What changed

The first run exposed a stale private discovery. Even beside a removed hay block, the worker kept its record and could never join the simulated population. In the version 1 trial, a worker now checks nearby remembered plants against loaded blocks. A vanished source is forgotten when the finder can observe the spot. A cached plant list cannot immediately restore that discovery. An unloaded spot or a worker out of detection range gives no evidence of depletion.

## What passed

Four separate fixtures used six workers, one empty-handed finder and a crew target of zero with no viewers. The ordinary population update converted the other five. On each of three cycles the test saved the finder separately, removed its body, reloaded colony NBT, forced absence with a 20-tick grace and restored the same worker. Each snapshot contained one private row with the original UUID and one location. No report was public during the interruptions.

| Final event | Result after another save and load |
| --- | --- |
| Finder placed in a finished room | Hay known, six workers in the population |
| Death outside | No report, five workers |
| Paralysis and capture outside | No report, five workers |
| Hay removed | The worker remembered it eight blocks away, then forgot it back beside the empty spot. No report, six workers |

All four ended with no pending discovery, no extra body and zero stored or pending food. The first run failed only depletion. The revised run passed all nine selected GameTests, including existing discovery, crew and away controls and both cargo trials. The build passed with 164 framework and 220 Savanna unit tests passing and three skipped.

## Scope

These tests inject the final event and use a paused finder. Capture invokes the existing carried-off handler directly. They do not test a live raid, autonomous routing to an entrance, real restarts of an empty finder or long-term save size. The crew override exercises conversion pressure. Normal crew and cap remain unchanged. [Distant travel time and risk](Rollout.md) remain open. No migration or default opt-in.

## Replay

Use a clean disposable checkout of 63128a5f. Apply verified.patch once with git apply. It includes the earlier Phase 1 and Phase 2 code and runners. The failed run is trips3.log and the revised run is trips4.log. Use a fresh output folder for repeats.

```powershell
$env:ANTCOLONIES_TESTS='=trialEmptyFinderSurvivesRepeatedSwaps,=trialDeadFinderLeavesNoReport,=trialCapturedFinderLeavesNoReport,=trialFinderForgetsDepletedSource,=aCrewWorksWhileNobodyIsNearAndMoreComeOutWhenAPlayerIs,=aWorkerFindsAHayBaleAndTheForagersGoForItRatherThanTheGrass,=trialHiddenCarrierKeepsGrassUntilReturning,=trialFinderKeepsGrassUntilReturning,=aTermiteColonyAwayFoldsItsFrozenInsectsIntoTheNumbersAndPutsThingsBackOnReturn'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/trips4 runGameTestShard1
```
