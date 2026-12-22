# Termites 2.0 contributor guide

This is an isolated snapshot of the development branch. Read BASE.txt for the exact revision. The owner's current task defines scope. Do not assume that the next roadmap milestone has been authorized.

## Start here

1. Read docs/projects/termites-2/README.md, then Rollout.md. Follow the links to the designs for your task. Preserve the difference between owner decisions, proposals and implemented behavior. These are live Astra Markdown snapshots. Historical checkpoint ZIPs and external artwork are excluded.
2. Read docs/termite-sandbox.md for what the player can actually do. Check Phase-3-resume.md and One-trip.md before modifying colony behavior. For founding, start with Nursery.md, Royal-pair.md and First-workers.md. Compare the current source with older experiments.
3. Reproduce the baseline before editing. Write down the player action, the invariant and how to measure failure. For each fix, capture the failure before the fix and run the same check afterward.
4. When splitting the work, give each contributor the identical base revision and one set of files to own. Agree who owns the shared colony data and who owns integration. Review tests against the original requirement independently of the implementation.

## Code map

- framework/src/main/java/com/antcolonies/colony handles identity, population, food knowledge, claims and storage. Shared behaviors must keep working for ordinary colonies, Matabele and older saves.
- framework/src/main/java/com/antcolonies/entity/goal contains scouting, harvesting, returning and depositing. Inspection reads these goals without changing them.
- savanna/src/main/java/com/antcolonies/savanna/sandbox owns the fork, server commands, reset, session data, experiments and inspection. Keep changes to the dedicated world and scene UUID. Preserve old-format records and unrecognized saves.
- Adjacent client, colony, entity and gametest folders contain the launcher, overlay, termite systems and tests. Use the sandbox for observation. Day/night, gallery switches, initial ages and active bodies can change what the player sees.

## What the tests establish

- sandboxForkAutonomous leaves the workers free to find either patch. Two deposits demonstrate continued work. A major can discover food independently.
- sandboxForkRecruitment isolates one source and holds competing workers. It follows one minor's private discovery, the report, a specific major's claim, cut, confirmation and deposit. Keep both tests. Neither replaces the other.
- sandboxForkReset checks the selected trial, a victim's dropped forage, an identical unrelated item and unrelated world content. Keep unmarked items safe. Check stale members after unload and legacy saves when changing the session.
- The three-process trip test reopens a real save twice. A single in-memory data round trip cannot prove cargo continuity.
- Normal observation freezes gallery expansion and hidden travel. Use the existing hidden carrier tests separately. A server test cannot establish rendered clearance, visual readability or owner approval.

## Run checks

Use Java 21 and the included Gradle wrapper. The first run needs dependencies or a populated local Gradle cache. Add --offline only when the dependencies are available. In PowerShell from the extracted project root run

    .\gradlew.bat --console=plain :framework:test :savanna:test
    $env:ANTCOLONIES_TESTS = 'termitesandbox,trial,TermiteTunnelTests,=termitesWalkUpAndDownRampsWithoutClimbing'
    .\gradlew.bat --console=plain -PtestShards=1 "-PtestShardsFolder=build/review-$(Get-Date -Format yyyyMMdd-HHmmss)" runGameTestShard1
    Remove-Item Env:ANTCOLONIES_TESTS
    .\tools\termite-sandbox-trip.ps1

The last script uses cached dependencies. It creates disposable shards in build/plot-trip. On Linux use ./gradlew for the module tests and Gradle GameTest task, with ANTCOLONIES_TESTS set in the shell. Verify the expected test names and count in the logs. Zero tests is a failure even when Gradle succeeds. This compact kit excludes unrelated repository-wide content checks and their inputs. The integrator runs the full build in the original development worktree.

## Return the changes

Keep this folder isolated from real worlds. If returning a Git patch, initialize a local repository in a fresh extraction and commit the unchanged baseline first. Stage only intended changes including new files and export a binary-safe diff against that baseline. Return the base revision, patch, changed files, test names and counts, observed failures, fixture restrictions, and any checks you could not run. Separate player feedback from automated results. Do not include caches, tokens, game directories or private saves. The integrator verifies the patch in a separate checkout before touching the player's preview.
