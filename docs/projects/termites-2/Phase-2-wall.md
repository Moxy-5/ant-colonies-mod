# Phase 2 · Restart on a wall and two simultaneous breaches

[Index](README.md) · [Earlier interruption tests](Phase-2-interruptions.md) · [Cumulative patch, logs and copied saves](phase2-wall.zip)

13 December 2026 · Isolated trial on codex/termite-phase2 at 63128a5f. Only the test scenarios and their runner changed in this round.

## Holding the wall

The earlier descent unloaded on top of a temporary platform. This run waited until the original carrier was off the ground, facing the south wall partway down, with no saved floor walk. At test tick 40 the runner released the chunk tickets. The home and carrier unloaded by tick 42. The carrier was still frozen without food credit at tick 1,292. The server checkpoint was taken at world time 1,983.

A fresh server saw the same worker in the same block at test tick 16, clear of collisions and carrying the cut. It delivered 275 ticks later. A third server opened the save at world time 2,532 and observed one cut, four workers, an empty carrier, one stored unit and one layer for another 200 ticks.

This checks recovery and delivery after releasing tickets during a real descent. The assertion allows two blocks of motion around the release point. It does not require the same pose or prove that the worker held its grip throughout reloading.

## Two openings at once

The starter plan has two foraging tunnels. The fixture adds a separate parallel tunnel to the copied plan as a sealed control. Three workers carry supplied forage along short four-cell runs with AI paused. The colony and hidden bodies pass through an in-memory save and reload with a shortened absence grace. The test opens both original roofs on the same tick, 220 ticks after departure.

The journeys take 300 and 600 ticks. At 21 and 60 ticks after the openings, the first carrier must be on step two and the second on step one. Both must still own their loads. The control must remain hidden, with exactly two interruptions, no normal arrivals, unchanged headcount and no food credit. This checks simultaneous exposure during absence. It does not exercise raid response or autonomous route selection.

All three fresh-server stages and all three selected GameTests passed. The latter included the earlier hidden-carrier and finder checks.

## Replay

Extract the archive to build/wall-input in a clean disposable checkout at 63128a5f and apply its cumulative phase2.patch once. Use fresh names when repeating runs.

```powershell
./tools/termite-phase2.ps1 cling cling1 build/wall-input/cut
./tools/termite-phase2.ps1 grip grip1 build/journey/cling1/1/checkpoint
./tools/termite-phase2.ps1 verify gripCheck1 build/journey/grip1/1/checkpoint
$env:ANTCOLONIES_TESTS='=trialTwoBreachesLeaveTheThirdTunnelClosed,=trialHiddenCarrierKeepsGrassUntilReturning,=trialFinderKeepsGrassUntilReturning'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/dual2 runGameTestShard1
```
