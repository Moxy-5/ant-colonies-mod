---
name: decide-dont-ask
description: "Claude makes the picks itself from real biology; ask the user only big game-changing calls, never questionnaires"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 404e5254-9b21-4255-8f70-06b0ec95de41
  modified: 2026-10-26T00:58:01.959Z
---

From 2026-10-25 Claude decides looks, numbers, timings and small behaviours itself, by what the real species does, and notes them as "my pick". The user is asked only when a choice changes how the game plays or looks in a big way, or departs from real biology; one or two questions at a time, never a questionnaire or 5 versions to compare. Inside the step at hand Claude may add realistic details that fit (like the full-authority overnight session the user liked), but never changes what the user already confirmed in-game, never wanders outside the step, and lists every addition in plain words so the user can veto it.

**Why:** the user said "all the constant planning has just fried my brain" and feared spending all their time for "a buggy mess in the end". The flood of small decisions (heads A-E, jaws 1-4, nine-question nest questionnaire) was the burden, not the code.

**How to apply:** default to deciding; finish line is M8 playable (through step 4, scouts and raids), everything after is optional. Short one-page status in `docs/STATUS.md`. Related: [[realism-first]], [[idea-partner-mode]].
