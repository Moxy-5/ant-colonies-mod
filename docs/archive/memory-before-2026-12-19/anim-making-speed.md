---
name: anim-making-speed
description: "For animation work the user cares most about how fast animations get MADE (authoring time), with no loss of quality; run speed second"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 225f89c7-0c59-4b03-83cf-b567d9670bb5
  modified: 2026-10-18T09:33:14.361Z
---

The user's biggest animation pain is the time it takes to make them: the first good climbing and idle animations took 3 to 4 hours (2026-10-16), mostly in-game body bugs found one at a time, each needing a rebuild and relaunch. On 2026-10-18 they said: "I specifically want to make them faster while still keeping the quality."

**Why:** many animation-heavy savanna creatures are coming; hand-tuning each one the same way would take days.

**How to apply:** when planning or building animation work, put making speed first: shorter look-fix-look loops, automatic guard films and checks that catch body bugs before the user does, reusable body plans, gaits and climbing. Never trade quality for speed: every speed-up goes in together with the check that guards it. Running speed (fps) comes second. The ranked ideas are in `docs/plans/animation-engine-upgrade-review.md`. Related: [[lively-ants]], [[realism-first]].
