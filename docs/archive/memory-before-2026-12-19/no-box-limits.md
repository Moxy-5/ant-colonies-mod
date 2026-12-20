---
name: no-box-limits
description: "the user doesn't care about the box budget for animal models; looks win over the 150/250/400 box counts"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 6a465672-8d5b-41b4-ac9e-dc85ddb0b38f
  modified: 2026-11-30T21:38:04.373Z
---

The user does not care about box limits on models (2026-11-30, the guineafowl: "I dont care about block limits").

**Why:** they judge models by how they look; the box budget in `body_plan.py boxes` only warns anyway.

**How to apply:** don't trim shape or detail to stay under a box budget, and don't present box counts as a constraint. If a model's box count could really cost frame time (a big flock or herd near the player), say so once with the measured number rather than cutting detail. Related: [[judge-the-code]].
