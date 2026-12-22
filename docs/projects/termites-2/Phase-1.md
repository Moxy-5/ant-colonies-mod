# Phase 1 · Save and restore

[Project index](README.md) · [Rollout](Rollout.md) · [Phase 0](Phase-0-close.md) · [Patch, restart evidence and replay instructions](phase1-save.zip) · 13 December 2026

## Implementation

Isolated branch `codex/termite-phase1` at `C:/Users/jfena/.codex/worktrees/termite-phase1/Ant Mod`, based on the tested Phase 0 revision `63128a5f` with its committed assets. No Phase 0 probes, local artwork, migration or new worker behavior. The playable checkout had moved to `38a9d7e0` when this trial started. This is a separate implementation, pending integration.

The framework reads an optional integer `colonyVersion` before constructing the colony parts. Savanna registers version 1 for Macrotermes. No tag means the existing behavior and the tag stays absent through saving. Normal creation remains unversioned. Only the test runner edits an explicitly selected copy to opt into the trial. The trial uses current gameplay.

An unsupported tag goes through the existing unread-record path. The framework cancels server ticks for loaded adults, eggs and larvae of these records. Otherwise a queen missing from the active manager can found a new colony and an egg can disappear. The full unread compound is compared by NBT value, including a synthetic unknown field. This does not guarantee preservation of arbitrary future entity fields, immunity to external damage, or downgrade support. Keep player worlds and older builds away from the experimental copies.

## Fresh-server tests

The seed is a copy of the original Phase 0 pre-emergence save at world tick 4,231. The fixture adds a trial queen, three workers in the population, a prepared garden and an egg, plus a two-worker Matabele colony settled in a dead mound with an egg. It saves two copies. The only trial-specific changes at this fork are the version, one counted but still pending unit of food and an extra data field on the future copy. The GameTest server resets its clock, so the runner restores game time before simulation and checks the saved level time at each snapshot.

At each startup the test checks the active and unread sets, colony identity, species, queen, center, birth time, caste counts, food, meals and ledger against the preceding file. It compares egg deadlines as eggs load from disk, compares the sorted cells of planned chambers after play and checks the active queens. The two restarts run for 200 and 4,700 test ticks, in addition to server startup.

**Supported copy.** In seed5, checkpoint5 and checkpointVerify5, both restarts had three active and zero unread colonies. All five recorded deadlines survived. The trial and Matabele eggs hatched by test tick 1,400 of the second restart. The original termite colony reached five workers. The trial grew from three to four. The Matabele retained two workers and a larva. Planned chambers contained 12, 12 and 148 cells respectively. The one pending layer cleared into one stored unit with one physical layer, still present after the second restart.

**Unsupported copy.** In future5 and futureVerify5 only the version 999 record was unread. Its full saved compound and extra data survived both rewrites. Its queen had 243 and 4,738 canceled ticks respectively and zero live ticks. No replacement colony appeared. The trial egg remained present beyond its original hatch deadline. The two unversioned colonies remained active. Five workers emerged in the legacy colony and the Matabele egg hatched.

## Limits and earlier attempts

- seed1 used an unsettled ant colony with no rooms. seed2 attempted to place a dead mound too close to an existing colony. The final setup made the mound first and settled the ant through the normal helper.
- checkpointVerify3 checked for a larva after it had already become a worker. future3 treated a rising Minecraft tick counter as proof that the entity ran. The final tests observe hatching earlier and measure actual canceled events.
- The earlier trial with no dug garden loaded its pending food, then removed it when no storage spot existed. That is the current fallback in NestLedger.addToStore. The final trial prepared a receiving bed. No food rule was changed.
- These are headless fixture results on a pinned revision. The extra server tick check for unsupported members has not been benchmarked. The separate Phase 0 meal-counting problem, stalled foraging, blocked searches and premature distant credit remain open. No player save was opened.

## Verification and handoff

The framework passed 164 unit tests. Savanna passed 220 with three skipped. Five additional GameTests passed for the previous unread-record behavior, termite folding and return, away founding, distant garden accounting and a Matabele scout returning to view. The five final fixture runs are seed5, checkpoint5, checkpointVerify5, future5 and futureVerify5. Earlier logs are included for diagnosis. Only the final runs used the prepared garden and the complete assertions.

The isolated Phase 1 save checkpoint passed. The next proposed step in the rollout is preserving an unfinished journey across absence. Keep the legacy control and do not change default colonies.
