---
name: animation-checks-rule
description: "animations: one offline clip check, only for clips Claude made or changed; no in-game films unless asked (2026-12-19, replaces the frame-by-frame hard rule)"
metadata:
  type: feedback
---

An animation is checked offline once (`python tools/clip_check.py`), and only if Claude made or changed the clip. Neon's approved clips go straight in. No in-game films unless the user asks.

**Why:** the user, 2026-12-19: "its only the animations there are so many tests ... it takes 2 hours to put anything into the game". The old hard rule (2026-11-19: offline check, then films from three sides, tick-by-tick reading, joint measuring) was cut when CLAUDE.md was rewritten to ten rules; the user judges animations by eye in play.

**How to apply:** CLAUDE.md rule 7. Do not bring the frame-by-frame steps back unless the user asks for them. Related: [[films-ask-first]].
