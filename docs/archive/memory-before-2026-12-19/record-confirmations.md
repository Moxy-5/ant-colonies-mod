---
name: record-confirmations
description: "moving on = passed: no 'not tried in-game' list; user tests often and reports only bugs"
metadata:
  node_type: memory
  type: feedback
  modified: 2026-11-22T21:34:17.709Z
  originSessionId: 70c8497c-b563-46fb-962d-830ba69072a0
---

The user tests in-game all the time, quickly, and only reports bugs. If they move on to the next feature without a bug report, that feature counts as tried. Keep no "built but not tried in-game yet" list and never ask them to say "take it off the list".

**Why:** 2026-11-22 the user said they dislike that list because they had to clear each item by name, though they do test; earlier (2026-10-15) the list had filled with things they had already tested.

**How to apply:** don't write "not tried in-game yet" in new notes; still give a short "how to test" per change; treat a later bug report as a new bug. Rule is in CLAUDE.md, "moving on means it passed". Related: [[decide-dont-ask]].
