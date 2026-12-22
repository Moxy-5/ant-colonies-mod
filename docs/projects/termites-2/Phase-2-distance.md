# Phase 2 · The original cut across distance and restart

[Index](README.md) · [First trial](Phase-2.md) · [Phase 0 control](Phase-0-continuity.md) · [Runner, logs and world copies](phase2-distance.zip) · 13 December 2026

The original carrier kept the piece through the first distant update. In the Phase 0 control the colony had already credited it at that point. This checkpoint adds tests to the isolated Phase 2 trial on 63128a5f. The existing game remains unchanged.

## What happened

Each branch started from a copy of the same real cut in Phase 0 save2 at world tick 645. The runner restored the saved world clock, opted only the test colony into version 1 and kept the carrier paused until release. Every run checked the worker UUID, colony, age origin and saved position on load. The assertions tracked one cut, four workers, food, pending credit and the physical bed. Each server selected only `stressTermiteJourney`.

| Trial | Observation | Delivery after release |
| --- | --- | --- |
| Loaded distance and restart | At 100 blocks the colony reached away state at test tick 1,207. Three workers folded into counts. The fourth held the piece with zero stored, pending or physical layers. Saved while away at world tick 1,972. The next server reopened away, stayed away at 70 blocks and returned at 60. | 227 ticks |
| Shared chunk | Nest and carrier unloaded at tick 2. The carrier was still frozen without credit at tick 1,252. | 226 ticks |
| Nest back first | The nest alone stayed loaded for 1,250 ticks. Both areas then stayed unloaded for another 1,250. At tick 2,734 only the nest was back. | 216 ticks |
| Field back first | Same two long interruptions. At tick 2,731 the worker was back while the nest remained unloaded. | 230 ticks |

Each delivery ended with an empty carrier, one food unit, one physical layer and zero pending layers for 200 ticks. Fresh servers reopened the distance delivery at world tick 2,573 and the field-first delivery at 3,857. Both held those values for another 200 ticks. All seven server runs passed.

## Limits and next work

The watcher is simulated. The split tests move the paused worker 80 blocks east for independent chunk loading and put it back at the tuft for a normal walk home. Timings measure the walk after release. The test samples ownership each tick and does not count individual goal calls within a tick. It isolates one cut with the other original workers paused before absence. No claim about typical survival, performance or a blocked worker's ability to reroute.

Frozen carriers wait for their chunks. No elapsed travel or risk is simulated for them yet. Test a finder returning empty, loss before reporting, population pressure and repeated interruption before closing [Phase 2](Rollout.md).

## Replay

Start with the [first trial setup](Phase-2.md). Put the new Java file beside TermiteAwayTests and the script in tools. Extract the evidence archive to build/journey-input. Use fresh output names for repeats.

```powershell
$cut = 'build/journey-input/cut'
./tools/termite-phase2.ps1 far far1 $cut
./tools/termite-phase2.ps1 resume resume1 build/journey/far1/1/checkpoint
./tools/termite-phase2.ps1 verify verify1 build/journey/resume1/1/checkpoint
./tools/termite-phase2.ps1 unload unload1 $cut
./tools/termite-phase2.ps1 nest nest1 $cut
./tools/termite-phase2.ps1 field field1 $cut
./tools/termite-phase2.ps1 verify verifyField build/journey/field1/1/checkpoint
```
