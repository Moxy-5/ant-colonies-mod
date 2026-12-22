# Phase 0 • Interrupted delivery and colony size

13 December 2026 · [Index](README.md) · [First measurements](Phase-0.md) · [One-trip test](One-trip.md) · [Evidence and saved copies](phase0-continuity.zip)

**An outside carrier can become stored food when the colony switches to distant simulation.** The same harvest survived a real server restart and produced one deposit through normal play. In the distance trial, the colony credited the piece before any worker deposited it. The pending block update reconciled on return. No duplication was observed.

## One harvest, separate outcomes

The test paused the carrier just after its first cut. The colony had four workers, no food in store and an empty bed. The dry tuft was six blocks from the center. A forced server save was flushed and copied before GameTest cleanup. Each branch started from a separate copy. The tester held AI for the selected worker while checking saved state, then released it in the ordinary delivery branch. The original test's other workers stayed paused to exclude additional cuts.

| Branch | Evidence | Assessment |
|---|---|---|
| Restart mid-return | The same colony and worker IDs, age origin, location, cargo, four workers and one cut loaded into a fresh server. Food and layers were both zero. | After resuming, one accepted deposit 218 test ticks later. One food unit and one layer. |
| Restart after deposit | A third server read the deposited copy. It found one layer, one stored unit, one cut and an empty carrier. | No additional deposit during 200 ticks with the carrier held. |
| Distance with loaded land | A test watcher was placed 100 blocks away with the normal 1,200-tick grace. The same carrier stayed paused outside until the conversion. | At tick 1,211 after restore, food was 1, pending layers 1, physical layers 0 and accepted worker deposits 0. After the watcher returned, food was 1, pending 0 and physical layers 1. Four workers throughout. |

The food count and pending layer describe the same piece. [AwayLife.foldIn](../../../framework/src/main/java/com/antcolonies/colony/AwayLife.java) currently assumes a returning carrier has reached home. This was an intentional simplification in the existing game. The [new worker design](Worker-intelligence.md) needs to preserve an unfinished journey instead. The test demonstrates the assumption under a forced delay. It does not measure how often it affects ordinary players.

**Proposed acceptance check for implementation.** Until a return is resolved, preserve one cargo owner and one pending journey across distance, unloading and restart. An outward trip, an arrival and an accepted deposit have distinct effects. Make the blocked route stay blocked long enough to rule out a legitimate return. On reopening, expect one deposit or an accounted-for loss. Retain the current game as the control.

## Other interruptions

- **Short unload.** Nest and plant shared chunk [−100109, 701219] in the saved copy. After releasing the old arena's 25 force tickets, the worker left the entity list and the chunk was unavailable at test tick 2. On reload at tick 14 the same worker still held the piece. The trip finished with one accepted deposit, one layer and one stored unit. The test log refers to both locations as chunks. This was one shared chunk. Independent unloading and both reload orders remain untested.
- **Hidden travel.** A separate existing long-gallery fixture uses hay and a much larger colony. The test serialized the colony and replaced it in memory during a loaded carrier's 43-step hidden trip. Saved route and arrival times survived. The same worker emerged carrying the piece at test tick 10,721, then deposited it at 10,926. No second deposit occurred in the next 60 ticks. This covers in-memory restoration during hidden movement, separate from the fresh server tests.
- **Fixture corrections.** A snapshot attempt tried to copy the root into an existing directory. A separate trial found its plant ineligible before the test began. The first unload attempt timed out because surrounding chunks still had saved tickets. These runs were excluded and their logs retained. All valid interruption branches started from copies or test scenes. No player world was opened.

## Population comparison at midnight

The isolated test worktree used the committed assets and code at `63128a5f` with diagnostic additions. The existing game rules still apply. All nine pairs used the same normal 50-body budget with 200 workers. The two setups started with 15 minor and five major soldiers, or 38 minor and 12 major soldiers. Five samples per run verified the requested populations and 50 active worker/soldier bodies. The queen and king are separate.

The fixture uses four known dry tufts, a dug nest and prepared foraging tunnels. The test clock holds midnight. The simulated observer stands 20 blocks from the nest. Each fresh accelerated GameTest server ran an empty arena followed by the colony, with 600 settling ticks and 2,400 recorded ticks for each. The world seed was 0. The colony decision seeds were 42, 73 and 109, with three pairs per seed. The first population alternated across pairs. Arena coordinates, individual insect randomness and machine background load varied. The first pair preceded a session break. The runs are comparisons on this machine, not deterministic replays or a frame-rate test.

| Measurement | 200 workers, 20 soldiers | 200 workers, 50 soldiers |
|---|---:|---:|
| Median tick, ms | 1.187 | 1.268 |
| 95th percentile, ms | 2.500 | 2.938 |
| 99th percentile, ms | 4.110 | 4.548 |
| Worst tick across all runs, ms | 80.441 | 66.309 |
| Ticks over 50 ms out of 21,600 | 3 | 3 |
| Cuts including settling / accepted deposits | 72 / 72 | 72 / 72 |
| Median ticks from cut to deposit | 269 | 270 |
| Recorded nurse feeds to queen / larva | 1 / 0 | 0 / 0 |

The first three rows are medians of nine run statistics per setup. Compare each run with its partner before taking the median difference. **The 50-soldier setup's 95th percentile was higher in eight of nine pairs. The median paired difference was +0.144 ms**, ranging from −0.101 to +0.472 ms. Median empty-arena p95 was 0.381 and 0.372 ms respectively. One recording-off control at 20 soldiers gave p95 2.595 ms versus 2.500 ms with recording. One pair cannot establish recording overhead.

All 144 deposits occurred inside the measured windows. Some cuts occurred during settling. The trace matched every deposit to a preceding cut by the same worker. A fixed patch with eight harvested pieces per run limits what this proves. It cannot establish production over full days, survival during shortages or the meal cost of 30 extra soldiers. The only 18 reported search failures across these runs came from one 20-soldier trial, seed 109 repeat three. This includes setup. Preserve that trace.

**Investigate spikes separately.** The worst tick was server tick 6000 in all 18 measured colonies. The bundled Minecraft server starts its autosave countdown at 6000 and includes saving before it records that tick's duration. Keep the samples. The timing is consistent with scheduled saving but does not isolate its cost. Empty windows ended before tick 6000. Extend an empty reference across that point before blaming colony activity.

### Feeding cross-check

The separate existing garden test passed at tick 27,813. It started with six workers and finished with nine. The probe observed 23 queen feeds and 21 larval feeds. This scene accelerates laying with a full-size queen and includes mixed plants, hay and loose items. It verifies the counters and existing growth loop independently of the soldier comparison. It recorded 64 clipping actions and 72 accepted storage actions. Those events do not identify unique items in this mixed scene. The test's own final accounting for stored, eaten, crumbled, carried and loose material passed, but the trace does not attribute every extra storage action to a source.

## Evidence and next work

The isolated worktree is `C:/Users/jfena/.codex/worktrees/termite-phase0`. The archive includes the diagnostic patch against 63128a5f, raw timing and event data, original test snapshots before and after the deposit, test logs, the analysis scripts and a PowerShell runner. The counters observe successful live goal actions. Distant ledger credits appear separately. No path selection, raid balance, population policy, migration or saved format was changed. These changes are experimental and uncommitted.

For a repeat, extract the data under a separate checkout, apply the patch and use `build/phase0/repeat.ps1` with a fresh run name. The saved branches use `-From save2` for the carrier and `-From restore1` after deposit. The analysis scripts read the original numbered population runs. Test tick numbers are local to their scenario. Event CSV files use server ticks.

**Phase 0 remains in progress.** The next priority is a connected detour with a nurse active, followed by a carrier and nest in different chunks. Use the moving-clock growth trial for care and a pre-emergence save. Daytime queen attendance and a longer empty-server comparison across autosave remain open. Keep the [save compatibility checkpoint](Rollout.md) before any gameplay change.
