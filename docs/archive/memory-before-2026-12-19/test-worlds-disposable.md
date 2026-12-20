---
name: test-worlds-disposable
description: "The user's saved worlds (run/saves) are throwaway test worlds; no work to keep old worlds loading, deleting them is fine"
metadata:
  node_type: memory
  type: feedback
  originSessionId: f0f1167e-5533-486d-968f-d04f6c18e171
  modified: 2026-10-23T02:56:31.001Z
---

2026-10-22 (during the split, S1): "For future its fine to just delete my past worlds I only used them for testing it would be a pain to try and preserve them". This reversed the split plan's "old saved worlds keep loading": the old-world census and the name forwarding (registry aliases) were dropped.

**Why:** the user only ever plays test worlds; save compatibility work costs time before the trip and gives them nothing.

**How to apply:** don't build migration, forwarding or compatibility for old saves unless the user asks; in-game test checklists use new worlds. Deleting old worlds in `run/saves` is allowed when they are in the way (say so in the report). Keeping save names stable when it costs nothing is still fine. See [[harvester-cut-later]].
