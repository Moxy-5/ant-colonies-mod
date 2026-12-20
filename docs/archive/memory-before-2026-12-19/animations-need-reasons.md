---
name: animations-need-reasons
description: "Every clip plays for a real reason the animal senses (hunger, height, a rival, its home, a meal), never on a random timer or random pick"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 4e9c563a-ab7f-4a6f-ad18-995b1893d022
  modified: 2026-11-29T22:30:23.720Z
---

When putting a clip into the game, give it the real reason the animal does it, sensed in the game (it is hungry, it is low, a rival is in sight, it is over its home, it just ate, it is about to leave), never a random timer with random weights.

**Why:** the user, 2026-11-29, after the eagle's glide extras went in on a random 40/25/25/10 roll: "just to make sure we coded in the actual reasoning behind each animation so they show naturally".

**How to apply:** for each new clip, write down in the code why the real animal does it and trigger it from that. Timing inside a real state may vary (when in a rest it preens), but what it does must follow its state. A gap timer may limit how often, never decide what. Check Neon's handoff cards' "fire every N s" notes against this. Applies to every animal and every step of taking Neon's animations into the game (`claude/neon-anims`). Related: [[realism-first]], [[animal-motion-looks-first]].
