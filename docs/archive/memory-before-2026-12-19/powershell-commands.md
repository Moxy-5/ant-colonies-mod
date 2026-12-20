---
name: powershell-commands
description: "commands for the user to run must be Windows PowerShell 5.1 syntax (no &&, no /c/ paths)"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 6edc6a72-2bf7-4619-9d02-91a01e20923c
  modified: 2026-10-16T19:01:07.282Z
---

Commands I give the user to type go into their Terminal panel, which is Windows PowerShell 5.1. Write them for PowerShell: `Set-Location 'C:\Ant Mod film'; .\gradlew runClient`, never Git Bash style (`cd "/c/..." && ./gradlew ...`).

**Why:** 2026-10-16 I gave a bash-style command; the user ran it three times and got "The token '&&' is not a valid statement separator".

**How to apply:** tag such blocks `powershell`, use `;` between steps and Windows paths. Better still, start the game for them with run_in_terminal (cwd can't be another worktree, so `Set-Location` first). Which copy they launch matters: the animation work is in `C:\Ant Mod film` (branch anim-engine), the colony work in `C:\Ant Mod`.
