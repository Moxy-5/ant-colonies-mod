---
name: test-bugs-to-list
description: "real bugs found by test runs go into docs/BUGS.md, not fixed on the spot; a flaky test is deleted, never listed (2026-12-19)"
metadata:
  node_type: memory
  type: feedback
  originSessionId: b0e8c749-33fc-4f12-84d1-c5f111ca117e
  modified: 2026-12-19T23:55:44.476Z
---

When a test run finds a **real bug in the game**, don't fix it on the spot: add it to `docs/BUGS.md` (number from `python tools/bug_number.py`) and report it.

A **flaky test** (passes alone, fails beside others, the game right) is **deleted**, not listed, rerun or written up. No `[flake]` entries, no flaky list.

**Why:** the user, 2026-10-26: "any bugs that are found in the tests arent fixed on the spot but are added to the bug list". Then the user, 2026-12-19, worn out by tests ("it takes 2 hours to put anything into the game ive had enough with them"): "delete every flaky test keep the working ones". 129 were deleted that day; the flake bookkeeping was a large part of the cost.

**How to apply:** after a run, a real game fault goes on the bug list and to the user; a flaky test is deleted and named in the report. Run the narrowest test category that covers the change (an animal's own, never all of `land`), see [[full-run-every-3-steps]]. Related: [[bugs-to-linked-sessions]].
