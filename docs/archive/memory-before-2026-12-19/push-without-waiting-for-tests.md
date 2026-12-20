---
name: push-without-waiting-for-tests
description: user wants commits pushed right away; test failures only block a push if catastrophic
metadata:
  node_type: memory
  type: feedback
  originSessionId: 1871f15b-c847-45ab-8a37-6145fde9818b
  modified: 2026-10-18T22:19:46.172Z
---

Commit and push a finished change to its branch without waiting for (or being held back by) the game-test run; only a catastrophic failure (the game crashing, nothing building, most tests failing) should stop a push. Still run the tests and report their result, in a follow-up commit if the run ends after the push.

**Why:** the user said (2026-10-18, BUGS 53 fix): "I dont really care if anything does go wrong in the tests unless its catastrophic just push it no matter what".

**How to apply:** pushing a branch only; merging into `master` still needs the user's OK. Related: [[test-servers-while-gaming]], [[record-confirmations]].
