---
name: night-jobs-permission-mode
description: "Scheduled jobs stall at their first approval prompt unless their permission mode is set; all 4 of 2026-11-28's and both bee jobs of 2026-12-08 did"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 36a6b69a-b387-4f87-bc98-89c91ebacd1a
  modified: 2026-11-28T16:53:39.983Z
---

Scheduled tasks made with create_scheduled_task start in the default permission mode (the tool's result says so when this session's mode was not saved with them). On the night of 2026-11-28 all four Motion Studio phase 3 jobs (C4, C5, C6, review) stopped at their very first tool call (a Read of the shared rule sheet outside the project folder), waited about 48 minutes for a click nobody gave, and ended "succeeded" with nothing built. Only B3, done by hand in the planning session, got done.

It happened again on 2026-12-08: the bees' stage 5 (8:30) and stage 6 (11:00) jobs each stopped at their first Bash call, waited about 49 minutes, and ended "stopped" with nothing built. The user had been told twice to set the jobs to Auto, but never said it was done.

**Why:** the user is asleep during night jobs; one unanswered prompt ends the whole run, and the run still shows as "succeeded".

**How to apply:** the rule is now in CLAUDE.md (2026-12-08, the user: "make a rule so this never happens again"). Work for later goes to linked sessions started now with `start_session` (they keep this session's Auto mode, checked: `get_session` shows `permissionMode: auto`), each waiting in the background for its time or for the step before (`day.py wait-done`). Use a scheduled task only when that cannot work: make it while this session is in Auto and without a `model`, and read the result. If the result says the mode was not saved, tell the user at once and get their "done" (Scheduled, Edit, Auto) before they leave. Keep shared files for the jobs inside the project folder. Check a job's first run with list_task_runs + list_events, not by its status. Related: [[quiet-waiting]], [[main-folder-newest]].
