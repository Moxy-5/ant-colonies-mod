# Phase 3 · Permanent adult worker forms

[Index](README.md) · [Proposed rollout](Rollout.md) · [Worker design](Worker-intelligence.md) · [Replay, save inputs, logs and patch](phase3-forms.zip)

14 December 2026 · Isolated version 1 experiment on codex/termite-phase3 at 63128a5f with the cumulative Phase 2 changes. No changes to the playable checkout.

## Scope of this trial

An adult has a permanent minor or major form. Both still use the same body, jobs, age preferences, carrying rules and food choices. One worker headcount and one active budget still apply. A major worker is separate from a major soldier.

The experiment explicitly adds adult majors to controlled populations. Adults without a form field use the existing worker group as minors. This fallback is for compatibility in test worlds. No ratio, conversion of player colonies, brood decision, sex determination or new art is being introduced. The [proposed mature mix](Species-and-castes.md) of 140 minors and 60 majors is a test input. A five-worker test uses three minors and two majors.

## What survives

The active entity saves its form. Frozen adults keep the population group when folded. The stored population tracks age, meal times and permanent leg injuries separately by form. The colony and the active crew still use the single worker caste. Old age, starvation and simulated losses debit that total. Workers drawn from the population are chosen by availability within the existing budget.

The simulation keeps anonymous counts. It retains age and meal times in the existing 1,200-tick buckets. Individual identities and exact pairings between age, meals and injuries within a group are not preserved through conversion to numbers. Live saved workers retain their entity IDs.

## Tests

- **Two server restarts.** In a copy of the original Phase 0 grass cut, two additional adults were drawn from the population, given distinct last meals and folded back. Only the older major had a leg missing. A fresh server restored one of each form in the correct age and meal buckets with the injury and its timestamp on the major. After a second restart as bodies both retained their UUIDs and exact timestamps. The original carrier still held its grass with zero deposited layers.
- **Three crew cycles.** Five workers came out and went back into the numbers three times. Each check reconciled the total, both forms and their distinct age groups.
- **Away losses.** With accelerated grace, four over-age workers died among nine adults. The survivors were three minors and two majors. One injected danger loss left four after a colony save and load.
- **Full crew.** Fifty minors filled the active slots. An added major stayed in the population. After one minor died, the only available worker came out as a major of the expected age. No specialist priority was needed in this test.
- **Starvation.** The only major starved while three minors survived. The first run left the dead worker's injury in the population, so a new major inherited it. The trial now trims excess injury records when the group shrinks. It also trims excess meal records on simulated danger losses.

## Crowded fork

The controlled mix had 140 minor and 60 major workers plus 38 minor and 12 major soldiers. All runs measured 9,600 ticks after settling. Population samples every 200 ticks checked counts by form, active bodies and hidden travel. The total outside stayed within 50 each measured tick. The fixture used the [replenished fork](Phase-2-continuity.md) with hunger and gallery rotation disabled. Separate servers vary in paths, mound shapes and construction progress.

| Run | Fork | Cuts | Deposits at cutoff | Result |
| --- | --- | ---: | ---: | --- |
| A | Single entrance, before injury fix | 16 | 16 | All delivered |
| B | Single entrance | 8 | 8 | No further cuts after the second refill |
| C | Single entrance | 12 | 11 | Failed recovery. One piece remained on a carrier after 1,200 extra ticks |
| D | Single entrance with lane trace | 8 | 8 | The southern approach filled with mound soil. Harvesting stopped |
| E | Side opened at tick 5,600 | 16 | 16 | The center approach was open at intervention |
| F | Side opened at tick 5,600 | 12 | 12 | The center approach had five layers. Seven cuts before intervention, five more afterward |

The block trace in D showed the cell two blocks south of center reaching full collision at four layers by tick 5,400. The test fork has stone walls and a roof, so blocking that approach can isolate it. In F the runner removed one fixture stone from the east side. No mound blocks were removed. This was a deliberate test intervention. The trial does not add automatic route repair. C did not record the lane state, so its exact cause remains unproven. Keep C as a failed delivery check even though the grass and both forms reconciled. No speed or throughput improvement is inferred.

## Verification and next work

All 13 selected regression tests passed after the injury fix. A mixed save from Phase 1 passed two reloads with the legacy termites, trial termites and Matabele. The build passed with 384 passing unit tests and three skipped. The extra lane tracing and side-exit option were compiled and exercised in the later dedicated runs. The earlier failure log and the original one-entrance runs are included.

Before worker specialization, keep testing reachable and sealed approaches separately. A visible vacancy with only one stored major does not establish priority among many available workers. Separate discovery, major confirmation, recruitment, final-piece competition and physical passage with both forms still lie ahead. The founder mix and brood commitments remain a later step.

## Replay

Use a disposable checkout of 63128a5f, PowerShell 7, Java 21 and the cached dependencies. Extract the archive under build/forms-input and run git apply build/forms-input/phase3.patch once at the project root. The patch includes Phase 2. Run ./build/forms-input/replay.ps1 in a fresh shell. For the original fork use -SingleEntrance in another fresh copy. The one-entrance result varies and may fail. Avoid opening new trial saves in older builds.
