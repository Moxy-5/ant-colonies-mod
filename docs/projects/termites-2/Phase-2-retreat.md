# Phase 2 · Interrupted retreat before a gallery seal

[Index](README.md) · [First alarm](Phase-2-carrier.md) · [Soldiers](Soldiers.md) · [Matabele](Matabele.md) · [Replay, cut save, logs and cumulative patch](phase2-retreat.zip)

14 December 2026 · Trial on codex/termite-phase2, base 63128a5f. The playable checkout is separate. These results concern one breach and one marked grass delivery.

## What broke

The raid6 server stopped a running RetreatGoal after one block. The carrier was still five blocks from its assigned cell. Its retreat target disappeared immediately. In raid7 the same interruption left both workers outside. The game packed the seal 249 ticks after the stop, with nobody at the work face.

The version 1 trial now completes a non-plugging worker's assignment only at the active destination within the goal's arrival tolerance. Stopping navigation leaves the assignment intact. Arriving clears only the current incident. The trial saves pending breach positions, deadlines, the plugger and retreating worker IDs. It keeps the original clock across restart. It does not save movement paths or restart the alarm.

A new seal needs a living, mobile assigned worker in the cell behind the plug, the other retreat assignments cleared and the plug space free. Expiry releases unfinished assignments without placing soil. This conservative trial can leave a gallery open if a worker goes missing. Reassignment and tracking stranded survivors remain open. Legacy saves retain their original behavior.

## Fixture and evidence

The stressTermiteJourney test starts from the Phase 0 cut. The same worker carries the original piece. The fixture moves it and a second worker into a dug tunnel, temporarily blocks the inner passage and places a mud plate above the carrier. One active Matabele major receives a fight order. It chooses and bites through the cover, triggering the normal breach event. The fixture then removes the major to isolate retreat from capture and reopens the inner passage. This is a controlled breach, with no scouting, muster or full raid column. Early setup runs include a downed carrier and cover configurations the major did not bite.

| Server | Observation |
| --- | --- |
| raid8 | Cover opened at tick 43. At tick 48 the running goal stopped one block into retreat. Both workers paused for 275 ticks. The target persisted and the gallery stayed open. |
| retreat8 | A fresh server loaded both assignments, the original worker and its grass. At tick 36 the worker reached its destination carrying the piece. At tick 144 the bed held one layer. One seal was present at the follow-up. |
| verify8 | A second restart retained one layer, an empty carrier and no pending credit for 200 ticks. |
| expire8 | A separate restart from the same paused save held the workers still. At tick 329 both assignments expired with no seal. The carrier was still at the interruption point with its load. Released to ordinary work, it delivered at tick 513. No seal appeared. |

The runner checked one cut and four workers throughout. After each delivery it watched for another 200 ticks. Timings are observations in game ticks. The test does not establish the outcome with attackers still in pursuit or during distant simulation.

## Verification and replay

All nine selected regression tests passed, including the original gallery seal, soldier response, exposed versus deeper workers, under-cover feeding, two breaches and carrier alarms. The separate build passed with 384 tests passing and three skipped. The intermittent original open-shaft alarm check from the previous checkpoint was outside this selection.

Apply phase2.patch once in a disposable checkout of 63128a5f. Run the extracted replay.ps1 from that project root with a fresh name, for example ./build/retreat-input/replay.ps1 TestA. It runs the four server stages and the regression selection. Each stage works on a separate copy. The earlier diagnostic logs are included for comparison. The final patch includes minor fixture cleanup after the measurements.
