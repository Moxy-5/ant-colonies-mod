---
name: stuck-test-31-minutes
description: "hung test/soak servers are caught by tools/hang_watch.sh (silent 12 min tests / 10 min soak: thread dump, stop, logged); no fixed 31-minute limit"
metadata:
  type: feedback
---

The old habit (check any run past 31 minutes) is replaced by the hang watchdog, `tools/hang_watch.sh` (the user, 2026-11-06: "tests getting stuck while im sleeping would be a massive issue", and they did not want a time limit messing up long tests). `tools/run_game_tests.sh` and `tools/soak.sh` start it themselves: a server whose logs stay silent 12 minutes (tests; `ANTCOLONIES_HANG_SECONDS`) or 10 (soak) is thread-dumped to `<folder>/<i>/hang-threads-*.txt`, stopped, and listed in `<folder>/hangs.txt`, which the run's summary prints (the soak starts the server again). It never stops a slow test, only a silent server.

**Why:** runs kept hanging on a stuck server (BUGS 114) while sessions just waited, and overnight nobody is there to look.

**How to apply:** after a run, read the "hang watchdog" part of the summary; each hang's thread dump says where it stuck; a new hang goes in `docs/BUGS.md`. See [[test-servers-while-gaming]].
