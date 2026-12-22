# Phase 2 · Unfinished journeys

[Project index](README.md) · [Rollout](Rollout.md) · [One trip](One-trip.md) · [Patch and logs](phase2-journeys.zip) · 13 December 2026

## First trial

The isolated worktree at `C:/Users/jfena/.codex/worktrees/termite-phase2/Ant Mod` on `codex/termite-phase2` carries forward the uncommitted [Phase 1](Phase-1.md) changes on 63128a5f with that revision's assets. The playable checkout was at 209bbf6c with local worker artwork when this started. No integration, migration or default opt-in.

Version 1 saves private plant locations by finder UUID. The ordinary population swap skips pending finders. During absence a loaded carrier can stay real, a frozen one waits for its chunk and a hidden one retains its route and body. This is a provisional implementation choice. A worker can report on the existing inside-nest check and deposit through the existing goal. Death and capture clear private finds. No new worker forms or recruitment.

## What passed

The offline build passed with 164 framework and 220 Savanna unit tests passing and three skipped. After adding the hidden case the final GameTest run compiled the updated tests and selected three of 870. All three passed.

- The first trial placed a worker beside hay and supplied a piece of forage separately. The test saved its body, simulated unloading, reloaded the colony from NBT and forced absence with 40 ticks of grace. At tick 120 the find was still private and neither food nor the pending ledger had increased. The same worker returned carrying the piece, reported the hay and ended empty with one extra stored unit.
- The second used an injected two-cell hidden route with an open roof and supplied forage without a hay discovery. The saved trip survived absence past its arrival time. The original worker reappeared carrying the piece and ended empty with one extra stored unit. Both trials checked total workers and zero workers converted to numbers at the final observation.
- The existing unversioned frozen-insect control still folded its workers and reconciled on return.

## What remains

**Update** · [Distance, restart and both reload orders](Phase-2-distance.md) have now passed for the original cut. The paragraph below describes the first fixtures.

These fixtures use an in-memory reload, an accelerated forced absence and a supplied item. They do not measure a real cut, continuing risk or travel for frozen bodies, or a second credit after the observation window. Next replay the [Phase 0 early credit](Phase-0-continuity.md) with normal distance and grace, then test actual chunk orders, restart, population pressure, a finder without cargo, death, capture, and repeated interruption. Verify sustained conservation and bound stale private records. The final distant travel model remains open.

To replay in a clean disposable checkout of 63128a5f, apply `trials.patch`, place `TermiteSaveTests.java` beside `TermiteAwayTests.java` and `termite-phase1.ps1` under `tools`. The archive includes both phases. Run from the checkout root with a fresh output folder.

```powershell
$env:ANTCOLONIES_TESTS='=trialHiddenCarrierKeepsGrassUntilReturning,=trialFinderKeepsGrassUntilReturning,=aTermiteColonyAwayFoldsItsFrozenInsectsIntoTheNumbersAndPutsThingsBackOnReturn'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/trips2 runGameTestShard1
```
