---
name: apex-aims
description: "what \"optimize\" means to the user for Project Apex: quick to build on, fast in-game, fewer bugs; code size not a goal"
metadata:
  node_type: memory
  type: feedback
  originSessionId: ad5a365c-4011-4cf1-a0b7-b064368871fa
  modified: 2026-10-20T07:06:38.396Z
---

When reshaping or optimizing code (Project Apex, the errand helper, any clean-up), judge it by three things: how quickly new features can be built on it, how fast it runs in the game, and how much less likely bugs become. The user does not care how big the code is; slimmer code is only a welcome by-product.

**Why:** the user said so on 2026-10-20 after I reported that step 2 of the errand helper left the total line count about flat ("i dont care about how big the code is i care about how efficiently the code can be made and run and to reduce bugs").

**How to apply:** report a refactor's wins as fewer places to fix, rules in one place, speed measured with `/antcolonies perf`, not as lines saved; never trade clarity or safety for fewer lines. Related: [[perf-targets]], [[realism-first]].
