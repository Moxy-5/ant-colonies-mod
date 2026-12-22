# Phase 2 · Crowded fork

[Index](README.md) · [Performance proposal](Performance.md) · [Worker decisions](Worker-performance.md) · [Local access trial](Phase-2-access.md) · [Patch, raw logs and replay](phase2-crowd.zip)

13–14 December 2026 · Isolated on codex/termite-phase2, base 63128a5f. The playable checkout is separate. These are exploratory server measurements.

## What changed

The first two pairs showed hundreds of failed searches while four workers were confined. In the Perf windows ScoutGoal repeatedly tried new destinations. The food failure counter captured only two or three failed clipping attempts. Counting all searches as attempts to reach grass would have led to a different diagnosis.

The version 1 trial now shares a 40-tick scouting wait after an unsuccessful initial scout search from a verified sealed space. It uses the local approach check with at most 16 air cells. Destinations within that space remain eligible. An observed opening permits another attempt immediately. Unknown terrain never creates a scouting wait. The wait does not change food claims, emergency movement or nursing.

A separate run, crowd4TRIAL, failed the population check. It had 41 workers, seven minor soldiers and four majors visible at once. The swap code considered each caste's target in sequence and could bring soldiers out before the workers they were replacing could go in. Version 1 now checks available slots across castes and includes hidden travelers. An occupied slot stays occupied until a swap actually frees it. No worker is discarded to make room.

## Setup

One headless GameTest per server. A dug nest starts with 200 workers in three age groups and 38 minor plus 12 major soldiers. The simulated viewer is 20 blocks east. Normal swaps and active AI use the 50-body setting. The queen is extra. The test uses a fixed midnight, dry weather, hunger off, gallery rotation off and a colony random seed of 2381. This isolates surface traffic. It does not simulate a fully grown cathedral or measure the client.

After 600 settling ticks the runner introduces one known four-piece dry tuft and places four active foragers in the west arm and two in the east. It starts a clipping goal, closes the west arm and verifies one real failure. At measured tick 1,200 it opens the plant end of the west arm. Nothing replenishes the tuft. Every 200 ticks the final fixture reconciles real bodies with stored counts, checks caste totals and reports hidden travelers. Each measured tick also checks the trial's outside count. The empty control has the same surface loop and no insects.

Each sample covers 2,400 completed server ticks, including closure and reopening. Times are milliseconds from the server's completed tick buffer. Route counts cover the whole isolated server. Food counters record successful cuts and deposits separately from changes in stored food. A cut can still be in transit at the cutoff. The final pairs ran trial first and then original first. Arena coordinates and individual AI decisions vary across fresh worlds. These are repeat setups rather than exact save replays.

## Measurements

These are the two pairs after both changes, plus the empty surface. Each run is a separate observation. The last two columns count search requests rejected by the sealed-space check and actual failures to start a scout route, respectively.

| Run | Median | p95 | p99 | Worst | Ticks >50 ms | Searches | Failed searches | Scout skips | Scout misses |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 6 trial | 2.840 | 4.923 | 10.324 | 86.193 | 1 | 657 | 94 | 203 | 23 |
| 6 original | 1.370 | 2.590 | 3.668 | 22.181 | 0 | 1,204 | 622 | 0 | 596 |
| 7 original | 1.137 | 2.355 | 3.426 | 17.187 | 0 | 1,235 | 626 | 0 | 611 |
| 7 trial | 1.137 | 2.230 | 3.435 | 22.047 | 0 | 656 | 69 | 154 | 20 |
| 7 empty | 0.207 | 0.286 | 0.371 | 11.061 | 0 | 0 | 0 | 0 | 0 |

| Run | First cut | First deposit | Cuts | Deposits | Searches per deposit | Peak searches in one tick | Peak bodies | Ticks above cap |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 6 trial | 182 | 498 | 4 | 3 | 219 | 6 | 50 | 0 |
| 6 original | 1,170 | 1,538 | 3 | 2 | 602 | 6 | 52 | 20 |
| 7 original | 1,222 | 1,570 | 2 | 2 | 617.5 | 7 | 52 | 20 |
| 7 trial | 358 | 666 | 4 | 3 | 218.7 | 6 | 50 | 0 |

Together the trial runs used 1,313 searches versus 2,439 and recorded 163 failures versus 1,248. The first deposit arrived earlier in each trial. Tick time did not improve consistently. Run 6 had an isolated 86.193 ms spike at sample 1,494 after reopening. The mod profiler recorded a maximum of 14.4 ms of instrumented work in that window. The logs do not establish the cause.

Before these changes, runs 2 and 3 of the local food approach trial recorded 680 and 636 failures versus 631 and 610 in the original. The old trial deposited four and three pieces respectively, the original two in each run. The first setup attempt, crowd1ORIGINAL, let the chosen worker retain its previous walk. Resetting navigation after placement made the intended initial failure observable.

## Recovery and alarm checks

Run 8 repeated the comparison with an extra cargo check. The trial recorded 731 searches with 90 failures and deposited its first piece at tick 578. The original recorded 1,201 searches with 629 failures and first deposited at tick 2,276. Trial p95 was 2.349 ms versus 2.057 ms. At the cutoff the trial had four cuts, three deposits and one loaded worker. At the 100-tick follow-up, all four pieces were deposited and none was carried. The original had one cut and one deposit at the cutoff. Recovery was outside the timing window. The earlier pairs did not inspect cargo at the cutoff.

Across the three comparisons after the changes, searches fell from 3,640 to 2,044 and failures from 1,877 to 253. All three original runs reached 52 bodies for 20 ticks each. The trial peaked at 50 in all three. Timing varied across runs. The trial's p95 was higher in two of the three pairs.

The original young-mound alarm fixture failed before the foe appeared. Its known bush was present and a guard was outside, but the selected gallery was on the other side of the mound. The isolated shaft fixture now disables nightly gallery rotation in both versions. It retains the same local alarm, worker counts and 600-tick limit. In version 1 a scout already exploring when the local alarm starts now yields its task. The original behavior is unchanged. These alarm changes came after the timing runs.

In crowdAlarm4 the trial cleared the local area in 308 ticks and the original took 729. Each run waits for no outside worker to remain in the alarm area. The test does not track every individual to a room. The colony layouts and timings differ, so the comparison cannot isolate a causal effect of the scout change.

The final crowdChecks2 run passed 36 of 37 selected GameTests. The version 1 alarm case cleared in 219 ticks. The only failure was the version 0 control at 639 ticks against the unchanged 600-tick limit. This remains an open issue for the original behavior. The standalone build passed with 384 unit tests passing and three skipped.

## Limits

Two pairs at one colony seed do not settle long-run performance. Setup and server startup are outside the measured interval. Background load was uncontrolled. The earlier runs used 200-tick body samples, so short cap excursions could have escaped detection. The final trial includes both scouting and cap changes. Neither change alone can be credited for a difference in tick time. Further checks need active galleries, repeated seeds, sustained work with replenished patches, explicit care measures and a raid. No client FPS was measured.

## Replay

Apply the cumulative phase2.patch once in a disposable checkout at 63128a5f. Run the supplied replay script from that checkout in PowerShell. Each invocation needs a fresh output name. Run one server at a time. The earlier and failed runs are preserved for diagnosis. The patch reproduces the final fixture.

```powershell
# With the archive extracted under build/crowd-input
./build/crowd-input/replay.ps1 EMPTY emptyA
./build/crowd-input/replay.ps1 TRIAL trialA
./build/crowd-input/replay.ps1 ORIGINAL originalA
./build/crowd-input/replay.ps1 ORIGINAL originalB
./build/crowd-input/replay.ps1 TRIAL trialB
# Includes the original alarm control, which may fail
./build/crowd-input/replay.ps1 CHECKS checksA
```
