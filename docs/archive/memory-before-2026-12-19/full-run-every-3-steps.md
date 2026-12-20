---
name: full-run-every-3-steps
description: "HARD RULE: full game test runs only when the user says so; every other run only the categories the change affects"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 89aea261-f869-4ef1-b2f8-69b286bcd504
  modified: 2026-12-10T14:20:34.433Z
---

**Hard rule (the user, 2026-12-10):** a full game test run happens only when the user asks for one. Every other run covers only the categories the change can affect: `ANTCOLONIES_TESTS=<categories>`. A change to test code alone runs only the test classes it edited. No full run happens on my own judgment: not in a plan's check step, not before a merge, not after a shared-system change, and never in a brief to another session. `tools/run_game_tests.sh` refuses to start with no `ANTCOLONIES_TESTS` unless `ANTCOLONIES_FULL_RUN=yes` is set. Set that only on the user's word, never to get past the refusal.

**Why:** the user, 2026-12-10, "make a hardcoded rule no matter what we only run full tests when I tell you to other than that always only run the category the code affects very important from now on". My brief told the BUGS 642 session to do a full run for a test-code-only change, while my own full run was also going: 12 servers at once on the user's PC. The user asked me to turn both off. This replaces the old "full run every 3 steps and before merging" (2026-11-05) and every older full-run habit (for example in [[batch-three-steps]]).

**How to apply:** before every test run, name the categories the change touches, and say which ones in the report. Put this rule in every brief to a linked session. When a full run would be the usual check (a plan's last step, a merge), ask the user in one line instead. Goes with [[test-servers-while-gaming]] and [[test-bugs-to-list]].
