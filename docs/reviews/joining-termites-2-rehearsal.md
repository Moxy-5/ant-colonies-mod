# Rehearsal: joining Termites 2.0 with `master`

A trial, 22 December 2026, on the branch `claude/join-rehearsal-874254`. **Nothing was merged into `master`, and this branch must not be:** merging it would be the real join.

- `master`: 94c989e50 (with the half-tunnel notes and films, 825c2837f; no game code in those)
- Astra: `origin/codex/termite-repairs` at c6bb58a5c, which already holds Phase 8 and the Phase 7.1 repairs
- Astra's starting point on `master`: 63128a5fe

## In short

- **It joins and compiles, and `./gradlew build` passes** (savanna: 412 unit tests, 5 of them skipped), after two text clashes and seven one-line fixes.
- **The game tests show nothing broken by the join.** 258 of 259 required termite and Matabele tests pass, and all 83 of Astra's own that were run. The one failure is one test disturbing another, from code `master` already has (see Tests).
- **After the join an ordinary world still has the old termites.** Termites 2.0 only runs in colonies made by `/termites trial`, and that command only works in Astra's separate sandbox game. Turning it on for everybody is a step of its own (question 1).
- **The Matabele do change for everybody:** how scouts search, and who is taken and counted on raids.
- **The unfinished drying work in `C:\Ant Mod` does clash**, though git reports nothing. The fix is known (below).

## The real join, step by step

1. **Finish the drying work first:** commit it to `master`, or decide it waits. Agree with Astra that nobody changes `Nest`, `DigGoal`, `Mound` or `RaidDefence` during the join.
2. `git fetch`, and make a copy with a branch from `master`.
3. `python tools/join_termites.py 63128a5fe origin/codex/termite-repairs` (the script is on this branch). It prints a commit that holds only Astra's own changes in `framework` and `savanna`, with `master`'s line endings. A plain merge of the two branches clashes in 4,968 files, because they share no history.
4. `git merge --no-ff --no-commit <that commit>`.
5. Settle the clashes as in the next section. If Astra's branch is still at c6bb58a5c, the settled files can be taken from this branch.
6. Bring the build part: `git diff --ignore-cr-at-eol 63128a5fe origin/codex/termite-repairs -- build.gradle .gitignore`, turned to `master`'s line endings, then `git apply --3way`. Without it the sandbox game cannot be started.
7. Commit, then `./gradlew build`. Two of `master`'s own checks fail; mend them as below, and build again.
8. If the drying work is in, mend its three places.
9. Run the tests: the same categories as below, before and after.
10. Bring over what lies outside the two folders, if wanted (question 5).

## What clashed, and how it was settled

276 of Astra's files really differ: 186 new, 90 changed, none deleted. `master` had changed 17 of the 90 too; git joined 15 of those by itself, and they were read through.

| Place | `master` | Astra | Settled |
|---|---|---|---|
| `SavannaTests.java`, the `legs` line | moved the `body` line next to it | added `TermitePassageTests` | both kept |
| `SavannaTests.java`, before `away` | shortened a comment | added the category `termitesandbox` | both kept |
| `TermiteAlarmTests.java` | deleted `foragersHurryInThroughAYoungMoundsOpenShaftAtAFoe` as flaky | turned it into two tests that share a scene | the deleted one stays deleted; Astra's `trialCrowdAlarmAtOpenShaft` and the scene are kept |

None of the other 123 tests `master` deleted came back.

**Rules `master` made after Astra started.** The build stops on both:

| Rule | Places | Fix |
|---|---|---|
| Ask `LandReady` whether land is loaded, never Minecraft (it can freeze the game) | `Brood.completeLineageCensus`; `Phase8Development`, 4 places; `Phase8ResetFenceReplayTests` | `LandReady.box` and `LandReady.at` |
| Ask `GroundTop` for the ground (Minecraft's own answer can be a tree's crown) | `TermiteSandboxCommands.start` | `GroundTop.y` |

**The drying work.** Tried on a throwaway copy of the joined code: no text clash, but five compile errors in three places.

| Place | Why | Fix that compiled |
|---|---|---|
| `MoundPieceBlock` and `TermiteMoundBlock` | both sides added a method `onRemove`, in different spots | one method that does both: `MoundDrying.removed(...)`, Astra's `TermiteSandboxSession.moundRemoved(...)` when the block is another one, then `super` |
| `Phase6MoundBuildTests`, line 515 | uses `Mound.dryForTests`, which the drying work removes | `MoundDrying.passForTests(level, cap, 24000L * 14L)` |

`Mound.java` itself joins cleanly. With these fixes the code compiled and the mound and drying unit tests passed; no game test was run with it.

## The files other sessions work in

| File | Changed by Astra? |
|---|---|
| `InsectModel`, `BodyLanguage`, `AntRenderer`, `RescueGoal`, `AntPathFinder` | no |
| `SavannaClientEvents` | one line, the winged termite's drawing. The bundle fix (1606e133a) joins cleanly |
| `AbstractAntEntity` | 12 small spots: carried eggs, death, falling paralysed, being carried off, the founder's digging clip (around lines 3400 to 3445) |
| `AntNavigator` | 2 spots, a short reach down a wall (around lines 1370 to 1400) |

The branches of the bundle, cube and fitting-rules sessions were joined with this result on paper: no clash. The legs and walking sessions had committed nothing yet. The legs session should keep clear of the spots in the last two rows.

**For the half-size tunnels:** Astra's `Nest` and `DigGoal` changes join cleanly, because `master` never touched those files. Most of them work only in Astra's trial nests, so the new digging has two paths to serve.

## Tests

Run on 22 December 2026, on a busy PC. "`master`" is 94c989e50.

| Check | `master` before | Joined |
|---|---|---|
| `./gradlew build` | passes | passes, after the fixes above |
| `legs,body,mound,hills,soldiers,raids,replays` | all pass but two raid tests (open bug 635, "4 raiders went for one termite at once") | all 127 pass, those two included |
| `replay_bug350_stuck_on_nest_mound` (optional, does not count) | fails | fails the same way |
| `termitefood,colony,away` | all pass | 131 of 132 pass; the one failure is below |
| Astra's own: `phase5garden,phase5nutrition,phase5recruit,phase5scope,phase6build,phase6geometry,phase6nest,phase6scope,phase7defense,termitesandbox` | do not exist | all 83 pass |

Bug 635 comes and goes on `master`, so two passes here do not show that the join mends it.

**The one failure is not the join's.** `aMisspeltKeyInASpeciesFileIsFoundAndTheShippedFilesHaveNone` complained about a key `castes` in the termites' file. No such key is there. Another test, `aColonyThatCannotBeReadIsKeptAndABrokenSpeciesFileKeepsItsNumbers`, reads a made-up file with that mistake, and `SpeciesProfiles` remembers it for the rest of the server's life. `master` holds the same code; there the two tests happened to run on different servers. On the joined code it failed when it ran after that test, and passed when run alone. (That it can fail on `master` too is read from the code, not run.) The mend, on `master`: `readForTests` puts the remembered list back afterwards.

**Not run:** the game itself with a player, the sandbox game, Astra's categories `phase5player`, `phase6player`, `phase6perf`, `phase6replay`, `phase7raid`, `phase7majorreplay`, `phase7performance`, and the 52 classes without a category (question 3).

## Questions for Astra

1. **When does Termites 2.0 become the ordinary termites?** Everything hangs on `colony.version() == TERMITE_TRIAL`, and only the sandbox makes such colonies. Should new colonies get it, and what happens to colonies in saved worlds?
2. **The shared code names a species.** `framework`'s `Phase6NestTrial` holds `"antcolonies:macrotermes"`, and `Nest` has over a hundred lines called `phase6`. The rule is that the framework knows no species. Will you move that into the termite profile, before or after the join?
3. **Tests without a category.** 52 of your test classes are in none, so they run only in a full run. Which belong in `colony`, `away` and so on, and which can go? `master` now aims for about five tests for a new thing.
4. **Tests that need a script.** Several fail or do nothing unless started by a `tools/termite-*.ps1`. They need a category that never runs by itself.
5. **What else should come along?** Outside the two folders: `Play Termites.cmd`, `Play Termite Defense.cmd`, 23 scripts, the `docs/termite-*.md` guides, `docs/projects/termites-2` (83 files, 5 MB) and an `AGENTS.md`. Proposal: the launchers, scripts and guides yes; `AGENTS.md` no, as it is written for the snapshot.

## Questions for the user

1. **May the Matabele changes come in with the join?** They change ordinary worlds: a scout remembers its last three empty directions and avoids them, turns back when it makes no headway, and only termite workers count as a reason to raid (before, a king or queen in the open did too).
2. **Join now, with the new termites asleep, or wait until they are ready for ordinary worlds?** Recommended: join now. The old termites carry on, and every week apart makes the join harder.
