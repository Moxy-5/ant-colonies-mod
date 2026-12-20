---
name: agent-budget
description: "User's quota is tight; keep workflows small (critics ~4, reviews ~6), no code-writing fan-outs; a session once used 60 agents"
metadata:
  node_type: memory
  type: feedback
  originSessionId: facc8724-ac50-453b-a897-5857481c8235
  modified: 2026-11-26T05:57:12.261Z
---

Keep subagent/workflow use small and planned: about 4 design critics per plan, at most ~6 agents per review (3 readers + one skeptic per grade A finding), 0 agents for writing code, tests or searches I can do myself. No loop-until-dry, no 3-vote juries.

**Why:** the user, 2026-11-25: a session under ultracode used 60 subagents and "my quota is crying"; they want agents used "effectively". Ultracode's own guidance says cost is no constraint, so it must be overridden by this.

Update 2026-11-25 (same day): "you can honestly use a natural workflow whenever you want to this session ... just keep it to 6 agents and below". So: workflows on my own judgment are fine, hard cap 6 agents per workflow.

Update 2026-11-25 (evening): after allowing up to 30 for the gait rule, the user stopped it mid-run: "no more sub agents my quota is about to fill". Use no subagents or workflows until the user says the quota is back; do the checks inline, one at a time.

Update 2026-11-25 (later, quota back; the user asked "how many?" for code reviews): the agreed review setup is ONE review chat at a time (4 Fable chats each spawning subagents is what burned the quota), 3 Opus readers per round each with its own files (4 for a big system), none for fixes, and I check each grade A finding myself against the lines named (no checker agents). For a pivotal system the user asked for 2 Fable subagents on top ("the brain is pivotal ... it's worth it"): give them cross-part threads (tick near/away; save/reload/lifetimes), not the same files again. Round 1 (16,600 lines) cost about 1.2M subagent tokens this way and the Fable threads found the best findings. Ask or say so before adding Fable readers to a system the user has not called pivotal (my reading: the framework rounds are the pivotal ones).

**How to apply:** even with ultracode on, size every workflow to the budget written in the plan (first: `docs/plans/lion.md`, "Agent budget"), and say the agent count before launching. Suggest a `+Nk` token cap on workflow turns. Related: [[judge-the-code]], [[test-servers-while-gaming]].
