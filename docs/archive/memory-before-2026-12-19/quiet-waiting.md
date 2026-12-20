---
name: quiet-waiting
description: "don't post \"Waiting\" replies for every background timer/monitor event"
metadata:
  node_type: memory
  type: feedback
  originSessionId: c3c5fb78-0cc5-4f8d-a768-9d9d9e8e253f
  modified: 2026-10-16T01:02:06.037Z
---

Don't answer each background monitor or timer event with "Waiting." (user, 2026-10-15: "you dont gotta type waiting after a timer lol").

**Why:** a reply on every event is noise in the chat.

**How to apply:** while a long test run is going, don't use a chatty Monitor that fires on every log line. Wait for the background command to finish (one notification), and only speak up when there's a real result or a failure.
