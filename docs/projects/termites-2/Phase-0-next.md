# Phase 0 follow-up • Routes, reloads and founding

[Project index](README.md) · [Earlier delivery trials](Phase-0-continuity.md) · [Evidence and diagnostic patch](phase0-next.zip) · 13 December 2026

**Recommendation.** Proceed to the [save and restore checkpoint](Rollout.md). Keep connected routes as a regression test. The earlier 400-tick exclusion deserves a separate test of how a failed search affects a second worker. A general rewrite of route selection has little support from these two runs. These results describe the existing game at 63128a5f with isolated diagnostics on codex/termite-phase0. No gameplay changes or new owner decisions.

## Connected fork with a nurse

Five workers, one forager and one nurse released, three held. We supplied a garden with nodules and a hungry larva. We closed the chosen arm after ClipGrassGoal started. Both final runs faced east. West and east below refer to the mirrored test coordinates relative to the active exit. Times are local test ticks.

| Run | Arm closed | Crossed other arm outbound | Accepted deposit | Nurse feeds |
|---|---:|---:|---:|---:|
| westDetour3 | 108 | 215 | 670 | 2 |
| eastDetour3 | 130 | 237 | 704 | 2 |

Each carrier cut once and deposited once. The larva's total rose to five, including founding care. The event log counts only two actual nurse transfers per run. This tests the same worker rerouting while a path remains open. The earlier failed-search experiment measured another worker's eligibility at the same plant.

Excluded pilots are in the archive. The first roof hid the tuft from the surface scan. The second setup assumed a fixed exit and one direction placed the tuft outside the active range. We left the tuft uncovered and rotated the fixture to the selected exit.

## Short independent unloads

Each run restored its own copy of save2. We paused the carrier and moved it 80 blocks to isolate its chunk. We observed the field unload alone, then both unload. We checked the first side alone before bringing both back. We returned the carrier to its original location before resuming its AI. This isolates saved state from long-distance navigation.

| Run | Both absent | First side back | Both back | Deposit |
|---|---:|---:|---:|---:|
| nest1 | 150 | 200 | 230 | 440 |
| field1 | 163 | 213 | 240 | 466 |

Both preserved the worker UUID, colony membership, four workers and held grass. Each ended with one accepted deposit, one physical layer and no pending delivery. Neither credited cargo early during this short absence. The earlier early credit during distant simulation remains an open issue.

## Growth with a moving clock

One dry run from 18:30 with founders and six short dry tufts. No supplied garden food or pre-dug routes. The archive preserves the tick 4,180 checkpoint with five brood and zero workers. Restoring that checkpoint remains untested.

The first worker emerged at 7,960. The entrance opened with three workers at 8,440. Five were present at 8,760. The colony reached six at 72,561 with four brood left, ten eggs laid, 19 nodules grown and 22 food units stored. The trace recorded 24 cuts, 24 deposits, ten queen feeds, seven larval feeds and one other feeding. This shows growth beyond the founding five in one continuous run. It does not trace an individual egg or establish a growth rate.

## Daytime timing

Final 2,400 consecutive server ticks per run, milliseconds per tick. Each populated run started with 200 workers and 20 soldiers under the normal 50 active limit. The empty terrain control ran without the colony probe. Seeds label colony decisions. These are individual diagnostic runs.

| Run | Median | p95 | p99 | Maximum at tick 6,000 | Queen attendance requests across full trace |
|---|---:|---:|---:|---:|---:|
| Empty | 0.155 | 0.186 | 0.235 | 20.145 | — |
| 42 | 1.390 | 2.611 | 3.922 | 47.020 | 11 |
| 73 | 1.058 | 1.957 | 3.309 | 44.915 | 10 |
| 109 | 1.464 | 2.888 | 5.003 | 46.376 | 14 |

All four maxima coincide with the autosave interval. That supports investigating server saves before changing worker scheduling. It does not isolate save cost. The queen attendance probe recorded no failed searches across the 35 requests and no requests in the late windows. The [earlier daytime failures](Phase-0.md) did not recur here. Retain the probe for a failing scene before attempting a fix.

## Repeating the tests

Use the archive README in a fresh isolated checkout. The patch includes earlier diagnostics. The PowerShell runner accepts an unused name per run. Event files use server ticks. The tables for the fork and unloads use test ticks. Keep snapshots confined to disposable GameTest worlds. The next checkpoint should verify an opt-in trial colony alongside an unversioned colony and a different species, then test preservation of an unsupported version on a separate copy.
