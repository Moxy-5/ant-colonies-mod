# Phase 4 • Royal care

15 December 2026 • Isolated trial on `codex/termite-phase4` from `82f32361` • [Cumulative patch, checkpoints and logs](phase4-royal.zip) • [Previous checkpoint](Phase-4-eggs.md)

## Behavior in the trial

The king checks founding brood in the royal room. He approaches an isolated incubating egg, pauses facing it, carries it and sets it down next to another member of the clutch. He leaves grouped eggs where they are. The same saved brood record follows the king through pickup, placement, death or distant simulation.

The king keeps inspecting the young while the minor is elsewhere. A minor assigned to nursing has to reach the brood and stay in contact to take over. After that contact the king stops visiting the clutch and resumes his ordinary place beside the queen. This handoff survives a save. Inspection adds no food. The founding allowance skips a larva with an active nurse claim or one just fed in the same tick.

## Design choices to review

The [royal-pair direction](Royal-pair.md) calls for trying one egg. This implementation limits gathering to one pickup per colony, considers an egg isolated if it has no other founding young in the eight neighboring floor cells, and uses eight AI updates of contact. It uses the existing look, movement and load rendering. There is no dedicated antenna-touch animation. The first successful handoff lasts for the colony's lifetime. Recovery after the loss of a nurse may need different behavior.

## Evidence and limits

All 23 selected GameTests and the full build passed in the combined run. A prior chamber run hit missing classes during an overlapping build. The isolated rerun passed both chamber checks.

- In the controlled fork chamber the test supplied five eggs, held competing workers still and moved the minor out and back. The king found and moved the edge egg himself. In the combined run he placed it at game tick 287, inspected brood at 627 and yielded at 678. He did not resume inspecting over the next 120 ticks. A second test left an intact clutch in place.
- The death check found one loose egg with the original ID and incubation progress. The away check held the king still and switched the colony to simulated care during transit. Five young remained on return. A separate test exercised the feeding reservation and same-tick meal guard directly.
- Three fresh server processes checked autonomous pickup, delivery after restart, then verification after a second restart. The same king and the same female minor egg were recorded at pickup and delivery. The last check found five young and 959 ticks of incubation remaining. This replay used controlled egg positions and paused the carrier at save boundaries.
- Separate founding tests cover digging, sealing, adult mix and opening the exit nearby and while away. Those tests do not assert that the random clutch layout requires a carry or that a naturally emerging nurse completes the handoff.

## Replay

From the Phase 4 worktree run the commands sequentially so a recompile cannot replace classes beneath a running server.

```powershell
.\tools\termite-egg.ps1 -Royal
$env:ANTCOLONIES_TESTS='trialroyal,trialtenthegg,trialfirstfive,thefoundingbatchgrows,afoundingtermitepair,termitenestlifetests'
.\gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/royal-repeat runGameTestShard1 build
```

## Still open

Follow the first naturally emerging workers into their jobs, including a major emerging first, the reverse mix and loss of the only cutter. Test a mid-molt restart, review physical spacing and antenna contact in the client, then add the playable founding scene alongside the existing fork. The first garden meal and mature royal interactions have not been demonstrated here.
