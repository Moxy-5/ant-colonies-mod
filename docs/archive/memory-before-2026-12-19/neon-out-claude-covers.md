---
name: neon-out-claude-covers
description: "Neon was out 2026-11-25 but is working again by 2026-11-28/29 (commits on neon/studio); check neon/studio for new clips before covering its lane"
metadata:
  node_type: memory
  type: project
  originSessionId: 2f0e8281-ccc0-4ceb-b476-cb7acd7df337
  modified: 2026-11-29T21:13:18.250Z
---

Neon (the Gemini model/animation agent) hit its quota limit on 2026-11-25 and the user said they would use only Claude for about a week. But Neon was committing approved clips on `neon/studio` again by 2026-11-28 and 2026-11-29 (lion and buffalo batches, the eagle's flight suite, the v6 play duets), so it is back in practice.

**Why:** the user said "my quota limit was reached in neon so for the next week im gonna be using you" (2026-11-25); the later commits show Neon working again.

**How to apply:** Neon's lane (`tools/`, `references/`, model assets, clips, viewers) is Neon's again; Claude takes Neon's work into the game by merging `neon/studio`. Never edit `C:\Ant Mod\neon-studio` (Neon's folder, which can hold unapproved work in progress). If the user asks Claude to make clips, it still can, in its own worktree. Related: [[main-folder-newest]].
