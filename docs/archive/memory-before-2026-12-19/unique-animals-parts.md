---
name: unique-animals-parts
description: "every animal must look like its own species; the parts library shares building methods only, never bodies"
metadata:
  node_type: memory
  type: feedback
  originSessionId: dec5c47e-6090-423c-9065-92d010f7e5bb
  modified: 2026-11-19T11:02:57.626Z
---

The user worries that reusing model parts (tools/model_parts.py) makes animals look alike or janky ("all of the animals I'm choosing are unique", 2026-11-19, e.g. a chameleon built from the monitor's parts).

**Why:** the user picks each animal for what makes it distinct; a borrowed body part that doesn't match the real animal ruins it.

**How to apply:** use a library part only where it fits the new animal's real build, with that animal's own numbers in its own maker; where it doesn't fit (a chameleon's two-bundle grasping feet, a coiled tail), make a new part and add it to the library. Say in the report which parts were reused and which were new. Related: [[realism-first]], [[judge-the-code]].
