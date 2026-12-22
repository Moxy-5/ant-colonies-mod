# Follow one piece of grass

[Rollout](Rollout.md) · 13 December 2026 · Proposed playtest and regression checks, no results yet

**At the end of a trip, can we explain where the grass went?** Reuse the same fork, short tuft and garden from the first measurement through the first raid. Keep one pre-cut copy. Change one interruption per run. Start with a known patch and today's workers. Add discovery and the two forms only when those rules exist.

## A short example of what the tester should see

Illustration only. The tuft starts with four pieces. No other harvesting, regrowth, feeding or aging occurs during this short example.

| Stop | Left on plant | In transit | Accepted by bed so far | What the tester sees |
|---|---:|---:|---:|---|
| A minor returns | 4 | 0 | 0 | The patch becomes known. One major investigates. |
| The major cuts | 3 | 1 | 0 | One carrier leaves. Close its route here. |
| The carrier disappears into a covered run | 3 | 1 | 0 | The same trip continues. Save and reopen here. |
| The major makes it back | 3 | 1 | 0 | The route can be confirmed even if the bed is busy. |
| A processor takes over | 3 | 1 | 0 | The carrier is free. The processor owns the piece. |
| The garden accepts it | 3 | 0 | 1 | One layer is credited. Reopen twice and check again. |

**Deliberately make the numbers disagree in a test fixture.** Give the same piece to both the carrier and processor. Then simulate a missing piece. Both must trip the checker at the first inconsistent handoff. Also try one missing and one duplicated piece together. Totals can cancel, so compare marked identities too. Keep these artificial faults in test data only.

For the marked harvest, pieces cut = raw pieces currently held or reserved + loose pieces on the ground + cumulative accepted deposits + confirmed losses. Each piece occupies exactly one category at a completed transfer. A claim alone owns no material. A pending block update and its already credited deposit are two records of one event. Once accepted, follow comb growth, meals and decay separately. An unexplained disappearance fails the check.

## Three branches from the same starting scene

| Branch | Intervention | What must be true |
|---|---|---|
| Watch | Stay beside the nest. Hold the finder outside, then the returning major, then block access to the bed. | No report before a connected return, no group recruitment before confirmation, no delivery until acceptance. Log independent discoveries. A lone major can finish a trip without a simultaneous handoff. |
| Leave | Repeat each interruption with hidden travel, loaded distance, actual chunk unload, then server shutdown and reopen in separate runs. | A pending trip remains pending until its work completes or a loss occurs. No temporary claim can orphan a piece. A second reopen cannot replay a completed transfer. |
| Break the route | Mirror the fork. Block one side, both sides, then reopen. Later introduce a breach during hidden travel. | An available side still works. With both blocked, retries stay bounded. A nurse keeps feeding. The interrupted worker is accounted for at its actual progress. An alarm ending does not prove arrival. |

Compare at the same event as well as equal elapsed game time. At a fixed cutoff record unresolved trips and oldest wait. A delay can be legitimate. Require progress after reopening with reachable work, an available worker and a receiving bed. Establish the observation window from successful control runs and record it before evaluating the change.

## Check that leaving actually happened

The following values come from the playable checkout at 63128a5f. Verify them again on the implementation revision.

1. Cross 48 blocks and back. This is the profile watch radius. Crew and active cap are both 50, so [Population.targets](../../../framework/src/main/java/com/antcolonies/colony/Population.java) can keep the same targets. Log actual bodies and conversions. A hidden trip is a separate state.
2. With the nest still loaded, start nearby, move beyond 80 blocks from the nest and any qualifying field group, then return to 70 and finally within 64. Repeat with a second observer still near. [AwayLife](../../../framework/src/main/java/com/antcolonies/colony/AwayLife.java) uses different exit and return distances. Test a return inside the 1,200-tick grace period and a stay through the first away update after it. Record the actual transition ticks.
3. For this loaded-distance case explicitly enable the far rule in GameTest as in [TermiteAwayTests](../../../savanna/src/main/java/com/antcolonies/savanna/gametest/TermiteAwayTests.java). Remove forced near/away overrides. Accelerated grace is useful for quick tests. Repeat at normal grace in a disposable server world. A run that never reaches the intended state is inconclusive.
4. Separately unload the carrier's chunk while the nest stays loaded, then test the nest itself unloading. Restore the chunks in both orders where possible. Check that restored bodies and simulated members never count twice. Repeat with a clean server stop and restart. An in-memory tag round trip alone cannot prove this.

## Use the tools already in the mod

- Add short, opt-in events to [Watch](../../../framework/src/main/java/com/antcolonies/watch/Watch.java) for a marked trip. Use [BlackBox](../../../framework/src/main/java/com/antcolonies/watch/BlackBox.java) for recent context. Its limits are 3,600 ticks and 6,000 lines. Verify recording is enabled. Keep the test's before/after counts outside the rolling history across restarts. Check individual transfers immediately because once-a-second rules can miss short-lived errors.
- Capture the first discrepancy with [Reports](../../../framework/src/main/java/com/antcolonies/watch/Reports.java) or the existing command `/antcolonies report`. Preserve the report before rotation. For an unloaded area keep the world copy too. Never load extra chunks just to improve a report.
- [Replay](../../../framework/src/main/java/com/antcolonies/watch/Replay.java) restores a scene with fresh randomness. Use it to investigate in a disposable world. Promote a reproducible case with [report_to_test.py](../../../tools/report_to_test.py) when the captured area is complete. Keep exact transfer assertions independent of which route a worker happens to choose.
- Time ordinary play separately with recording disabled. Compare with recording enabled to measure overhead. Do not include deliberate fault injection, report capture or replay setup in steady-state timings.

## One entry per run

Record build and asset revision, profile, scene copy, seed, colony or test seed, clock, observer locations, intervention and cutoff. Include trip ID, first divergent event and tick, before/after owners, worker totals by form, deposits, feeds, oldest wait and paths to the saved evidence. Mark the outcome passed, failed or inconclusive. Preserve failures observed on the original build separately from regressions.
