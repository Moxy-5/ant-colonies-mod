---
name: harvester-cut-later
description: Red harvester ant and its desert mod were taken out 2026-11-23 (tag harvester-last); Matabele is the savanna ant; Deep Soil stayed as framework ground
metadata:
  node_type: memory
  type: project
  originSessionId: 649ee798-2aa7-4a25-b137-bf2bd62f6e49
  modified: 2026-11-24T05:19:07.382Z
---

2026-11-23: the user said "Start the removal": the red harvester ant and its desert mod (`desert\`, `desertcolonies`) are out of the mod (branch `claude/harvester-removal-49898c`; merged into `master` only on the user's word). Everything is kept at the git tag `harvester-last`; its design is in `docs/archive/harvester.md`; the account is `docs/plans/harvester-removal.md`.

History: the harvester never fitted the savanna (a North American desert ant); the Matabele ant replaced it there (M8). Apex part 4 (reshaping the ants) was dropped.

**Why:** realism, and no point carrying code nothing in the game uses. It may come back one day as its own desert mod on the framework.

**How to apply:** do not look for harvester code, tests or the `antnest` category; shared tests run on Matabele minors and termites. Deep Soil (the soft ground under dirt that termites dig) is the framework's `colonyframework:deep_soil` now. Lesson from the removal (BUGS 309): before deleting a mod, list what it puts into every world (world features, shared tags) and unpack `.nbt` files before searching them. See [[apex-aims]].
