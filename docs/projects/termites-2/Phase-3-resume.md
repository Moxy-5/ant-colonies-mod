# Resume Termites 2.0 · Phase 3

14 December 2026 · [Index](README.md) · [Worker forms and evidence](Phase-3-forms.md) · [Worker decisions](Worker-intelligence.md) · [Rollout](Rollout.md)

Use the live Astra index first. Work in C:/Users/jfena/.codex/worktrees/termite-phase3/Ant Mod on codex/termite-phase3. Local checkpoint 85a30295 matches the cumulative patch in phase3-forms.zip at base 63128a5f. Do not reapply that patch to the checkpoint. No push, merge or playable checkout changes. Check git status and the latest log first. The trunk_rings reports have generated line endings and are outside this work.

The first adult-form checkpoint passed. Jobs still identical. Major counts are explicit only in controlled trials. Existing adults without a form default to minor. The full crowd run C kept one cut on a body through 1,200 recovery ticks. Run D showed a blocked approach and F recovered when the fixture provided a side exit. Avoid treating a fully sealed tunnel as traversable.

## Blocked return passed · 2c93da5d

The four fresh servers in route2 passed. The fixture assigned the original cut carrier a major form and moved it into a roofed loop with both exits closed. The first attempt exposed a gap underneath the loop. The committed fixture supplies a continuous floor. After 200 ticks it saved the worker with the original load. Two servers then read the same checkpoint.

| Branch | Observed result |
| --- | --- |
| Closed | After another 1,400 ticks the major still carried the piece. No comb layer, food or pending credit appeared. |
| Side exit | At tick 1,300 the fixture opened one side passage. The loaded major crossed it and delivered at tick 1,737. The original gate stayed closed. |
| Reload after delivery | The worker was paused for 200 ticks after delivery and another 200 after reload. Same UUID, colony, adult age stamp and form. One food, one comb layer, empty carrier and no pending credit throughout. The settled log records the initial observation at tick zero. |

This tests one real cut in a controlled tunnel. It does not reproduce competition for the last piece or address how a colony deals with its own mound blocking a path. The worker found the alternate path itself. The test opened it.

Run ./tools/termite-blocked-return.ps1 in PowerShell 7 from the Phase 3 worktree. The script uses build/forms-input/cut and fresh names under build/journey. For a separate checkout at 85a30295 extract [the return evidence](phase3-return.zip) into build/forms-input and apply build/forms-input/blocked-return.patch once. The archive includes the failed first attempt for comparison.

## Private discovery passed at 659e59ce

All four private1 stages passed. An explicitly marked minor found hay. The major carrying the original cut had no knowledge of the hay before the minor returned, including after the interrupted walk was reloaded. At tick 126 of report the minor was inside, the major knew the patch and no private row remained. The shared report survived another reload. The observer was occupied. This checks information sharing only. The earlier build at 2c93da5d passed 384 tests with three skipped.

## Last-piece claim limit passed at 13d80e38

At that checkpoint all 15 fork tests passed in richC. The full build passed with 384 unit tests passing and three skipped. The first fixture in richA tried to assign adult forms after colony entry. The guard rejected the reassignment. With forms assigned before joining, richB reproduced two majors selecting the same final piece from opposite arms of the loop.

Version 1 now limits new live forager claims to the smaller of the plant capacity and its remaining pieces. In richC a second major could select a known hay block with two pieces left. With one left it could only select it after the first major released the claim. Version 0 stayed unchanged. This is a selection test. It does not demonstrate a race between physical cutters or reserve work for a particular form.

[Replay archive](phase3-private-pieces.zip) includes the patch from 2c93da5d, original cut, logs and discovery replay. In a disposable checkout at 2c93da5d extract into build/forms-input, apply build/forms-input/private-pieces.patch once and run ./build/forms-input/private-replay.ps1 in PowerShell 7. For the fork suite set $env:ANTCOLONIES_TESTS to 'trialFork' in a fresh shell and run ./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/forkReplay runGameTestShard1. The current Phase 3 checkout already includes both changes.

## Opt-in investigation at 103e0618

The first exploratory run used a placed arrival. In investB both mirrored runs and the removed-source control passed with a walking minor. All 18 fork tests passed. The final investC run with the abandoned-load check passed all 18 fork tests. The build passed with 384 unit tests passing and three skipped. The two majors confirmed at ticks 709 and 722 in separate runs. Deposits followed at ticks 865 and 876. The removed-source control deposited at 868 without confirmation. These are simulation ticks. The server logged stalls, so this is not a performance benchmark.

[Replay patch and logs](phase3-investigation.zip) include the patch from 13d80e38. Only apply it once in a disposable checkout at that base. The current worktree already includes the change. For a fresh run use PowerShell 7 with cached dependencies and a fresh shard folder.

```powershell
$env:ANTCOLONIES_TESTS = 'trialFork'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/investReplay runGameTestShard1 build
```

The fixture starts a minor next to hay and holds it outside for 60 ticks after discovery. The test clock switches to noon to bring it home under normal AI. At night two majors are placed on opposite arms. The test releases one major and queries the other through the real food selector on every tick. It holds the loaded investigator outside for 80 ticks. The patch stays unavailable during the claim and the loaded walk. The same cutter reaching a nest cell with a usable source confirms the patch. Deposit is credited later. Removing the hay during the hold must preserve delivery and prevent confirmation.

Only the fork tests opt in. The prototype uses one plant position across both arms, up to 32 reports, one investigation and a ceiling of two simultaneous live claims after confirmation. These are experimental settings. The old jobs remain active in other colonies. The isolated save checks round-trip colony data in memory. Physical path continuity here comes from observing the worker walk. The prototype still uses nest membership and does not independently prove that every remote gallery is connected.

## Recruitment and restarts at 0e8ef769

The newest checkpoint includes bbb24913 and the scaled collision box fix. Use ./tools/termite-recruitment.ps1 from the Phase 3 worktree with build/journey/private1-interrupt/1/checkpoint as the default input. All seven crewE server stages and all 18 fork tests passed. The build passed with 384 unit tests passing and three skipped. The final run recorded no worker damage. No worker is relocated after the cut in the final fixture.

The first run stayed on the default daytime clock because the restored colony is far from the test arena. The disposable server now uses the fixture clock. The next runs exposed first-tick wall damage. The paused scout lost one health point on each reload and died before recruitment. damageA-recruit recorded inWall on tick 1 for both the scout and another worker. Moving idle controls onto open ground for crewD isolated the problem but still left the loaded worker exposed beside the hay. The final change calls refreshDimensions after reading the saved adult form. It leaves normal wall damage enabled. The same failing crewB-deliver checkpoint passed as repair-recruit with the workers at the original coordinates.

The controlled trial starts with one private report and six added majors. Roles in the diagnostic run were one nurse, two builders and three foragers. Initial departures share one place per reported plant. A cut keeps the place occupied until return. Each verified return opens one more live cutter place, bounded by remaining pieces, plant capacity and available garden layers. The two follow-up carriers are held until both have cut so they can be saved together. The harvested-stage selector probe uses artificial garden reservations and direct claims. It does not demonstrate four simultaneous live trips.

### Final replay

| Saved or verified state | Cuts at hay | Confirmed returns | Food in garden |
| --- | --- | --- | --- |
| First major at source | 1 | 0 | 0 |
| Same major home with cargo | 1 | 1 | 0 |
| First delivery | 1 | 1 | 1 |
| Two loaded majors outside | 3 | 1 | 1 |
| Both delivered | 3 | 3 | 3 |
| After reload and 160 ticks | 3 | 3 | 3 |
| Source removed from a separate copy of the first cut | Source gone | 0 | 1 |

The final probe admitted zero claims with a full garden and one with a single vacancy. Cancellation freed that place. With enough room and three returns, four claims succeeded and a fifth was excluded.

The [replay archive](phase3-recruitment.zip) contains the patch from 103e0618, two input worlds, the final logs and diagnostic logs. In a disposable checkout of 103e0618, extract under build/crew-input, then apply build/crew-input/recruitment.patch once. Skip the patch on the current Phase 3 branch. Use fresh output names in PowerShell 7.

```powershell
./tools/termite-recruitment.ps1 -Name replayCrew -InputWorld build/crew-input/interrupt
./tools/termite-phase2.ps1 recruit replayWall build/crew-input/wall
```

## Independent discoveries and separate exits at 7b9b0dbf

The privateA baseline showed a second major could choose an independently discovered plant while the first held the claim. The opt-in experiment now shares one initial place per plant even before the report becomes public. The first major can supply the confirmation by bringing its own cut home. Two workers can still each remember the same plant privately. No finder gets a delivery credit merely for knowing about a plant.

The fixture places finders beside hay. It lets one major act and checks that the other cannot select the patch during the claim and loaded trip. After the cut, the fixture closes the nearer mouth and holds the carrier for 80 ticks. A roofed bypass around the solid hay connects the two arms at the far end. The worker must physically cross the opposite mouth while loaded. The test checks one confirmation on entering the nest and one later deposit. This exercises navigation and shared recruitment. It does not establish persistent exit-specific route memory.

The privateE run passed the six new checks but exposed a false failure in an older repair test. The worker crossed the newly opened door at tick 573 after it reopened at tick 80. The repair check now accepts that door only from tick 80 and only when open. The final privateF run passed all 24 fork checks. The build passed with 384 unit tests passing and three skipped. The run included server stalls and is not a timing benchmark.

| Final scenario | Observations in simulation ticks |
| --- | --- |
| Two independent majors, east mouth closed | First cut at 208, return at 462, deposit at 628. Nurse active. |
| Two independent majors, west mouth closed | First cut at 211, return at 461, deposit at 669. Nurse active. |
| Abandoned outbound claim | A second finder could select the patch at 600 ticks. No cut or return. |
| No major among six workers | No cut in 650 ticks. Nurse active and larval feeding count reached two. |
| One major among six workers | One delivery at 559. Nurse active and larval feeding count reached one. |
| One minor and one major | One delivery at 632. Larval feeding count reached three. No worker nurse goal was observed. The existing species profile assigns nurses from three workers and founders can feed young below the founding threshold. |

The [archive](phase3-independent.zip) contains the incremental patch from 0e8ef769 and logs A through F. In a disposable checkout at that base, apply independent.patch once. The current branch already includes it. Replay from the root using a fresh shard folder in PowerShell 7.

```powershell
$env:ANTCOLONIES_TESTS = 'trialFork'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/independentReplay runGameTestShard1 build
```

## Private cut across restarts and finder loss at dceb5bec

All five fresh server stages passed in soloC. The offline build passed. Two majors started near the hay in a copy of the interrupted minor's world. Only the first major moved. The original minor and unrelated carrier stayed paused. Population management and garden ageing were disabled. Each row uses its own simulation clock.

| Stage | Observation |
| --- | --- |
| soloCut | At tick 182 the forager carried one cut. The other finder knew the plant privately but could not select it. No public report or deposit. |
| soloHome | After restart the same major entered the nest with the piece at tick 208. One confirmation, zero deposits. The second finder could select the hay. |
| soloStore | After another restart the garden received one layer at tick 228. The count and single confirmation held through tick 388. |
| soloLoss | On another copy of soloCut the carrier died at tick 80. The headcount fell from six to five. One forage item dropped. The other finder could select the hay immediately. No public report, confirmation or deposit. |
| soloLost | After restart the drop, five workers and private access for the second finder persisted for 160 ticks. |

The first two setups ended in an empty report. The final fixture sets night for this distant test colony and registers both ages, with the older major assigned to forage. On the return leg the role read builder while the same major still delivered. This checks cargo continuity under the existing role system. The second finder remained paused, so the test proves eligibility only. Death was in loaded terrain. No gameplay code changed.

The [replay archive](phase3-private-return.zip) includes the incremental patch from 7b9b0dbf, logs, input and three checkpoints. On the current branch skip the patch. Extract the archive under build/private-return and run from the trial root in PowerShell 7.

```powershell
./tools/termite-private.ps1 -InputWorld build/private-return/input
```

## Competing patches and local alarms at separate exits at 1843c0d7

All 28 fork tests and the offline build passed in patchesB. The four new checks use two hay blocks, one already half cut. Both majors see both blocks and initially prefer the richer one. After the first major claims it, the other selects the alternate. Both cut, then the fixture pauses the first carrier until the second delivers and any danger at the first mouth and source clears. The nurse ran a feeding goal and larval feeding advanced in all four trials.

| Richer side and intervention | Both loaded | Second crossed its mouth | Second delivered | First released | Both delivered | Confirmations, richer / alternate |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| West removed | 209 | 275 | 495 | 495 | 796 | 0 / 1 |
| East removed | 252 | 318 | 522 | 522 | 793 | 0 / 1 |
| West alarm | 227 | 293 | 533 | 591 | 884 | 1 / 1 |
| East alarm | 233 | 299 | 517 | 597 | 880 | 1 / 1 |

Times are simulation ticks from test start. The fixture removes the rich plant or raises a local foe alarm once both carry a piece. In both alarm runs the second carrier crossed while the other mouth was still alarmed. At release the richer patch was known with zero confirmations and remained reserved. The alternate was selectable with one confirmation. Each of the four trials ended with two deposits. Removing a plant cancelled confirmation while preserving its load.

The initial patchesA assertion wrongly rejected a valid sighting report from the second finder. The revised check distinguishes knowing a plant from confirming a cut. These are separate physical passages with galleries disabled. The fixture controls the first carrier's pause. Autonomous exit avoidance, rerouting and persistent exit memory remain unproven. Server stalls during mound generation limit timing conclusions. No gameplay code changed.

The [archive](phase3-patches.zip) includes both logs and the incremental patch from dceb5bec. The current trial branch already contains the patch. Replay from the trial root with a fresh shard folder.

```powershell
$env:ANTCOLONIES_TESTS = 'trialFork'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/patchesReplay runGameTestShard1 build
```

## Private cargo through chunk unload and distant simulation at c999b581

All four fresh server stages in distanceA and the offline build passed. Both copies began at the same soloC private cut. The first major and second finder stayed paused through absence. The original unrelated load was kept separate.

| Scenario | Observation |
| --- | --- |
| Real chunk unload | Both finders and the unrelated carrier left the loaded world at tick 2. At tick 1402 both finders were still recorded as frozen. They resumed at tick 1453. |
| Loaded colony with watcher 100 blocks away | At tick 1400 the colony was in distant simulation. Two other workers had been folded into counts. Both finders remained present. The colony resumed at tick 1405. |

In both trials the six-worker count held, the saved reservation still named the original cutter, the two discoveries stayed private and there was no food or pending credit during absence. At restoration the same major held the piece at the saved position and the second finder could not claim the hay. The major reached the nest at tick 208 of the resumed test, with one confirmation and no deposit. The second finder was eligible again. A fresh server then saw one deposit at tick 234 of the delivery stage and one layer through tick 394. These checks cover ownership while paused. They do not measure walking while absent, loss in transit or pressure at the body limit.

The [archive](phase3-private-distance.zip) contains the incremental patch from 1843c0d7, input cut, two arrival saves and logs. On the current trial branch skip the patch. Extract under build/private-distance and run in PowerShell 7 from the trial root.

```powershell
./tools/termite-private-distance.ps1 -InputWorld build/private-distance/cut
```

## Autonomous retreat at a fork at c77dfa2e

In escapeA both exposed majors started fleeing but crossed the alarmed exit with cargo, 48 ticks after the west alarm and 45 after the east alarm. A roofed passage between the arms offered a safe alternative. The fixture synchronizes the two cuts, releases both carriers at the alarm and stops each only after its own delivery.

Trial termite workers now add a provisional cost of 4 per step ending inside a foe or breach alarm they feel when starting a walk. This keeps a sole route available. It uses the existing walking preference hook. Shared navigation, legacy termites and the playable checkout are unchanged. The preference samples danger at departure. These trials do not establish continuous replanning, persistent route memory or safe choices for every layout.

Both escapeB checks passed. The final escapeC checks also require the alarm to remain active at the exposed mouth when the diverted major crosses the safe one. All 30 fork tests, the crowded open shaft trial and the offline build passed. Mound generation caused stalls. Times below are simulation ticks since the alarm.

| Alarm side | Flight began | Exposed major crossed safe mouth | Other major crossed | Confirmations, exposed / other | Deposits, exposed / other |
| --- | ---: | ---: | ---: | ---: | ---: |
| West | 11 | 77 | 66 | 141 / 130 | 373 / 286 |
| East | 21 | 80 | 66 | 139 / 124 | 349 / 268 |

The unaffected major never ran the flight goal. Each source received one confirmation, both pieces reached the garden and nursing continued in both layouts.

The [archive](phase3-escape.zip) contains the final tests and worker change as separate patches from c999b581 plus logs A through C. The trial branch already has both patches. Replay in PowerShell 7 with a fresh folder.

```powershell
$env:ANTCOLONIES_TESTS = 'trialFork,=trialCrowdAlarmAtOpenShaft'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/escapeReplay runGameTestShard1 build
```

## Specialists at capacity and distant loss at 3619b90c

The earlier slot check had just one worker left in reserve. In specialistA the only major was one of 158 stored workers. With 42 workers and eight soldiers active, the first vacancy went to another minor.

The trial now checks for an absent worker form when the population director has a worker slot to fill. If both forms are in reserve and only one is active, the other form gets the slot. Both forms then use the usual weighted draw. No forced displacement, extra slot, brood rule or new job assignment. Active forms here refer to workers physically present in the population scan. Hidden travellers still count toward capacity.

Both mirrored checks used 200 workers and 50 soldiers before the loss. The lone major or lone minor waited in reserve with its original age bucket. Killing a common worker at tick 760 opened a slot. The missing form emerged at tick 765 in specialistB and at ticks 779 and 780 in specialistControl. Both tests checked the counts each tick and held the result for 100 more ticks. All 12 population checks, both repeat checks, three Matabele controls and the offline build passed.

In majorLossE the observer was 100 blocks away with chunks loaded. After 1,400 ticks and a further 80 ticks of observation, the fixture killed the paused major holding a private hay cut. Three minors and two majors remained. The second finder could select the hay immediately. The dead worker retained no discovery. One forage item appeared at the death site. Its UUID survived restart with no confirmation, ledger credit or deposit. This tests a forced death in loaded distant simulation. The earlier ageing and starvation tests cover anonymous stored adults.

The first restart overlapped a recompile and failed to load GalleryWeb. Subsequent runs were serialized. In majorLossB the item fell out of the old eight-block search box. The replay uses a copy of the failed world with the item UUID read from its entity data and the stage set in the test manifest. The item chunk could also load later than the survivors. The final test waits up to 300 ticks for that UUID and checks a single forage item across the full height around the patch. Both majorLossFinal and majorLossFall2 passed. The falling item settled at Y -60, twelve blocks below the cut.

The [archive](phase3-specialist.zip) contains the incremental patch from c77dfa2e, logs, input and two loss saves. On the current trial branch skip the patch. Extract under build/specialist-input. Run in PowerShell 7 with fresh output names.

```powershell
./tools/termite-phase2.ps1 soloFarLoss replayLoss build/specialist-input/cut
./tools/termite-phase2.ps1 soloFarLost replayRestore build/journey/replayLoss/1/checkpoint
./tools/termite-phase2.ps1 soloFarLost replayFall build/specialist-input/fall
$env:ANTCOLONIES_TESTS = 'TermitePopulationTests,=aScoutOutAsNumbersIsShownWhenAWatcherComesNear,=aMatabeleFoldedIntoTheNumbersBringsItsStungTermitesHome,=aMatabeleFoldedIntoTheNumbersMidMealHasEatenItsTermite'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/specialistReplay runGameTestShard1 build
```

## Phase 3 close · Narrow galleries at feb66c36

The isolated Phase 3 checkpoint passed on 14 December 2026. The ordinary playable checkout is unchanged. The [replay archive](phase3-close.zip) contains the incremental patch from 3619b90c, logs and mixed save input. The trial branch already has the patch.

### Who passed whom

The fixture gives each pair opposite destinations in a roofed U-shaped gallery with a one-block square opening. Each insect walks four lengths, turning two corners each time. The workers each start with one forage item. Soldiers carry nothing. Only the destinations are scripted. The real navigator and movement controls handle passing. The checks sample health, wall collision, body intersection, form and cargo each tick, require the two to exchange sides in the long leg, and reject accidental garden credit.

In passageA all five pairs arrived, but the four worker and soldier pairs had one to five ticks of overlapping collision boxes each. The trial now places normal walking targets 0.2 blocks to the right on straight enclosed floors. Opposing travelers take different sides. The rule is local to trial termite workers and soldiers. It leaves the shared navigator and worker-only mound channels alone. The offset is experimental. Both worker forms still have the same measured width of 0.126 blocks. The minor and major soldiers measured 0.148 and 0.241.

All 20 passes in passageB and all 20 in passageFinal had zero observed collision-box overlaps. The final run measured these minimum center distances in blocks.

| Loaded worker | Opposing traveler | Long leg | Closest |
| --- | --- | --- | ---: |
| Minor | Loaded major worker | East-west | 0.400 |
| Minor | Minor soldier | East-west | 0.403 |
| Major | Minor soldier | East-west | 0.405 |
| Minor | Major soldier | North-south | 0.393 |
| Major | Major soldier | North-south | 0.392 |

### Final checks and limits

- The offline build passed with 384 unit tests passing and three skipped. All 69 selected GameTests passed, including trial journeys, population, alarms, fork behavior, ramp walking, passage tests and the existing worker-only tunnels. Mound generation stalled the server during setup. This suite is not a timing comparison.
- Two fresh servers restored three active colonies and zero unread records. Legacy termites reached five workers. Trial termites reached four with one stored layer. The Matabele egg hatched. Room counts stayed at 12, 12 and 148.
- The 9,600-tick crowd run kept 140 minor and 60 major workers plus 38 minor and 12 major soldiers within 50 active slots. Hunger and gallery rotation were disabled. The fixture opened a side exit after nine cuts at tick 5,600. At cutoff 14 pieces were deposited and one was held. Twenty ticks later all 15 cuts were deposited. This single run does not establish a throughput change or autonomous repair.
- These are server checks with the assets from the trial branch. Review actual antenna, body and cargo clearance in the client and repeat after final art changes. The tests do not establish clearance for every part of a rendered model, passing around a blind corner, or every traffic density. Prior sealed-fork limitations and the separate Phase 0 meal discrepancy remain open. The trial does not migrate existing colonies or change natural spawns.

### Replay

From the isolated branch, extract the archive into build/passage-input. Run the following in a fresh PowerShell 7 session with unused output names. The crowd fixture uses colony seed 2381. The movement checks use fresh entity IDs.

```powershell
$env:ANTCOLONIES_TESTS = 'trial,TermiteTunnelTests,=termitesWalkUpAndDownRampsWithoutClimbing'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/galleryReplay runGameTestShard1 build
pwsh -File tools/termite-phase1.ps1 reload galleryLoad build/passage-input/checkpoint
pwsh -File tools/termite-phase1.ps1 verify galleryVerify build/phase1/galleryLoad/1/checkpoint
$env:ANTCOLONIES_TESTS = '=stressTermiteCrowdedFork'
$env:TERMITE_SIDE_EXIT = '1'
$env:TERMITE_FORMS = '1'
$env:TERMITE_CROWD = 'TRIAL'
$env:TERMITE_SUSTAINED = '1'
./gradlew.bat --offline --console=plain -PtestShards=1 -PtestShardsFolder=build/galleryCrowd runGameTestShard1
```

## Next

[Phase 3.5 playable testing sandbox](Rollout.md#playable-testing-sandbox) is implemented on codex/termite-phase3. Use the latest checkpoint, including f97f3717, and check the current rollout for the controlled and autonomous results. Full owner review remains open. Keep this fork available when adding the Phase 4 founding scene.
