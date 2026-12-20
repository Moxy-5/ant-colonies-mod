---
name: perf-targets
description: "User's real-mob targets per species (termites 50-60, leafcutters/army ants 100-120) and measured cost per mob"
metadata:
  node_type: memory
  type: project
  originSessionId: 0f9e04ce-36f1-4e53-9812-13b01a18b959
  modified: 2026-10-18T08:36:51.248Z
---

User (2026-10-14): fine with 50-60 real termites per colony; the big targets are future leafcutter ants and army ants at 100-120 real mobs each. Animations not made yet (FPS work waits).

Measured with `/antcolonies stress` (branch `perf-measure`): about 0.02-0.025 ms server time per real insect, linear up to 500 in one colony (500 = 15.9 ms whole server, out of 50). Only colonies in loaded chunks cost anything.

User's PC (2026-10-18): i9-10850K, RTX 3080, 64 GB RAM (they call it mid tier; it is well above a typical Minecraft player's). Drawn-only ants (M8 step 3): measure on it, but keep a "most drawn insects" setting so weaker PCs can turn it down.

**Why:** plan step order and caps should aim at the 100-120 species, not termites.
**How to apply:** measure each new species with the stress test; keep busy-mob costs (route searches on long trails, raids) in check via shared trails/scent maps.
