# Phase 2 · Restart on a descent and a breached gallery

[Index](README.md) · [Terrain trial](Phase-2-terrain.md) · [Phase 0 cut](Phase-0-continuity.md) · [Cumulative patch, logs and checkpoints](phase2-interruptions.zip)

13 December 2026 · Isolated on codex/termite-phase2, based on 63128a5f. Version 1 only. The playable checkout remains separate.

## The original cut on uneven ground

The cliff fixture raises the original carrier's starting point on a temporary two-block platform four blocks south of the cut. The food delivery goal planned a descent with eleven saved moves. Real chunk tickets were released. By test tick 4 the carrier and home had unloaded. At tick 1,254 the colony had passed normal grace with the original worker still frozen, no stored food and no pending layer. The server flushed a copy at world time 1,949 while those chunks were unloaded.

Another server loaded the frozen record, restored the clock and brought the chunks back. At test tick 17 the same worker was three blocks north and two down with the load. It deposited 231 ticks later. A third server opened the completed save at world time 2,447. The single cut, four workers, empty carrier, one stored unit and one physical layer remained stable for 200 more ticks. This exercises an interrupted route that includes a descent. It does not start with the body already clinging to the wall.

## Hidden travel

The previous trial preserved a distant carrier but never checked its tunnel for a breach until a watcher returned. In breach1 the carrier remained hidden beyond the 21-tick cutoff after the roof opened. The new trial checks pending journeys every colony update while the nest center is loaded, including the grace period. It shares the ordinary breach detection and keeps normal arrival separate. If the reached cell has filled, the worker uses the preceding intact floor. Unavailable terrain defers the exit.

The runner reuses the original cut and the colony's dug tunnel. After the normal grace period at 100 blocks it injects a short, slowed six-cell hidden journey with AI paused and saves at world tick 1,992. This controls the breach time independently of route choice. The original travel time is 400 ticks for five steps. Each fresh server starts from that same saved hidden body. The roof and filled-cell interventions happen 175 ticks into the trip. The test checks the independently predicted position, UUID, age origin, cargo, ownership and store. The observer returns after emergence in the breach cases. The filled cell is reopened before the worker walks home.

| Intervention | Where the carrier appeared | Time to appear | Ticks from emergence to deposit |
| --- | --- | --- | --- |
| Open the roof | Step two, at the predicted position | 5 ticks after opening | 169 |
| Fill step two | Step one, on the preceding intact floor | 5 ticks after filling | 169 |
| Leave the tunnel intact | Step five, at the exit | 20 ticks after the observer returned | 149 |

In the intact tunnel the worker stayed hidden until the observer returned 40 ticks after the scheduled arrival. All three runs ended with one stored unit, one layer and no pending layer. A fresh server reopened breach3 at world time 2,541. The original worker had empty hands. The four workers, one cut and single deposit stayed stable for another 200 ticks.

The build passed with 384 unit tests passing and three skipped. All 25 selected GameTests passed, including the existing gallery breach test. The archive includes the original failure in breach1, the first fix in breach2 and the final position and restart checks in breach3 and breachCheck3.

## Limits

Only loaded, ticking exits can produce a body. Tests use a simulated watcher and copied worlds. They do not measure real multiplayer timing, prove a fully unloaded tunnel can reveal a worker or simulate a complete raid. A worker already holding a wall and simultaneous interruptions across several tunnels remain separate cases.

## Replay

Apply phase2.patch once to a clean disposable checkout at 63128a5f. Extract the archive to build/interruption-input. The patch includes the earlier trials. Use fresh names for repeat runs.

```powershell
$cut = 'build/interruption-input/cut'
./tools/termite-phase2.ps1 cliff cliff1 $cut
./tools/termite-phase2.ps1 land land1 build/journey/cliff1/1/checkpoint
./tools/termite-phase2.ps1 verify cliffCheck1 build/journey/land1/1/checkpoint
./tools/termite-phase2.ps1 hide hide1 $cut
$hidden = 'build/journey/hide1/1/checkpoint'
./tools/termite-phase2.ps1 breach breach3 $hidden
./tools/termite-phase2.ps1 verify breachCheck3 build/journey/breach3/1/checkpoint
./tools/termite-phase2.ps1 fill fill1 $hidden
./tools/termite-phase2.ps1 sealed sealed1 $hidden
$env:ANTCOLONIES_TESTS='=trialEmptyFinderSurvivesRepeatedSwaps,=trialDeadFinderLeavesNoReport,=trialCapturedFinderLeavesNoReport,=trialFinderForgetsDepletedSource,=aCrewWorksWhileNobodyIsNearAndMoreComeOutWhenAPlayerIs,=aWorkerFindsAHayBaleAndTheForagersGoForItRatherThanTheGrass,trialwalk,trialterrain,=hiddenTripsGoUnseenAndShowUpWhereTheyAreWhenTheGalleryIsBrokenInto,=termitesWalkUpAndDownRampsWithoutClimbing,=termitesClimbASpireHuggingItAndGoRoundIt,=aBigTermiteColonyShowsNoMoreThanTheCap,=termiteNumbersAreLostOutOfSightOnlyWhereAHostileReallyIs,=trialHiddenCarrierKeepsGrassUntilReturning,=trialFinderKeepsGrassUntilReturning,=aTermiteColonyAwayFoldsItsFrozenInsectsIntoTheNumbersAndPutsThingsBackOnReturn'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/trips13 runGameTestShard1
```
