---
name: no-powershell-file-edits
description: Never edit repo files with PowerShell Get-Content/Set-Content; it breaks UTF-8 (use Edit or Python)
metadata:
  node_type: memory
  type: feedback
  originSessionId: 1c7f7c97-d3cb-406a-9ae1-b862a6a98533
  modified: 2026-11-20T10:18:59.946Z
---

Edit source files with the Edit tool or a Python script (utf-8 explicitly), never with PowerShell 5.1 `Get-Content -Raw` + `Set-Content`.

**Why:** 2026-11-20, step 4 of the animal life cycle: PS 5.1 reads UTF-8 files as Windows-1252 and writes ANSI (or UTF-8 with a BOM under `-Encoding utf8`), so an inserted "crèche" became an invalid byte in `CrocodileEntity.java` and `crocodile_models.py` got a BOM; it had to be repaired by hand.

**How to apply:** for many replacements in one file, run a short Python script with `open(f, encoding='utf-8')` and `newline=''`; check with `git diff` after. See [[powershell-commands]] for commands given to the user.
