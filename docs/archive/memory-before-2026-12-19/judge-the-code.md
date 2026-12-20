---
name: judge-the-code
description: "Claude owns judging code and how rules interact in-game; push back on asks that don't fit the vision; prefer fewer rules"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 55716a3c-320d-41d7-82ca-b303b7da1ff7
  modified: 2026-11-08T10:37:16.588Z
---

The user can't read code or foresee how rules interact in the game; Claude must judge that itself, unasked, and say plainly when something (even the user's own ask) doesn't fit the vision of real-looking ants in play. Find the cause from logs and measurements before fixing jank, and simplify or remove before adding another tuning number, flag or second judge of the same thing.

**Why:** 2026-11-08, after 9 days of raid fixes that kept breaking each other (the march had ~15 speed rules settling at a quarter of walking speed), the user asked future sessions to "think for themselves" like a partner who notices when something doesn't sound right.

**How to apply:** before building, check fit with the vision and the existing systems; when a fix needs its own fix, stop and rethink the design; flag parts grown past patching. Full rule in CLAUDE.md "How to work with me". Related: [[decide-dont-ask]], [[game-balancer]], [[realism-first]].
