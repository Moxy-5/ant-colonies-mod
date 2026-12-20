---
name: test-servers-while-gaming
description: "Game test runs: 6 servers, the script default (user, 2026-11-05, back from 4); stopped runs leave servers behind"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 14dcc112-cfdb-4e7e-bed6-bac85cc9afae
  modified: 2026-11-28T18:43:15.710Z
---

**2026-11-05, latest:** "change the default back to 6 servers": `tools/run_game_tests.sh` and `tools/soak.sh` default to 6 again; use 6 for every run.

**2026-11-05, earlier that day:** "use 4 servers for testing for later": run every test on 4 servers (`tools/run_game_tests.sh 4`) until the user says otherwise. The script's default is now 4 too.

**2026-10-22 (older):** "do 6 servers for testing and put that as default": `tools/run_game_tests.sh` now defaults to 6 (was 8 since 2026-10-19's "Use 8 servers for any tests"). A session brief saying 8 is older than this; the user's own word wins.

When the user says they are using the PC (YouTube, eating, playing) or it lags, drop to 4; back to 6 when they say so.

**Why:** 2026-10-17 the PC crashed out of memory with 8 servers plus YouTube ("lets keep it to 6"). The user's own word wins over another session's note.
**Stopped runs leave servers running:** stopping the background task does not kill the shard servers (about 1 GB each, `gameTestShardN` in their command line). After a stop, kill the java processes whose command line has `gameTestShard` **and your own worktree's path** (other sessions run test servers at the same time; a filter on `gameTestShard` alone killed theirs once, 2026-10-22), then `gradlew --stop`, before starting again. **But `./gradlew --stop` stops every Gradle daemon on the PC, every worktree's** (2026-11-28: with 3 agents testing in parallel worktrees, one agent's cleanup killed another's run): skip it while other sessions or agents run tests, and never put it in a parallel agent's brief.
Related: [[quiet-waiting]].
