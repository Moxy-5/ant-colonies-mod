# Phase 0 • First measurements

13 December 2026 · [Index](README.md) · [Rollout](Rollout.md) · [One-trip protocol](One-trip.md) · [Evidence bundle](phase0-first.zip)

**A failed search hid an uncut tuft from a second forager until tick 400 in both directions.** Cancelling a successful search left the tuft available immediately. This justifies testing a narrower failure rule after the save checkpoint. Keep the shared cutting limit, harvest rest and protection against repeated searches. No gameplay change has been made.

## Control build

- Isolated worktree at `C:/Users/jfena/.codex/worktrees/termite-phase0` on `codex/termite-phase0`, based on `63128a5fe53bd15af383e5639f3edf38a4b9c379`. The control used the committed code and assets. The playable checkout's local worker art and client changes were excluded. No existing world was opened.
- Windows, i9-10900KF, 20 logical processors, Java 21, NeoForge 21.1.256. Headless GameTest, offline Gradle build. Framework passed 164 unit tests. Savanna passed 220 with three skipped climb and badger survey tests. All 16 selected GameTests passed, covering both founding cases, seven nest-life and seven raid-defense checks.
- Watched founding samples at ticks 8,000, 8,400 and 8,800 showed one, three and five workers. The test also required the entrance to open. The away test passed independently. These are sample points, not exact emergence times or evidence of a successful first meal.

## A single tuft

The diagnostic in TermiteStressTests uses the real clipping goal. At midnight, two old foragers start four blocks to either side of a known dry tuft. Two young workers allow the normal job allocator to assign two foragers. For this isolation check the other workers are held still and rotating galleries are disabled. The first forager claims the tuft. Enclose it in stone or leave its route open, attempt the route, then stop the goal to release the claim. Check selection for the second worker without allowing harvest until tick 401 after the attempt.

| First attempt | Before | +0 | +399 | +400 | +401 | Cut / deposit, test ticks |
|---|---|---|---|---|---|---|
| West enclosed | Yes | No | No | Yes | Yes | 629 / 857 |
| East enclosed | Yes | No | No | Yes | Yes | 639 / 875 |
| West open, cancelled | Yes | Yes | Yes | Yes | Yes | 601 / 829 |

All three had zero cuts and available storage during the probes. After release, each ended with one cut, the carrier empty, one stored unit and one fresh layer in a single bed. At 20 ticks per second the exclusion lasts 20 seconds of game time. The deliberately held worker makes these delivery times unsuitable for measuring lost throughput. This isolates selection. The connected fork with a detour, active nursing and normal gallery rotation still needs its own trial.

The first scratch fixture registered a tick watcher inside a delayed callback and crashed its disposable test server. The next assigned builder-age workers and failed before the claim. Moving the watcher to setup and using the age-test roles corrected those fixture errors. Neither counts as a gameplay regression.

## Timing dry runs

One accelerated GameTest per server, world seed 0, colony dice reset to 42 at population setup, separate arena coordinates. Empty arena first, then a dug nest on the same ground with four known tufts, royal pair, 200 workers, 15 minor and five major soldiers. Worker ages were 60 at 1,000 ticks, 70 at 100,000 and 70 at 210,000. Normal body cap, simulated population viewer 20 blocks away, fixed noon or midnight, rain off. Both runs sampled 50 active caste bodies at all five population checks.

Each window has 600 settling ticks followed by 2,400 consecutive whole-server tick durations in milliseconds. Nearest-rank percentiles. These are preliminary measurements with startup and ordering effects. They cannot establish player frame rate or sustained production.

| Scene | Median | p95 | p99 | Worst | Over 50 ms |
|---|---:|---:|---:|---:|---:|
| Empty, day | 0.261 | 0.421 | 0.543 | 5.463 | 0 |
| Colony, day | 1.293 | 2.815 | 24.461 | 59.569 | 1 |
| Empty, night | 0.286 | 0.457 | 0.559 | 5.675 | 0 |
| Colony, night | 1.361 | 2.961 | 4.878 | 55.695 | 1 |

Day peaks occurred at server ticks 3847, 6000 and 3772. Night peaks were at 6000, 4621 and 4661. The repeated tick 6000 warrants checking server-wide work before attributing that spike to termites. Across all 60 performance windows per run including setup, 44 of 64 daytime failed searches were attributed to StandByQueenGoal. Night logged zero failed searches. No causal claim about spikes yet.

Food was zero at every sample in both runs. Sampling the balance cannot measure successful transfers. Keep these runs as setup evidence only. Do not accept an idle colony as the throughput reference.

### Follow-up with access prepared

A separate night run pre-dug the planned foraging tunnels and logged additional diagnostics. Exits rose from one to three. The five food samples were 0, 3, 5, 8 and 8. This proves a productive setup is possible. Arena position and instrumentation also differed, so the cause of the original zero balance remains open. The per-plant cut counter resets on depletion. Never sum its snapshots as throughput.

The colony median was 1.478 ms, p95 2.909 ms, p99 4.988 ms and worst 43.398 ms. No ticks exceeded 50 ms. The corresponding empty p95 was 0.445 ms. The three largest colony samples were ticks 6000, 3661 and 4161.

## Repeating the work

The archive includes the fixture source for the test branch, control build and test evidence, six server logs and raw timing CSV files. The original day and night runs predate the extra exit, job and cut diagnostics. Run one test at a time in the isolated worktree. Use a fresh output name for each run. The timing test writes phase0.csv in its server directory.

```powershell
$env:ANTCOLONIES_TESTS = 'stressPhaseZeroFork'
$env:TERMITE_BLOCKED = 'east'  # east or west
$env:TERMITE_ACCESS = 'closed' # closed or open
.\gradlew.bat --offline -PtestShards=1 -PtestShardsFolder=build/phase0/repeatEast runGameTestShard1

$env:ANTCOLONIES_TESTS = 'stressPhaseZeroTiming'
$env:TERMITE_TIME = 'night'    # night or day
$env:TERMITE_SOLDIERS = '20'
$env:TERMITE_TUNNELS = 'dug'   # leave unset for the first setup
.\gradlew.bat --offline -PtestShards=1 -PtestShardsFolder=build/phase0/repeatNight runGameTestShard1
```

**Phase 0 remains open.** Add accepted-deposit and feed counters with an overhead comparison. Check the connected fork and interrupt a marked journey across hidden travel, full restart and distance using [the protocol](One-trip.md). Keep a pre-emergence world copy for those trials. Establish a reproducible productive reference before repeating the [paired protocol](Performance.md#first-comparison) with multiple seeds, reversed order and the 200/50 population control. Investigate daytime queen attendance and server tick 6000 separately. No changes to pathfinding, migration or normal gameplay yet.
