# Phase 2 · A loaded worker hears the first alarm

[Index](README.md) · [Crowded fork](Phase-2-crowd.md) · [Worker performance](Worker-performance.md) · [Patch, logs and replay](phase2-carrier.zip)

14 December 2026 · Isolated experiment on codex/termite-phase2 at 63128a5f. No changes to the playable checkout or raid balance.

## Finding

A worker can arrive safely by ordinary food delivery even if it never starts fleeing. In carrierBefore both versions did that. The test raised a local foe alarm at the first observed cut on the open arm after the other arm failed. Both workers carried the grass into shelter and deposited it. Neither ran FleeGoal. The initial assertions deliberately required flight in both versions and failed.

FleeGoal initialized the time of the last scare to Long.MIN_VALUE. Subtracting it from game time overflowed, so first contact skipped initialization of the startle timer. Repeated checks during continuous danger kept refreshing the last contact. The trial now recognizes the unset time directly. Only version 1 takes this branch. The existing startle interval, danger tests, movement and shelter rules are unchanged.

## Measurements

Times below are ticks after the alarm. Flight means the goal was observed running. Shelter requires the same worker to pass the existing shelter check while carrying. The final check requires the extra food layer, a cleared store reservation and a fed nymph.

| Run | Version | Flight | Shelter | Final check |
| --- | --- | ---: | ---: | ---: |
| Before | Original | Never | 250 | 296 |
| Before | Trial | Never | 240 | 314 |
| Checks | Original | Never | 247 | 310 |
| Checks | Trial | 20 | 152 | 350 |
| Final | Original | Never | 252 | 324 |
| Final | Trial | 28 | 155 | 330 |

The final pair added a per-tick assertion that cuts equal deposits plus the piece held by the live carrier. Both passed. Only the trial must start fleeing within 60 ticks, a test bound chosen to allow for goal scheduling. The control still checks shelter, cargo and care. Each run uses a fresh world. This sample does not establish a delivery speed improvement.

The 39-test run passed 38 checks. In the separate young-mound scene with a stationary Matabele major the trial cleared in 92 ticks. The original took 935 ticks and failed the unchanged 600-tick check. The timer defect can prevent flight, but these runs cannot attribute the entire crowd delay to that defect. The build passed with 384 unit tests passing and three skipped.

## Replay and limits

Apply phase2.patch once at 63128a5f in a disposable checkout. From the root run the included replay.ps1 with PAIR and a fresh output name, then CHECKS and another name. The patch includes the final cargo assertion. The earlier logs retain the original failure and the broader run before that assertion. CHECKS includes the intermittent original shaft failure.

The fork injects an alarm without a live attacker. A raid, interrupted retreat and reload during danger remain separate checks. The alarm itself is transient.
