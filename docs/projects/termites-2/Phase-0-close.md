# Phase 0 closeout

[Project index](README.md) · [Rollout](Rollout.md) · [Earlier trials](Phase-0-next.md) · [Diagnostic patch, scripts, logs and checkpoint](phase0-close.zip) · 13 December 2026

The owner requested four additional checks before Phase 1. These are observations of the existing colony at 63128a5f in disposable headless GameTest worlds. Diagnostics live in the isolated codex/termite-phase0 worktree. No migration, gameplay fix or balance change was applied.

## Founding after a restart

The original [growth trial](Phase-0-next.md) saved at test tick 4,180, world tick 4,231. The fresh GameTest server began at world tick zero. In the excluded first attempt, an unplaced egg acquired a hatch deadline before the first test callback. Comparing that callback directly to disk confused elapsed simulation with a load failure.

For resumeClose2 the test restored the saved game time at server startup and checked the entities as they joined from disk. An independent reader extracted the original values from level.dat and the entity region file. All four egg UUIDs and hatch deadlines matched, including the unplaced egg. The nymph retained its UUID, two feeds and last feeding time. Both original royals stayed present. The colony loaded by its original ID with no unread records. One egg had already hatched by the first normal callback.

| After the restart, test ticks | Observation |
|---|---|
| 3,728 | First worker |
| 4,225 | Entrance open with three workers |
| 4,528 | Five workers, zero brood, five eggs laid |
| 58,498 | Six workers, four brood, ten eggs laid, 19 stored units |

Workers plus brood matched eggs laid at the sampled milestones. There were 24 cuts, 24 accepted deposits, ten queen feeds and eight larval feeds. This is one successful continuation. It does not establish an emergence rate or prove identity across a change from egg to nymph to adult.

## Accounting for individual pieces

The new probe assigns an ID to each distinct carried item stack in memory. It records the worker, position, amount and server tick at cutting and accepted storage. The offline checker requires the same piece and owner, a single unit and a single acceptance. In the restored run it reconciled 24 trips. Removing or repeating each deposit in turn produced 48 rejected traces. Eight separate synthetic cases covered bad ownership, duplication, loss and offsetting errors, including a carrier and processor both owning one piece.

The identity exists only during one recording. The founding save predates harvesting. For a restart with cargo use the [existing marked-carrier evidence](Phase-0-continuity.md). Persistent journey identity and real processor handoffs remain future work. Neither a feeding nor a nodule is attributed to one particular input.

## Three days at the proposed mature population

Each run began at 18:30 with 200 workers, 38 minor soldiers, 12 majors, empty stores, prepared tunnels, a nearby simulated observer, normal body limit and no rain. The clock advanced 72,000 ticks. The first sample precedes king registration. Both royals were present at the first 2,400-tick check. The world seed was 0 and the colony seed was 42. Arena coordinates and individual randomness varied. Each setup ran once.

| Setup | End of day 1 | End of day 2 | End of day 3 | Grass accepted | Queen / larval feeds |
|---|---|---|---|---:|---:|
| Four tufts, mature1 | 200 / 50, 2 stored | 200 / 50, 0 stored | 132 / 11, 7 stored | 8 | 1 / 0 |
| 48 tufts, meadow1 | 200 / 50, 67 stored | 200 / 50, 14 stored | 200 / 49, 0 stored | 106 | 20 / 22 |

Counts are workers / soldiers. In the sparse trial, 94 of the 107 net losses were logged as starvation in the numerical population. Both royals remained and no brood were present at the end. The seven stored units do not indicate resumed grass harvesting. This first run predates the separate recycling counter.

In the larger patch, all 106 deliveries matched their individual cuts. Seven brood remained at the end. No additional clipping was recorded after the first night, despite 20 planted positions still containing food plants and some open exits at later nighttime samples. Neither plant eligibility nor access from those particular exits is established. Check the rotating exits, eligibility and forager choices before using this scene for balance. The test does not establish a sustainable population or the number of plants required.

### Counted meals and physical comb

At day two the larger patch balanced exactly. Of 106 accepted units, 81 had been eaten, 11 crumbled and 14 remained. At 57,600 ticks the store reached zero. By the end the counter showed 107 eaten and 11 crumbled against 106 grass deposits plus four recycled bodies, with nothing left. The eight-unit discrepancy is downstream of the verified grass deliveries. The day-three aggregate alone cannot establish its cause.

A separate forced reproduction (meal1) put one layer in an empty garden. The existing numerical eating method counted one meal and left one removal pending. The test aged the physical layer before reconciliation and called the ordinary pile selection and eating methods. They returned a second meal. The final counters were two eaten, zero stored, zero physical and one removal still pending. This is a successful reproduction of an accounting problem. It bypasses natural timing and worker scheduling. It does not prove that all eight extra units arose this way. Preserve this fixture and invert its expected second meal when fixing the behavior. Check pending removals across saves.

## Both paths closed

A five-worker colony had one active forager, one active nurse and three held workers. The test supplied a hungry larva and a garden with nodules. The worker committed to a route before both arms shut. The rear doorway also shut to prevent climbing onto the roof. After 1,600 ticks only the opposite arm opened. The rear doorway opened after cutting. The plant stayed in the scan throughout. The extra confinement makes this a stress case. Search labels describe the running goals at request time across the test server, without individual caller IDs.

Excluded attempts are included in the archive. westClose1 lacked an active exit. In eastClose1 the carrier climbed over the roof during closure. In westClose2 it climbed over after reopening. In eastClose2 it crossed the correct arm and deposited once, but the nurse fed the queen three times and never performed a recorded larval transfer. The larva reached five feeds through other care. Keep this failed nursing assertion visible when comparing repeats.

eastClose3 also lacked an active exit. The two completed mirrored trials both kept cuts at zero during closure, peaked at one active plant claim, released the claim, crossed the reopened arm and deposited exactly once. Directions are relative to the active exit.

| Trial | Failed searches labeled ScoutGoal | Failed searches labeled ClipGrassGoal including replans | Nurse feeds to larvae during closure | Ticks from reopening to acceptance |
|---|---:|---:|---:|---:|
| westClose3 | 203 | 4 | 1 | 640 |
| eastClose4 | 194 | 4 | 2 | 612 |

The dominant search failures carried the scouting label. Before changing navigation, isolate which worker requested them and compare against an unconfined route. These tests establish neither a crowded-colony cost nor the frequency in normal play.

## Handoff

Phase 0 measurements are complete. The four recordings with item tracking reconciled 132 cut-to-deposit trips and rejected 264 missing or repeated deposit variants. Keep the meal discrepancy, stalled harvesting, scouting retries, [distant early credit](Phase-0-continuity.md) and [400-tick exclusion](Phase-0.md) as open findings. The known load-time clock reset also limits claims about elapsed time in earlier GameTest restarts.

Phase 1 should begin with the [save and restore checkpoint](Rollout.md). Preserve the old behavior while comparing an unversioned colony, an opt-in trial and an unrelated ant across two loads. Check the saved time, brood deadlines and pending ledger entries. Preserve an unknown future record separately. The forced meal test documents a defect, so a passing reproduction is not acceptance of the behavior.
