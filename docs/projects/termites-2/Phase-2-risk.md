# Phase 2 · Danger on slopes and a blocked delivery

[Index](README.md) · [Terrain](Phase-2-terrain.md) · [Wall restart](Phase-2-wall.md) · [Cumulative patch, logs and checkpoints](phase2-risk.zip)

13 December 2026 · Isolated version 1 experiments on codex/termite-phase2, base 63128a5f. The playable checkout remains separate.

## A changed route with the original cut

In a copy of the Phase 0 world, the runner waited for the delivery goal to plan a five-step walk. It placed stone at step three after planning, then released chunk tickets. By test tick 4 both the worker and home had unloaded. At tick 1,254 the original worker was still frozen without credit.

On reload at tick 1,271 the worker stood at step two, one cell short of the obstruction. The live worker delivered 217 ticks later with the stone still in place. The runner checked for entry into the blocked cell every tick and kept watching for 200 ticks after delivery. This establishes delivery past a newly blocked step. The test does not distinguish going around the stone from climbing over it.

The verification server reopened the deposit at world time 2,383. One cut, four workers, an empty carrier, one stored unit and one physical layer stayed stable for another 200 ticks.

## Exposure while away

The terrain fixtures use actual planned routes, supplied forage, in-memory body and colony reloads and a shortened grace. A stationary husk and six sightings set up the current profile's 0.5 loss cap. Each test checks zero loss chance on the approach and 0.5 at the first exposed cell before resuming. The seeds force specific outcomes and do not estimate survival rates.

| Scenario | Observed result |
| --- | --- |
| Loss during descent | Exactly one forage item on the upper ledge before the wall |
| Loss on an uphill ramp | Exactly one forage item on the approach before the ramp |
| Survival during descent | Same carrier at the destination with its load and a saved risk decision |
| Reversed ramp, then repair | Stopped before the ramp without spending the risk check. A new plan and second reload reached the danger and dropped the load once on the approach. |

Both server stages and all 15 selected GameTests passed. The archive includes the setup failures. In risk1 and risk3 the hostile spawned away from its sighting due to a coordinate conversion. In risk2 the server could not load SavannaBoats during overlapping Gradle runs. The final risk4 run used explicit arena coordinates and ran separately. This round changed the fixtures and runner only.

## Limits

A single barrier leaves open ground available. The two-branch foraging experiment still needs both sides blocked, retries measured and nurse activity checked. The danger trials use current conditions at reload and cannot reconstruct changes during absence.

## Replay

In a disposable checkout at 63128a5f extract the archive into build/risk-input and apply its cumulative phase2.patch once. Use fresh output names and run the commands in sequence.

```powershell
./tools/termite-phase2.ps1 detour detour1 build/risk-input/cut
./tools/termite-phase2.ps1 verify detourCheck1 build/journey/detour1/1/checkpoint
$env:ANTCOLONIES_TESTS='trialterrain,trialwalk'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/risk4 runGameTestShard1
```
