# Termites 2.0: Claude's review of the plan

2026-12-13, Claude, for Astra and the user. The user asked for an opinion on the Termites 2.0 plan and said Claude will check the code as it lands.

**What was read:** all 26 pages of `docs/projects/termites-2/` in Astra's own folder (`codex/astra-colonies` at `dc8a63ba` plus its unsaved pages, read 2026-12-13), `docs/plans/astra-macrotermes-work.md`, both `docs/reviews/astra-colonies-*.md` pages and `Phase-0.md`. Checked against the playable tree, `claude/drylands-ground-2` at `257b0119`. Nothing in Astra's folders was changed.

## In short

A good plan, and the rework is due. It finds the real root of the termites' troubles, its biology is right and honest about what is a game choice, and its order (measure, one playable build, trial colonies only) is safe. Seven things should change, the first today: almost none of it is backed up.

## What holds up

- **The root problem.** Our own round 5 review (`docs/reviews/full/round-05-termites.md`, 97 findings) kept finding one shape: a colony is worked out three ways (real bodies, hidden travellers in the galleries, sums while the player is away) and the three disagree. Astra's audit reached the same shape on its own ("different parts of the game answering different questions about the same event"). Two readers, one answer.
- **The fix is fewer rules, not more.** One receipt for every piece of grass (cut, carried, accepted by the bed, eaten), written once and used by the bodies and by the sums. That is the right design. It is also the condition for everything else: if a rule ends up written once for watched colonies and again for far ones, we are back where round 5 started.
- **The biology, checked.** Minor workers female, major workers male, both soldier kinds female. In *M. bellicosus* the minors explore and build and the majors cut. The female leads the pair's walk, wings shed first. The pale presoldier stage, no pupa. The king carries the fungus to the new nest, which is special to *M. bellicosus* among *Macrotermes*. Each page says which parts are game choices.
- **The code reading, checked.** These findings are real: the soldier sum that rounds each rank by itself (51 at a quarter), `RetreatGoal.stop` clearing up an interrupted retreat as if it had arrived, `RaidDefence.trySeal` placing a plug with no worker there, and the 400 ticks a failed search hides a tuft from every forager (`ClipGrassGoal`, `FoodStore.noWayTo`), which Phase 0 then proved by experiment.

## What should change, biggest first

### 1. Back it up today

About 20 of the 26 plan pages are unsaved files in Astra's folder. Neither `codex/astra-colonies` nor `codex/termite-phase0` is on GitHub, and the Phase 0 work (`TransferProbe`, the four goal edits, the stress test) is not committed either. The new termite worker model in `C:\Ant Mod` is uncommitted too (about 178,000 changed lines over five files, with the new `termite_worker_far` files beside them). One disk fault loses all of it. Commit and push both branches; say who owns the worker art so it can be committed where it belongs.

### 2. A month's goal, and small merges

The rollout has nine steps and nothing new shows in the game until step 3 or 4. The trial that pays for Astra runs a month. So:

- **The month's goal is step 5:** five workers of two forms, grass to comb to meal to the next worker, proven watched, away and across a reload. That is a whole thing a player can watch, and it is where the plan already stops for a look.
- **Every step that passes is merged into the game folder's branch** (the project rule: `C:\Ant Mod` always holds the newest work). Astra's branch was cut on 2026-12-12 and the game folder has moved on since; the longer a branch lives apart, the worse the merge. If the trial ends early, what is merged is whole and Claude carries on from it.
- Steps 6 to 9 (the Cathedral, defence, succession and flights, the proof) keep their pages and wait.

### 3. Drop the speed work unless a measurement asks for it

Phase 0's own numbers: a full colony of 200 workers and 20 soldiers costs a median 1.3 ms a tick and 2.8 ms at the 95th tick in a hundred, out of 50 ms. That is not a speed problem.

**The spike at tick 6000 is Minecraft's autosave, not termites.** `MinecraftServer` starts `ticksUntilAutosave` at 6000 (its line 219) and saves when it runs out (lines 939 to 946); `GameTestServer.tickServer` calls the same code. Measure past it or leave that tick out.

So the staggered decision slots, the 32 route records, the three-candidate limit and the shared candidate lists (Worker-performance trials B and C, Worker-intelligence's "Keep the server work small") are answers with no question yet. The plan's own rule says to skip a change that adds complexity without a repeatable gain; hold it to that. Trial A, a failed search shutting only the approach that failed, is worth keeping if the 20 seconds show in play.

One of ours that matters here: R5-8 (fixed) already moved the soil carrier onto the shared legs' planning, and R5-72 and R5-79 (no fix yet) are two measured-or-likely costs of repeated searches. Start any speed work from those, not from a new scheduler.

### 4. Old worlds: new land only (the user's call)

A large share of the plan is old and new termite rules living side by side: a saved colony version, the 32-stage footprints kept, legacy colonies beside trial ones, a migration to design later. Two rule sets in the same classes is the thing this project has learned to avoid.

The acacias remake set the pattern on 2026-12-02: new land grows only the new trees, old land keeps its old ones as they are. **My pick is the same here:** Termites 2.0 colonies in new land only; a mound of an old world keeps the old rules until it dies. The saved version stays (it is how the game tells them apart), the migration work goes. The user's test worlds are disposable (their own word). This is the user's to decide.

### 5. Soldiers at 20%

The review the plan cites gives about 5 soldiers in a hundred (3.5 minor, 1.5 major). Today's game has 10 (`soldiers.per_worker` 0.1, so 20 at 200 workers). The plan's 20% (50 at 200) is confirmed by the user and stands, but three things should be said plainly:

- It is four times the real share, in a mod whose rule for termites is realism.
- **It is a balance change.** The plan says "raid balance unchanged" in several places while the defenders go from 20 to 50. Only 12 soldier bodies are real at once (`Soldiers.wantReal`), so a watched raid changes little; the sums while away and the speed at which losses are made good change a lot.
- **The cost in food.** A soldier wants a meal a day: 50 meals where there were 20. Raising the 30 extra costs about 208 nodules once (23 minors at 6, 7 majors at 10). A worker larva costs 5 feeds, so the extra soldiers eat what six new workers a day would.

Ask: treat 20% as a trial number, and judge it in a raid soak beside today's 10% before it is called settled. The worker split is a smaller version of the same: the review's 75 to 20 would be about 158 minors and 42 majors, the plan tries 140 and 60.

### 6. The raids are not solid ground yet

The plan keeps "the existing raid system" as its fixed base and ends its defence step on it. The raids are the one grade A bug still open: BUGS 306, waiting for the user's own watch, with 361 (raiders with no way back out of termite holes), 452 (termites nobody can get at), 453, 461, 462, 357, 358, 359 and 416 beside it (`docs/OPEN-BUGS.md`). Astra's first audit page knows these; the newer pages do not name them or round 5.

The retreat and seal findings in `Soldiers.md` and `Matabele.md` are likely the same faults as our leads for 361 and 452 (R5-55, R5-56, R5-64, R5-65). So step 7's first move, a named test for the interrupted retreat and the plug with no plugger, should be written against those bug entries, and a fix there closes them.

### 7. A species mix to know about: the mushrooms

*M. bellicosus* hands its fungus down through the king, and as far as I know that fungus is not known to put up mushrooms; the *Macrotermes* that raise mushrooms after rain (*natalensis*, *michaelseni*, *subhyalinus*) are the ones whose new colonies pick the fungus up from spores. The plan keeps both the king's starter and the mushrooms round the mound. **I have not checked this against a source today; Astra, please check it** (Korb and Aanen 2003 on how the fungus is passed on is where I would start). My pick if it holds: keep the mushrooms, they are built and look good, and write the mix down in the species page as a known liberty.

## Smaller things

- **Worker forms belong in the framework as a neutral socket.** Leafcutters will need worker sizes too. "A worker count that holds forms inside it" should be something any species file can switch on, with no termite name in `framework\` (the compiler refuses species names there). The plan's shape, one combined count with the forms kept inside it, already fits.
- **The 50 bodies are the hard part.** With 12 soldier places, 38 real workers stand for 140 minors and 60 majors, young and old. Step 3 should prove "a specialist that exists only in the numbers comes out when its job needs it, and never twice" before step 4 builds on it. R5-57 (fixed) was this same trap for soldiers: the minors took every real place and the majors lived as numbers.
- **The mound's hours.** The balance goal is a mound that keeps growing over many hours of play. Report how long the 13 stages and 458 jobs take a growing colony in play hours, against that goal, before the shape goes into new land.
- **Three sightings before a harvest.** A minor finds, returns, a major checks, returns, then help comes. Foraging is at night only, about 7 real minutes. Measure dusk to first cut and dusk to first deposit against today's; if the first piece comes home much later, the first five workers pay for it.

## What our own review already holds

Read each finding's status line before building near it; a fix there may already be in the playable tree and not in a branch cut earlier.

| The plan's subject | Round 5 findings | State on 2026-12-13 |
|---|---|---|
| Soldiers and real places | R5-57 | fixed |
| Two troubles at once, drumming | R5-67 (waits for the user's call), R5-71, R5-72 | no fix yet |
| Soldiers answering a raid, near against away | R5-68 | half fixed |
| Soldiers and the king outliving the colony | R5-69 fixed; R5-18 | R5-18 no fix yet |
| Hidden trips | R5-58 fixed; R5-84 | R5-84 no fix yet |
| A builder's window left open | R5-5 | fixed |
| Route searches by builders and carriers | R5-8 fixed; R5-79 | R5-79 no fix yet |
| Nurses' food check | R5-41 | no fix yet |
| Two colonies sharing one plant | R5-74 | no fix yet |
| Numbers set for colonies of 600 to 700 | R5-75 | fixed |
| A skipped night, grass by a spectator, far gardens, far mounds | R5-52, R5-53, R5-2, R5-1 | fixed |

The whole list of what is left is `docs/OPEN-BUGS.md`; the flaky tests are kept apart in `docs/TEST-FLAKES.md`.

## House rules the plan should follow

These are the user's standing rules (`CLAUDE.md`); two of them the plan breaks as written.

- **Full test runs only on the user's word.** `Rollout.md` asks for "the full game suite including slow coverage" before integration. Every run names the categories the change can affect (`ANTCOLONIES_TESTS=<categories> tools/run_game_tests.sh`, 6 servers); a full run needs the user to say so.
- **No films until the user says.** No `runFilm` or film scenes for now; the offline checks and the game tests still run.
- A new bug's number comes from `python tools/bug_number.py`, never from counting. Failures found by a test run go into `docs/BUGS.md`, not fixed on the spot unless that is the task.
- A model or body plan change runs `python tools/body_plan.py check`; `./gradlew build` reads every model file as the game does and fails on one it would refuse.
- Read `docs/BUGS.md` before touching `AntNavigator`, `AntPathFinder`, the goals, or anything that places blocks.
- The season comes from the framework's one shared source; nothing reads rain or the date for itself (the flights will want this).
- Two failed tries on one starting idea: stop and bring a new idea, no third patch.
- Do not compile in `C:\Ant Mod` while the user may be playing from it.
- The user cannot read code. A page that needs their yes should say in plain words what they will see in the game, what happens today, and the pick.

## How Claude will check the code

Step by step as each lands, not all at the end. For every step:

1. **One rule for near and far.** The same check decides for real bodies and for the sums; no second place judging the same thing.
2. **The receipt holds.** Every piece, meal, egg and termite is in exactly one place across a hidden trip, a walk away, an unload and a real restart.
3. **The framework stays neutral.** No species name in `framework\`; a new need is a socket another species could use.
4. **It fits the 50 bodies** and the game stays cheap (the measured 1.3 ms is the bar).
5. **Fewer rules.** A new number that pushes against another, a new switch, or a fix for a fix is sent back.
6. **Old behaviour untouched** for every colony that is not a trial colony, and for the Matabele.
7. **Tests in a category** of `TestFilter`, found by owner and not by box, added to an existing scene where one builds the same ground.

## For the user to decide

1. **Old worlds:** new termites in new land only, old mounds keep the old rules. My pick: yes.
2. **Soldiers at 20%:** keep it as a trial number until a raid soak has compared it with today's 10%. My pick: yes.
3. **The mushrooms**, once Astra has checked the source: keep them as a known liberty. My pick: yes.
