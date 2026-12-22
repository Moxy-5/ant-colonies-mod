# Phase 2 · Finder, receiving beds and continuity checks

[Index](README.md) · [Rollout](Rollout.md) · [One trip](One-trip.md) · [Checkpoint archive](phase2-continuity.zip)

14 December 2026 · Isolated trial on codex/termite-phase2 at 63128a5f. The main playable worktree is unchanged.

## An empty worker tells the colony once

The discover, interrupt, report and reported stages each ran in a separate headless server. The Phase 0 carrier stayed paused outdoors with the original piece. A second worker was placed beside hay at midday. It discovered the plant through the normal food scan. It was then allowed to walk home on its own, with another stop and restart two blocks into the walk.

| Stage | Observation |
| --- | --- |
| Discovery | At tick 11 the finder had one private row. The colony did not know the hay. |
| Interrupted walk | At tick 25 the same empty worker was two blocks closer. The same single row remained private. |
| Return | At tick 126 the worker was inside. The colony knew the hay and the pending list was empty. |
| Another restart | The report stayed public for 200 ticks. The finder had no pending discovery. |

Each stage checked four workers, one cut, a loaded original carrier and no food credit. The colony tag size estimate was 15,768 bytes at both private saves and 15,375 at reporting. These are in-memory NBT estimates. They do not measure compressed world size.

## A busy store and short absences

The bedsA fixture covered all nine available receiving cells with stone. A second simulated observer stayed near for the first 100 ticks of each cycle while another was far away. Then only the distant observer remained for 600 ticks, followed by 100 ticks with a nearby observer. Three cycles entered and cleared the absence timer without reaching distant simulation. The carrier was paused for these cycles. The tag estimate was 15,367 bytes at each return.

On enabling the carrier's AI with the beds still blocked, the worker immediately dropped the piece. The log identified a loose item, with zero failed paths. This was a failed handoff test, not an unexplained deletion.

The version 1 trial keeps the piece when no receiving spot or initial route is available and waits 40 ticks before trying again. This interval is experimental. Movement remains available for shelter or alarm response. The existing timeout on a running delivery still applies. Permanent blockage can leave a carrier waiting. Legacy rules are unchanged.

In bedsB the worker kept its load for 200 active ticks before the receiving cells reopened. It deposited once 127 ticks later. After 200 more ticks the runner saved the world. A new server observed another 200 ticks with one layer, four workers, one cut, an empty carrier and no outstanding credit.

## Replenished fork

The [crowded fork](Phase-2-crowd.md) ran for 9,600 measured ticks per server with 200 workers and 50 soldiers. Each run used the same colony seed, dry midnight, hunger disabled and gallery rotation off. A single plant site received three replacements after depletion. Every 200 ticks the test checked headcounts, visible and hidden bodies, and cuts against deposits plus carried pieces. The trial checked the active cap every measured tick.

| Measurement | Original | Trial |
| --- | ---: | ---: |
| First deposit, tick | 2,041 | 476 |
| Cuts / deposits / held at cutoff | 14 / 13 / 1 | 16 / 16 / 0 |
| Searches / failures | 2,469 / 612 | 1,865 / 105 |
| Peak active bodies | 52 | 50 |
| Ticks above 50 bodies | 180 | 0 |
| Median / p95 tick, ms | 1.194 / 2.398 | 1.211 / 2.435 |
| Ticks above 50 ms | 1 | 1 |

The original delivered its last cut 120 ticks later. No cut was missing in either run. All nine trial save samples showed zero pending finder rows. The tag estimate varied between 33,725 and 35,271 bytes. The final estimate was 570 bytes above the first. The trial had fewer failed searches, with similar tick times. This is one comparison across fresh worlds. The regression server was shutting down as the trial server started. Background load was uncontrolled.

## Validation boundary

The build passed with 384 unit tests passing and three skipped. All 44 selected GameTests passed, including finder death and capture, both carrier alarms, away behavior, a gallery seal, terrain, forks and two Matabele navigation checks. The original intermittent open-shaft control was outside this selection. The combined server showed setup stalls while preparing many nests. This was a correctness run.

The Phase 1 mixed saves passed four fresh-server checks. Legacy termites, the version 1 colony and Matabele survived two reloads. A separate copy with version 999 preserved the inactive colony record unchanged through two reloads while the others continued.

This closes the isolated Phase 2 journey checkpoint for the tested cases. The next proposed rollout step is permanent worker forms with identical jobs first. This is not a release or migration decision. The trial still uses conditions on return for distant terrain and danger. The longer run does not establish lifetime save bounds, ordinary client performance or full colony survival. Missing plugger reassignment and continuing pursuit remain defense work.

## Replay

Use a fresh disposable checkout at 63128a5f with Java 21, PowerShell 7 and cached build dependencies. Extract the archive into build/close-input, apply the cumulative patch once with git apply build/close-input/phase2.patch and run ./build/close-input/replay.ps1 from the project root. The inputs include the Phase 0 cut and both Phase 1 compatibility saves. The failed bedsA log is from before the retry change. Run names must be unused. The script runs the stages in sequence. Fresh servers can vary in their timings and individual paths.
