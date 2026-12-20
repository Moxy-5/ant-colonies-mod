---
name: batch-three-steps
description: "Apex: user tests in-game every 5 steps; split (part 2): 5 rounds, ONE in-game test at the end, one merge; speed first"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 2a487c03-840e-472a-9f4f-b9723943bed2
  modified: 2026-10-23T02:43:33.985Z
---

**2026-12-10: every full run below is replaced by [[full-run-every-3-steps]]'s hard rule (full runs only when the user says so).**

**2026-10-22, newest:** for the split the user wants to "go as fast as possible while still keeping the mod in a good spot" (trip date doesn't matter): steps joined into 5 rounds (S2; S3+S4; S5+S6; S7+S8+S9; S10), one full run per round, next round started while a run goes, **one in-game test at the end, one merge**; never skip a full run.

**2026-10-22, earlier:** the user does a thorough in-game check every **5** Apex steps. Part 1 (steps 6 to 10) was tested and merged. Part 2, the split (`docs/plans/mod-split.md`): in-game test after S5 and after S10, each followed by a merge into `master`; no merge before the test. Between tests keep building the next steps, each with its full run on 6 servers, no in-game test asked for.

Earlier: for multi-step plans (Project Apex and the like), the user wanted steps batched in threes (asked 2026-10-21, colony parts): build 3 steps on one branch, then one full run, then the user tests all three in-game together, then merge into `master`.

**Why:** in-game testing costs the user time; testing every step separately is slow, especially before their trip (late October 2026).

**How to apply:** don't stop after each step to ask for an in-game test or a merge. Keep going to the fifth step (still pushing after each commit, per [[push-without-waiting-for-tests]]), then do the full run and hand over one combined in-game checklist (termites only, [[harvester-cut-later]]). If a step changes something in-game, say so in that checklist.
