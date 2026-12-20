---
name: guard-films-only-touched
description: "Run only the guard film scenes a change can touch; animal-only changes run none; the user isn't working on ants/termites right now"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 99851061-0fad-4710-a49d-60420c5a1084
  modified: 2026-11-19T15:31:34.851Z
---

Run only the guard film scenes (`tools/guard_films.py run <scenes>`) whose insect the change can actually move; a change that touches no insect body (animal work) runs none; the whole set only before a merge into master. The user, 2026-11-19: "could we also only run the guard film that code touches make that a rule".

**Why:** the full run takes about 6 minutes and wipes run-film/screenshots; the user also said the same day "I dont care about the ants and termites right now im gonna fix them later", so ant-scene changes (r_crowd_space, s_carry_down) were not chased.

**How to apply:** before filming guards, list which insect scenes the edited code reaches; for shared camera code (FilmDirector) that changes nothing about how insects are drawn, skip. Rule also written into CLAUDE.md's guard films line. Related: [[animal-motion-looks-first]].
