---
name: two-strikes-rethink
description: "two failed tries on the same starting idea (any fail: the user's, a test's, my own check) -> stop, name the idea's assumption, propose a new approach before any code"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 9fd43f70-3a84-479b-8ba1-b14259675f28
  modified: 2026-11-24T21:35:37.437Z
---

Two fails, then rethink: when two tries built on the same starting idea have failed, do not build a third. A fail counts whoever finds it: the user saying it is still wrong, a test failing because of it, or my own check. Also a fail: changing the same number a second time, or a fix whose only job is to hide an earlier fix's side effect. Then write in one sentence what the starting idea assumes, ask whether the real thing works that way and whether the failure comes from it, and bring the user a new starting idea with a recommendation, before any code.

**Why:** 2026-11-19, about two hours lost patching the Nile monitor's step climb (ramp 0.2 -> 0.11 -> 0.08, toes reach, leg swing, torso raise) when the base idea itself was wrong: body bent first, feet patched after, while a real lizard places its feet on the step first. The old vague rule ("a fix that needs a fix: rethink") never fired because each patch felt like a new idea. Saved on branch claude/monitor-step2-tries. 2026-11-24: the user asked to "change the rule to rethink a system after 2 fails instead of 3" after the raid muster took three tries (two failed in tests before the rethink). My interpretation: the old wording counted only fails the user reported and a number changed a third time; the user wants every fail counted, so the rethink never waits for a third.

**How to apply:** Count tries per starting idea for every task (animations, AI, worldgen, bugs), counting test failures and my own checks, not only the user's reports. Also in CLAUDE.md ("Judge the code"; the new wording is on branch claude/raid-rewrite-edbbde until it merges into master) and docs/ANIMAL-MAKER-ENGINE.md rule 3. Related: [[judge-the-code]], [[animal-motion-looks-first]].
