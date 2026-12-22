# Phase 4 • The carried tenth egg

14 December 2026 • Isolated worktree on `codex/termite-phase4` • [Cumulative patch from 82f32361, worlds and logs](phase4-eggs.zip) • [First checkpoint](Phase-4-first.md)

In trial colonies the nurse now takes custody of the egg. The colony saves one record per occupied carrier, including the brood ID, path and remaining incubation. The worker keeps its normal load flag. Placing the egg, dropping it or folding the carrier into distant simulation releases the record. If a loose egg has no path yet, its first pickup uses its original entity UUID and leaves that choice open.

**Trial choice.** Incubation pauses in transit and resumes when the egg is set down. An egg that never began incubation still needs a suitable resting place. This is a timing choice for testing. Existing ordinary saves use the flag-only transfer.

## What passed

- The test placed nine eggs, then displaced a founding egg with 600 ticks left and explicitly gave it to a minor. Pickup kept the colony at ten. A second pickup failed. The queen could not lay an eleventh egg.
- Three fresh GameTest servers ran pickup, autonomous delivery and verification. At game times 33 and 116 the snapshots recorded the same carrier and brood ID. After the second restart and another 100 ticks the colony still had ten young. The female minor egg had 457 ticks left. The delivery check used a controlled pickup and disabled competing workers.
- A blocked spot kept the egg in the jaws. Paralysis or carrier death left one loose egg. Folding a carrier into simulation produced one saved egg with its remaining incubation. Twelve controlled handoffs held one claim throughout. An uncommitted loose egg retained its identity without taking a worker path.
- A simulated male major at the worker cap waited through a soldier shortage, then emerged into the first free slot.
- The 16-test regression run and five focused tests passed, with three overlapping tests. The Gradle build passed. The three-server replay was separate.

## Replay

Run in the Phase 4 worktree using PowerShell. The script creates disposable shards under `build/egg-trip`. The archive also contains the two checkpoint worlds.

```powershell
.\tools\termite-egg.ps1
$env:ANTCOLONIES_TESTS='trialtenthegg,trialfirstfive,thefoundingbatchgrows,afoundingtermitepair,termitenestlifetests'
.\gradlew.bat --offline --console=plain runGameTestServer
```

## Remaining work

Observe unassisted pickup in the founding chamber and the handoff from king to nurse. Check mid-molt restarts, the reverse mix and loss of the last cutter. Visible stages, later brood paths, job preferences and the playable founding scene remain open. No owner playtest is recorded here.
