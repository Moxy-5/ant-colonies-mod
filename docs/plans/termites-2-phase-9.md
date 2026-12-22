# Termites 2.0: the plan to Phase 9

21 December 2026, by Claude with three review agents. **A proposal: nothing here is built yet.** Read [the full review](termites-2-review.md) first for the reasons behind it.

## The first rule (yours)

**Phase 9 fixes bugs. It does not change an idea or a behavior.**

- **A bug** is when the termites fail to do what you and Astra designed: a worker gets trapped, a load is lost, a scene freezes. Claude fixes those and tells you.
- **Anything that would change** how they look, move, act, feel, eat, grow or fight is not Claude's to change, even when it would run faster or be simpler. It goes on a list and comes to you after the scan, with what you would see in the game either way. Until you answer, it stays as designed.
- **When it is not clear which one it is,** it counts as a change, and it comes to you.

## What Phase 9 must prove

A player can live beside these colonies for weeks. They leave, come back, raid, restart the game, and the colony is still alive, still fast, and **still itself**: the nurse still trembles, the last carrier still gets home.

So there are two kinds of pass, and both are needed:

- **It holds.** No lost or doubled termites, food or eggs. No freezing or slowing down.
- **It lives.** The moments you approved really happen where a player can see them.

## Why not start measuring today

Measuring now would test the wrong game. The two test games are not joined, the characters in them are the old ones, and a known fault is starving workers. Astra's handoff says the same: formal measuring is blocked until the exact game and models are settled. There is useful work to do first, and some of it can start now.

## The road

### Step 1. Make the work safe (done)
Everything of Termites 2.0 is copied to `D:\Termites 2.0 backup 2026-12-21`. All 30 folders match the originals. It is a second drive in the same computer, so it protects against a dead drive but not against theft or fire. GitHub is set aside for now, as you asked.

### Step 2. Three small jobs, side by side
None of these changes how the termites play, and each happens in its own copy.

- **The measuring tool** (Astra's first assignment for me). It writes one line per interval: population, food, slow moments, failed walks and its own cost. A small reader turns that into one table. It says "missing" when something is missing, and never guesses.
- **Find the trapped worker.** Replay the test that starved two workers, about 15 minutes a try. This time, log who is stuck, where, and what they were trying to do. Two tries at most, then move on: the joined game is tested for it anyway.
- **First look.** One nurse, Minor B, beside one Sentry in the game: standing, walking, one meal, the double flick. It proves both the cube way and the smooth way. Then twelve Sentries at once, to time them.

**What came out (2026-12-21).**
- The measuring tool works: `python tools/run_report.py` (its first lines say how).
- The trapped workers are found: `docs/reviews/termites-2-trapped-workers.md`. The fix waits for the joined game.
- Sentry and Minor B are in a test game on the branch `claude/termite-first-look`, exactly as approved. Twelve of them take about 4 ms of the 16.7 ms a frame has at 60 a second (3.6 and 4.2 in two rounds; twelve of today's minor soldiers take 1). Twelve Sentries with 35 Minor B: 6 to 7 ms. Forty Sentries: 11 to 14 ms. No simpler Sentry is needed for a raid's dozen.

**You look at:** whether they belong together, whether you can read the flick from where you normally stand, and how they look by day, in the dark nest and when hurt.

### Step 3. One game
First join the Phase 8 game with the Phase 7.1 repairs, and test. Then add today's normal game, and test again. A trial run on paper found that the two termite games clash in only **three files, one spot each**. One of them decides what happens when two colonies claim the same name on loading. A wrong choice there could lose or double a colony, so Astra looks at all three.

After each joining, the same short colony test shows whether anything changed by accident. The result is the first candidate. It gets a name, and every result says which candidate it came from.

**Your own worlds stay safe.** The candidate stays out of your normal game, and only copies of worlds are opened with it. A few of Astra's changes reach ordinary colonies too, for example how Matabele scouts search. Before anything goes into your normal game you get the full list of those, in plain words.

### Step 4. Fix what is known
- The trapped workers, on the joined game.
- Then every fault Astra's notes list as open gets one of three verdicts: fixed, accepted, or shown to be wrong.
- Restart the game with a grown colony, and try one on natural ground instead of the raised test platform.

### Step 5. Let a colony grow up
Three runs, with no balance changes:

| Run | What it answers |
|---|---|
| Two colonies to day 25, every termite real | Do they reach 150, and what holds them back? |
| The same, with 50 real termites and the rest as numbers, as in your game | Is the real game different? Nobody has checked |
| One prepared colony of 150, for two days | Do flights start? |

The fields fixed the shortage of grass. What we still need to see is spare food in the garden: a big soldier needs 3 spare tips, and none of the 288 later checks in the big-field colonies found 3. After these runs the numbers come to you and Astra. Nothing about food, soldiers or flights changes before you say so.

### Step 6. Bring the family to life
In slices, and you look at each one in the game before the next begins:

1. Minor B, Cutter and Dumpling
2. Sentry, then Tunnel Guard
3. The other young
4. The king and queen
5. The winged males and females and their young. You decided the whole family comes before Phase 9, and these are still to be designed

- **Every scene goes in the way you approved it.** Nothing is trimmed, sped up or simplified to make it fit. If one cannot play that way in the game, you see it first and you and Astra choose.
- **Your direction of 21 December stays:** small gestures are reused and the code handles the everyday choices. Which ones, and how rare the special scenes are, is for you and Astra to say.
- **Never lost by accident:** the nervous nurse, the golden bead, the double flick, *Raising Dumpling*, *Room for Two*, *Am I Too Big?*, the last carrier, the finder and the big worker who confirms the find.
- **Built once, with the first meal:** the code that lets two termites meet for a scene, and part cleanly if an alarm goes off.

### Step 7. Close Phase 8 and freeze
You and Astra approve one exact game with one exact set of models. This is the second candidate, and the one Phase 9 measures. No changes after that except fixes.

### Step 8. Phase 9 itself

| Test | What it must show |
|---|---|
| 1, 2, then 4 colonies | The game keeps up |
| Two players watching different nests | Both nests stay whole |
| A raid with a loaded carrier, then save and reload | The load is delivered, dropped or lost with its carrier, never doubled |
| Four colonies alarmed at once, in the rain | No freeze, and every worker finds a way home |
| You walk away, for one day and for ten | No jump, no loss and no pile-up when you return |
| Dry season into wet | Food runs short and recovers |
| Close the game and start again with a grown colony | Everyone is where they were |
| The sealed fork and the first five, once more | The first promises still hold |
| Scenes interrupted halfway | Nobody freezes, no egg or meal is lost |
| A raid watched from close by | Aim for 60 pictures a second. Raids are tested for safety and speed only, since you will redesign them |

**Speed target, from Astra's notes:** the game world has 50 thousandths of a second for each step. At least 95 of every 100 steps must fit, with the approved models in place.

**The rule when something fails:** stop at the first failure, fix only that, add one test for it, and repeat only that scene.

## Who does what

| | |
|---|---|
| **You** | Judge every look in the game. Decide on food, soldiers and flights |
| **Astra** | Models, clips, sound and termite design. Checks the joined game keeps the design |
| **Claude** | The measuring tool, the joining, the fixes, the smooth drawing code and Phase 9 |

The joining and the fixes go beyond Astra's handoff, so they need your yes and a word with Astra first.

## Choices already made

- **Smooth soldiers stay.** GeckoLib moves the bones and our own code draws the armor. The code check found no blocker, but nobody has seen it run. My first estimate of about 4 thousandths of a second for twelve Sentries was hopeful. It is more likely between 5 and 16, out of about 16 for a whole picture. So the approved Sentry goes in first exactly as she is, and we time her. First we try speedups you cannot see. If that is not enough, a lighter version, or a simpler one for far away, is your choice, side by side in the game.
- **Look for the trapped worker now, fix it after the joining.** The agents disagreed on this at first. If the bug vanished after the joining, nobody would know why. But a fix made in one of two games has to be made again in the other.
- **The measuring tool stays small.** No charts and no dashboards.

## What you have decided (21 December)

- **The first flight** after about 22 game days, or 7 hours of play, is right.
- **The king's last stand** waits for the Matabele redesign, which you will do with Astra. Phase 9 leaves raids as they are.
- **Food.** The grass shortage in the simulations was fixed by the big dry-grass fields, and those fields are the normal test from now on. No food rule changes. Spare food in the garden is only counted, because soldiers and flights need it. If they still cannot happen as designed, the numbers come to you.

## Still yours to decide, much later

When Termites 2.0 becomes the normal termites in your own worlds.

## One thing to test when it goes in

**The garden handoff.** The film you approved is an offline animation. The game code has its own early version of one worker passing grass to another at the garden, tried only in short tests. The film and the code have never been put together. That happens with Cutter in step 6, following Astra's design: a lone worker can still do the whole job, and nobody has to wait for a partner.

## Saved for when the models go in (step 6)

- **A far away model** of the soldiers, wanted by the user. Shown side by side first, so the swap cannot be seen.
- **Faces nobody can ever see.** About 1,166 of Sentry's 8,028 triangles are buried where parts overlap. Leaving them out saves up to 15% and changes about 1 pixel in 2,300; those few go back in.

## Not in this plan

New lands, moving old colonies over, the Royal Guards, the Matabele redesign with the king's last stand, the Molting Lab, and lava or TNT. All are saved, none is dropped.
