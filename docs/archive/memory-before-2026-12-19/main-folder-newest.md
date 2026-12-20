---
name: main-folder-newest
description: "After committing work on a worktree branch, switch C:\\Ant Mod to that branch so runClient there runs the newest build"
metadata:
  node_type: memory
  type: feedback
  originSessionId: e998bd62-9d85-45b6-9b1a-8454bde62c9c
  modified: 2026-11-25T16:54:20.081Z
---

After every update committed on a branch made in a worktree (`C:\Ant Mod\.claude\worktrees\...`), switch the main folder `C:\Ant Mod` to that branch: `git -C <worktree> checkout --detach`, then `git checkout <branch>` in `C:\Ant Mod`. Uncommitted changes in `C:\Ant Mod` block it only when one of those files differs between the two branches (check with `git diff --stat HEAD <branch> -- <files>`); new files never block. Skip and tell the user only then (2026-11-25: I skipped for Neon's harmless buffalo files and kept the user's game behind for nothing). Neon now works in its own folder `C:\Ant Mod\neon-studio` on `neon/studio`, so the main folder should rarely hold anyone's unsaved work. In every "how to test", say which branch `C:\Ant Mod` is on.

**Why:** the user always launches `./gradlew runClient` from `C:\Ant Mod`, and several times found the new feature missing because the work sat in a worktree (2026-10-24, M8 step 1b: "this keeps happening").

**How to apply:** this is the last step of any session that commits work, before telling the user how to test. The rule is also in CLAUDE.md ("the main folder always holds the newest work"). Related: [[powershell-commands]].
