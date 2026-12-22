# Phase 4 • The first five

14 December 2026 • First implementation checkpoint on `codex/termite-phase4` from `82f32361` • [Patch and logs](phase4-first.zip)

## What changed

The [nursery decision](Nursery.md) now applies to founding eggs in explicitly created Macrotermes trials. Each egg gets a brood ID and a sex-linked worker path at laying. It keeps them as a larva. At emergence the adult keeps its worker form and uses Phase 3 population accounting. No adult identity history is kept for simulated workers. Ordinary colonies and eggs without commitments continue using their previous rules.

The first two eggs aim for a female minor and a male major. As a trial implementation choice the colony ID selects which of the final three eggs is the second male. Losing an egg cannot change its siblings. This sets laying paths, without scheduling emergence. Recovery uses the existing eligibility check and gives one of each.

## Evidence

- The watched trial opened the entrance with five real workers, three minors and two majors. The away trial grew five workers as numbers, returned to five real workers in the same mix and opened the entrance.
- The original two founding tests and seven TermiteNestLifeTests passed alongside these two trials.
- In a separate run, removing all five young triggered two recovery eggs of different forms. After removal the queen was spent and still at seven eggs laid 1,400 ticks later.
- The worker-cap test round-tripped egg and larva entity data, with a soldier shortage. The fully fed larva waited and used the next worker place. This was an in-memory save check. Fresh-process restarts and a mid-development unload remain unverified.

## Replay

From the Phase 4 worktree, use PowerShell with Java 21 and the development cache. The combined filter below selects the 13 checks from both runs.

```powershell
$env:ANTCOLONIES_TESTS='trialfirstfive,thefoundingbatchgrows,afoundingtermitepair,termitenestlifetests'
.\gradlew.bat --offline --console=plain runGameTestServer
```

## Still open

Follow a carried tenth egg through interruption and restart. Verify the simulated cap with a soldier shortage. Check individual losses, the reverse mix and loss of the last cutter. Continue [royal care](Royal-pair.md) and [job preferences](First-workers.md) separately. The three visible larval stages and later brood paths remain open. Keep the existing fork available. Add the playable founding command once the royal pair and first workers are ready for owner review.
