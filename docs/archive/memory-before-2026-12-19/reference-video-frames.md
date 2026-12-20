---
name: reference-video-frames
description: "How Claude reads real-animal reference video in the browser pane (mute first; seek by time, the frame key fails)"
metadata:
  node_type: memory
  type: reference
  originSessionId: eb28a5fd-f53d-4ade-a2d9-b400dc84803f
  modified: 2026-12-04T03:01:36.154Z
---

Reference video for animations, without the user recording anything (tried 2026-12-03 on a YouTube warthog walk):
- **Mute before anything plays** (the user was jumpscared by the sound): `v.muted=true; v.pause()` on the page's `video` right after it opens.
- The browser pane must be shown (`show_pane` preview), or the hidden page doesn't advance.
- YouTube's `.` frame key did not step; setting `video.currentTime` and waiting for `seeked` works, then a `zoom` screenshot of the player (each screenshot is also saved as a file under the session's tool-results folder).
- Slow-motion videos give poses but not real timing; use a normal-speed one for timing.
- Wikimedia Commons is the source for real files (free licence, download needs the user's yes each time): many lion videos, none of the rock python.
Part of the animation-steps idea in [[animation-checks-rule]].
