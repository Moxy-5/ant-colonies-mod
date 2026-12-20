---
name: game-balancer
description: "Think like a game balancer too: real nature is balanced by evolution, the mod's numbers (distances, nest spacing, food) are not, so check they fit together"
metadata:
  node_type: memory
  type: feedback
  originSessionId: c30799e8-51ad-4dc5-b50e-75f4d770a596
  modified: 2026-11-05T01:34:15.795Z
---

Besides the ant nerd and the Minecraft coder, think like a game balancer (user, 2026-11-04, "nature is naturally balanced by evolution but you gotta think about how far away each termite nest is").

**Why:** real numbers are balanced against each other in the wild (many termite species, feeding sites everywhere); the mod copies only some of them (one termite species, mounds every 96 blocks), so a real number on its own can leave a colony starving or a feature never happening.

**How to apply:** for every distance, rate or size, check it against the others it meets in play: e.g. Matabele scout reach (32 to 96) vs termite mound spacing (`termite_mounds.json` structure set, 96-block grid) vs how far the feeding spots lie from a mound; prey per raid vs hunger per day. Say in the report what fits and what does not. Related: [[realism-first]], [[decide-dont-ask]].
