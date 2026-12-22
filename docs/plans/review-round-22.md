# Review round 22: what the last reads could not see (planned 2026-12-21)

The user: "while other sessions finish up ... keep reviewing the code with 15 sub agents, lets first construct a thorough
plan". The rules every round shares are in `docs/plans/code-review.md`; this file holds only what is different.

## Why not the same read again

- Rounds 14 to 21 read the animals, land, trees, blocks and drawing, much of it twice. Round 20 found 3 A and 29 B faults,
  round 21 found 2 A and 19 B, and more and more of the rest is rare.
- About 59,000 lines (the ants' shared code, the termites, the Matabele) were last read 2026-11-23 to 11-28.
- About 3,900 lines are named in no reader's file: the elephant and a set of small new blocks.
- Fixes make faults: round 21's worst finding came from a fix made that same day. Its own 71 fixes are unread.
- Reading has never used the play logs, and they show things nobody has listed (below).
- 222 findings sit "behind the scenes", most a month old. Nobody knows how many are still true.

## Leads from the play logs (seen 2026-12-21; not yet traced)

Logs in `run/logs`, the newest from 2026-12-19, so before the fixes of rounds 14 to 21.

- "Tried to load a block entity for block ..." on thorn tree trunks: 857 to 8,421 times in each recent log.
- 161 logged slow ticks or frames in the last five logs: the middle one 243 ms, the worst 6.9 seconds.
- Five plants (savanna aloe, sansevieria, carrion starfish, balloon milkweed, alkali samphire) have 144 block states with no
  model, still so in today's files. Seen: `form=3,stage=sprout`. Perhaps states the game never uses; if one is ever placed,
  the player sees the purple and black block.

## The 15 readers

| # | Reads | Why |
|---|---|---|
| **New code** | | |
| 1 | The elephant: entity, goals, herds in new land, model, renderer, data | About 2,250 lines, never read |
| 2 | Every change since round 21 was read (after `05c180ee7`), animals: crocodile, hippo, lion, buffalo, impala, otter, fish, `PlayersOwn`, Astra's climbs | A fix is new code |
| 3 | The same changes in land, trees, blocks, drawing; and the small blocks no reader named (rock gong, rock art, salt, seep cress, fern, dust, pan tracks) | The same |
| **The ants' shared code** (`framework`) | | |
| 4 | Brain, the nest: `Colony`, `ColonyManager`, `Nest`, `NestPlan`, `NestWalls`, `NestLife`, `BuildLife`, saving | Last read in November |
| 5 | Brain, food and numbers: `FoodStore`, `FoodMap`, `Population`, `Brood`, `QueenCare`, `AwayLife`, `FieldLife`, `Neighbours`, `DangerMap`, `species/` | The same |
| 6 | Legs: all of `nav/` | The same |
| 7 | Body and fights: `AbstractAntEntity` and the rest of `entity/`, `entity/load/`, `fight/` | The same |
| 8 | All the shared goals: `entity/goal/` | The same |
| **Left over from rounds 20 and 21** | | |
| 9 | Animals: each "Not reached" list, among them `BuffaloGoals` from line 1010, the badger's, hyena's and cheetah's block moves, the spider's and water bug's two-body hunts | Named as unread by the readers themselves |
| 10 | Land and drawing: `KopjeShape`, `GroundHeights`, `SiteBiomes`, `SavannaRegion`, the end of `PanFeature`, `OxbowFeature`, the river features, the river animals' renderers | The same |
| **Stories across many files** | | |
| 11 | A week in the wild: every hunter, prey and carcass eater meeting each other (elephant, cheetah, hyena, vulture and crocodile are new to each other) | One reader per animal never sees two animals meet |
| 12 | The player as farmer and builder: pens, leads, breeding by hand, buckets, boats, planting, felling, building beside each animal and tree | What players do most |
| **Evidence** | | |
| 13 | The play logs and crash reports: each repeated warning and slow moment traced to its line of code, starting with the leads above | Real play, not guesses |
| 14 | Old open findings, rounds 1 to 5, against today's code: gone, still true, or worse than graded | Shortens the list |
| 15 | The same for rounds 6 to 13 and the old numbered bugs | The same |

**Left out:**
- `LionHunt`, the python's hunt and which animal spawns where: three sessions are changing them now. Whatever has reached
  `master` when the round starts goes to readers 2 and 11.
- Termite and Matabele code of their own, the raids and mounds: Astra redesigns them. A fault in shared code that
  Astra's branches also change (`FoodMap`, `Population`, `FoodStore`, `AwayLife` ...) is written as a note for Astra in
  `docs/reviews/`, not fixed here.
- Tests, tools, filming, the test commands, `savanna/climb`.

## How it runs

1. **Freeze the code.** One copy of `master` under `.claude/worktrees/review-22`. All readers read that copy, so other
   sessions can go on working. Minecraft's own source is copied beside this session's files first (today's copy is in
   another session's temporary folder).
2. **The brief** is round 21's (`round-21-readers/BRIEF.md`), with the ants' shared code let in, and three changes:
   - every reader first reads the sound parts and the findings already made for its files, and reports none again;
   - readers 13 to 15 get their own form: 13 one entry per log line, 14 and 15 one verdict per old finding with the line
     that proves it;
   - a finding must name what the player does to meet it. No such story: leave it out.
3. **Reading only:** no builds, no game, no tests. The PC stays free for the running sessions and for play.
4. **Saved as found:** each reader writes its own file in `docs/reviews/full/round-22-readers/` after every finding.
   Cut off by the usage limit, it is resumed, not restarted.
5. **Checked by the lead:** every A and every B against the code (rounds 20 and 21: only the A's). Doubles merged, wrong
   ones dropped and counted.
6. **Written up** in `docs/reviews/full/round-22-*.md`, `docs/OPEN-BUGS.md` made anew, committed and pushed.
7. **Fixes after, never during.** On a branch of their own, once the lion, python and animal-land sessions have merged.
   A and B first, then the C's that take a few lines. Each group of fixes: a build and the narrowest tests. Anything that
   changes how the game plays waits for the user.

**Model:** Opus for all 15 (the week's Fable allowance is at 95%).

**Cost:** about 3.8 million tokens for the readers, going by the 37 agent runs of the session that ran the last rounds
(9.4 million, about 255,000 each). The week stood at 64% used and the 5-hour window at 22% when this was planned.

## When to stop reading

If readers 1 to 12 bring no A and fewer than 10 B faults that hold up, the reading has done its work. The next step is then
long unattended runs of the real game and the user's own play, not a round 23.
