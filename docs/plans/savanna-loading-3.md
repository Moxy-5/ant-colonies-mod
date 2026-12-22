# Savanna loading, round 3 (planned 2026-12-22, night work from 1:31 AM, branch `claude/new-land-speed`)

Goal: new worlds start sooner and new chunks show sooner. The land must come out the same, block for block. Nothing of
the termites, the Matabele ants, Neon's or Astra's folders is touched. The user wants subagents used and set no usage cap.

## What the user's own logs show
| new world | whole start, click to joined | of that, the spawn search |
|---|---|---|
| Dec 17 | 21.3 s | 12.9 s |
| Dec 18 | 10.7 s | 5.9 s |
| Dec 19 | 11.1 s | 6.7 s |

Freezes while playing: the longest 6.9 s (Dec 17) and 2.9 s (Dec 18). All three logs are older than the newest lands
and animals. Round 2 and the Dec 18 round (`e5e7d4e1c`) are in; do not redo them.

## Steps
1. **Measure today's `master`** (`tools/flight.sh`, at least 3 seeds, one run at a time, nothing else of ours running):
   world start, spawn search, land in view, chunks a second, stalls, and which land and which feature costs most.
2. **Find (4 readers, read-only, one part each):** the spawn search; giant trees, floodplain trees and structures; the
   features (kopjes, highland, steppes, pans, plants); animals and other things laid with new land.
3. **Doubt (4 checkers, one per reader):** each tries to prove its reader's finding wrong against the code and step 1's numbers.
4. **Fix, biggest first,** one fix a commit, each measured on the same seeds. Up to 3 fixers, each in its own copy and
   files. A fix that does not show in the numbers is taken out. Two failed tries on one idea: drop it, note it.
5. **Prove the land is the same** (blocks and biomes, several seeds), build, then only the `worldgen` tests and the
   categories of what changed. 2 reviewers read the whole change.
6. **Finish:** merge into `master` only if all passes; morning report with before and after.
7. If time is left: general speed (server tick and drawing) of the animals, never the termites or Matabele ants.

## The user's word for the night (2026-12-22, about 00:35)
- Full freedom to optimize the whole game, not only loading, however the team likes. No cap on the work or the agents.
- The only two limits: **models must look the same, and nothing of the Matabele ants or the termites is touched.**
- Do not stop to ask. Keep going until the usage limit hits or the team is truly content with how the game runs.
- Run it as a team of Opus agents: they check each other's work and bring their own ideas for doing it better. So after
  each round of fixes: measure again, ask the team for new ideas, doubt them, build the best, repeat.
- `claude/fix-freezes-6883be`: the user said yes to merging it into `master`. No other session's branch has a yes.
