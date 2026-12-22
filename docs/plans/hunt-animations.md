# The hunting animations: who makes what

22 December 2026. How an animation is made: `docs/ANIMATION-GUIDE.md`, which grew out of this plan. What was missing:
`docs/handoff/hunt_clips_request.md`.

Four sessions, one animal each. Only the owner changes an animal's files, so two sessions never write the same clip file. Nothing is merged
and no Java plays the clips until the user has seen them.

| Session | Branch | Owns | State |
|---|---|---|---|
| Lioness | `claude/lioness-hunts-081210` | lioness, impala, warthog | the impala's catch done, the user liked it; the warthog under way; then the gemsbok |
| Hyena | `claude/hyena-moves-22407a` | spotted hyena | `run_bite` and `feed_tug` done, "perfect", locked; next is the game code |
| Cheetah | `claude/cheetah-moves-896778` | cheetah | the meal and the panting done; a lookout under way |
| Gemsbok | `claude/gemsbok-moves-7acd28` | gemsbok | set up in the engine, its trunk can bend; the hyena pack's hunt on it, one scene for all of them, under way |

Dropped by the user: a general `cling_pull` and "held" clips made to fit any hunter. Each hunter and prey get a scene of their own.

The hyena's and the cheetah's makers (`tools/*_models.py`, `tools/*_anims.py`) are on `master` only once those branches are merged; they were
taken file by file from `neon/studio`, and that branch is never merged whole.
