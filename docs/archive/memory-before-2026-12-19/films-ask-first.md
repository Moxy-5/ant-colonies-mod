---
name: films-ask-first
description: "No in-game films at all until the user says so (2026-12-09 rule); when allowed, one at a time, never several in parallel"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 2f0e8281-ccc0-4ceb-b476-cb7acd7df337
  modified: 2026-12-09T10:11:58.060Z
---

**Since 2026-12-09 no filming until the user says so** (the user: "no filming until my say so as a rule", when sending the moth to its own linked session). No `./gradlew runFilm`, no `verify_animal.py` or `guard_films.py` films, no `tools/film.sh`. Offline checks (`clip_check.py`, `body_plan.py check`) and game tests still run. Write the `.film` scenes as usual and list in the report which wait to be filmed. The rule is also in CLAUDE.md, so linked sessions see it.

**Why:** the user's call; it overrides the film half of [[animation-checks-rule]] until they lift it.

**How to apply:** before any film, check whether the user has since said to film. When they have: films' Minecraft window is capped at 60 fps (since 2026-11-25), so one film needs no lag warning, but never run several films in parallel and stop one at once if the user reports lag (2026-11-25: parallel films made the PC "like dying"). Tests on servers are separate: [[test-servers-while-gaming]]. Related: [[agent-budget]].
