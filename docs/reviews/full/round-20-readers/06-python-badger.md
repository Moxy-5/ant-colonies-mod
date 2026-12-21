Round 20, reader 6: the rock python and the honey badger, the second read.

**What I read.** In full: `RockPythonEntity`, `RockPythonMind`, `RockPythonHunt`, `PythonNavigation`, `HoneyBadgerEntity`,
`HoneyBadgerGoals`, `SnakeRail`, `RailedSnake`, `SnakeWay`, `BlockColumns`, `RailedBody`, `Duets`, `Placement`, `ClipMap`,
`GroundTop`, `RockPythonModel`; both life, spawn and loot files, the duet table, the python's body plan. In part: the
warthog's half of the hunt (its lure, its duet, its evening walk home, its grazing), `HoneyBadgerModel`,
`RockPythonRenderer`, `MoveRider.cut`. Nothing was run: every finding is from reading.

Short names: S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.

### 1 (B, proven): a coiled or sleeping python that is hit snaps straight in about half a second instead of uncoiling
**In play:** hit a python that lies basking, in its shade coil, or asleep after a meal. The whole snake goes from a coil to
a straight line in about half a second (its head comes out 2.5 to 5.5 blocks away, by its size) and is off. It should unwind first
with its uncoiling clip, which lasts 2 seconds. When it is only pressed, not hit, it does unwind properly.
**Where:** `S/animal/RockPythonEntity.java:713-714`, `:685-693`, `:437-446`, `:567-577`; `S/animal/RockPythonMind.java:185-191`
**Proof:** a hit on a coiled python always means flight (`hurt`, 713: `coilSpot() != null`). `flee` sets it to CALM at once
unless it is in the middle of a strike (690-691). `setDoing(CALM)` from a coiled doing calls `uncoil()` (444-445), which puts the box at
the head's place and clears the coil (570-573). The flight's own rule, "out of a coil it unwinds first (its coil_out)"
(Mind 186-187), asks whether it is still coiled, and by then it never is: every caller of `flee` goes through 691 first,
and a strike is no coil, so that line can never run. On the screen the coil's drawing is let go when the box arrives
(588-599), the rail is laid straight (829-831) and has the whole body within 6 ticks (850). The plan says this very jump was
found and cured (`docs/plans/rock-python-game.md:77`: "jumped 17.3 px at the tail: it unwinds with `coil_out` first"). The cure
was undone by line 691 from the first commit on (4e78d72cc has both). The offline checker lists `coil_out` to
`slither_fast`, not the change the game really makes.
**Tried to refute:** looked for a caller that keeps the coil: the retreat (Mind 285-289) unwinds before it calls `flee`,
the swimming case (116) is never coiled, the strike case (319) is never coiled. Only the hit is left, and it always snaps.
**Fix:** in `flee`, leave a coiled doing alone (`if (!coiledDoing(doing()) && (doing() != STRIKE || !busy()))`); the flight's own
line then unwinds it. It changes play a little: the snake needs 2 seconds (5 from its deep sleep) before it leaves, so it can be hit
once or twice more.

### 2 (B, proven): the python threatens and flees from people far above or below it
**In play:** stand on a roof, a cliff or in a tree up to about 14 blocks over a python, fly over it in creative, or mine under it:
it rears up and hisses at you as if you stood beside it, and after 10 seconds it leaves its rest and flees. Right above or
below its coil it retreats almost at once. Beside a base with a cellar or a mine it gets no rest and its evening hunt is broken off.
**Where:** `S/animal/RockPythonMind.java:100-106`, `:249-255`, `:296-303`, `:318-320`; `S/animal/RockPythonEntity.java:624-630`
**Proof:** the watch takes everything in a box 14 blocks each way, up and down too (more for a giant: 14 times its size, line 100).
How near something is, is then measured along the ground only (`distanceFrom` uses x and z, 628-629). Someone 12 blocks
below and 2 aside counts as 2 blocks away: noticed (102), a foe (111), inside the warning reach of 5 (254), so the warning
goal starts; the fortress or the hiss (299, 322), and flight after 200 ticks (300-302 and 286-287, or 318-319). A warning also ends a hunt,
and three in an evening end the evening (`RockPythonHunt.java:636-642`, `:191`).
**Tried to refute:** no height or line-of-sight test on the way; only the strike itself asks for height (649). The warthog's
watch measures the true distance (`WarthogGoals.java:112`), so the python is the odd one out.
**Fix:** in `look`, skip anything more than about 4 blocks (my pick) above or below it, or count height in `distanceFrom`. On
level ground nothing changes.

### 3 (B, likely): a second cause of BUGS 643: the python picks its ambush for where the warthogs stand at 16:00, but they only walk home at 17:30
**In play:** even where the ground is flat enough, the family often comes home another way and walks past out of reach.
**Where:** `S/animal/RockPythonHunt.java:188-199`, `:232-234`, `:249-259`, `:448`; `S/animal/WarthogEntity.java:626`, `:635`;
`S/animal/WarthogGoals.java` (`GrazeGoal`)
**Proof:** from 16:00 (10000) the python looks every 5 seconds and keeps the first plan that fits (188-199); it lies on the line from
the leader's place at that moment to the burrow (232-234, 255-259), 5 to 14 blocks out. The plan is never looked at again while it
waits. The family grazes on till 17:30 (11500), 75 seconds later, in legs of 3 to 6 blocks with 10 to 20 seconds between, in
random directions: by my estimate about 10 blocks from where it was. A young one is taken only within 3 blocks of its spot (448). From
15 blocks out, a shift of 10 sideways turns the way home by about 34 degrees: at a spot 5 blocks out that is 2.8 blocks
aside (just in reach), at 8 out 4.5, at 14 out 7.8 (missed).
**Not settled:** how often it matters. The python's soaks never got as far as one ambush, so this cause has never been measured.
**The first cause, for the record:** the open bug's short text is out of date. It says the young are always too big; that was
cured on 2026-12-10 (`docs/BUGS.md`, the entry's last note). What is left is that the meal needs a flat, open circle about
10 to 20 blocks wide near a burrow (`Duets.misfit`, 513-538) and the soak tried about 800 spots and found none. Reading the code confirms that: one
step of one block, or one bush with a solid shape, anywhere in the circle refuses it.
**Tried to refute:** the spots nearest the door are tried first (256), which helps, and the line is tried turned up to 24 degrees, but only to
find flat ground, not to follow the family.
**Fix:** cure the flat circle first (the user's call, already asked). With it: while it waits, look again shortly
before 17:30 and move if the family has gone round, or only take spots within about 6 blocks of the door, where all ways
home meet. It makes hunts more frequent, nothing else.

### 4 (C, proven): the python swallows a young warthog the player has named or has on a lead
**In play:** a piglet you gave a name tag, or lead about, is drawn off and swallowed whole: no drops, no death message.
**Where:** `S/animal/RockPythonHunt.java:176-179`; `S/animal/CrocodileEntity.java:2683-2687`
**Proof:** `prey()` asks alive, young, out, free, not running and the size; not the name or the lead. The young is then taken out of
the world (`F/entity/body/Duets.java:841`). The crocodile had the same fault (R9-5) and got a shared rule for it, `playersOwn`;
only the crocodile uses it.
**Tried to refute:** neither the lure nor the duet's start asks either. Hunts are very rare today (BUGS 643), hence C.
**Fix:** `&& !CrocodileEntity.playersOwn(w)` in `prey()`. Named and leashed young are then safe.

### 5 (C, proven): a fence or wall built round a coiled python does not hold it
**In play:** build a pen close round a coiled python. When it uncoils, its head is put 2.5 to 5.5 blocks away (by its
size), past the fence, or inside the wall, where it takes damage until it is out. Leaving the world while it lies coiled does the same.
**Where:** `S/animal/RockPythonEntity.java:567-573`, `:1151-1158`
**Proof:** coiled, its box stands on the coil's middle (556-563). `uncoil` sets it back at the head's old place with no look at what is
there now or between (571); the save writes that same place (1153-1158). Coiling does check for room (561), uncoiling does not.
**Tried to refute:** `setPos` in Minecraft moves without any collision. R14-16 names the missing check for a python that was
moved; here nobody moves it, and that finding's fix would not help.
**Fix:** in `uncoil`, go to the head's place only if the way there is free (a `move` or a clip test), else stay on the coil's
middle; the same place for the save. No change in the open.

### 6 (C, proven): the python and the badger bite through walls, doors and glass
**In play:** stand right against the inside of your one-block wall with a python facing you just outside: it hisses at you through the wall and
bites you through it. The badger snarls and snaps the same way; through a door, a pane or a fence more easily still.
**Where:** `S/animal/RockPythonEntity.java:644-654`, `:664-682`; `S/animal/HoneyBadgerEntity.java:380-400`;
`S/animal/HoneyBadgerGoals.java:113-122`, `:277`
**Proof:** neither asks for a line of sight, neither when it notices someone nor when the bite lands. Python at size 1, both touching the
wall: from its middle to the player's near side 0.3 + 1 = 1.3 blocks; the strike starts within 1.9 (649) and its reach goes to 1.6
(670-674). Badger: 0.375 + 1 = 1.375, his bite lands within 1.45 (117, 388).
**Tried to refute:** Minecraft's own melee goal does ask (`MeleeAttackGoal.canPerformAttack`, 166-168); these animals do not use it.
**Fix:** `hasLineOfSight(target)` in the two bites and before a warning starts. No change in the open.

### 7 (C, proven): dig the ground away under a python lying stretched out, and its body stays hanging in the air
**In play:** dig under, or put a block into, the back half of a python lying uncoiled: the body does not sink or give way until the snake crawls off.
**Where:** `F/entity/body/SnakeRail.java:396`, `:441-445`, `:545-551`, `:587-593`, `:650`
**Proof:** the ground under each point of its track is read when the point is new (396, 413-424) and again only if the line itself
moved there (546). Everything more than about 1.5 blocks behind the head is held at the height it had (650, 445, 587-592).
The line is laid afresh only after growth, a jump of over 2 blocks or a clip that had the body (`RailedSnake.java:67-81`).
**Tried to refute:** the blocks are read anew each tick (`BlockColumns.around`), but the held points never ask for them. R14-16 has the same look for a
coiled snake, by another cause.
**Fix:** while it lies still, now and then (once a second) look whether the ground under the held points has changed, and if so lay those points again.

### 8 (C, proven): a python killed while it hisses goes on hissing dead
**In play:** kill it in its hiss or its coiled fortress: one or two more hisses come from the dead body.
**Where:** `S/animal/RockPythonEntity.java:764-767`, `:1022-1028`
**Proof:** the dead body ticks on for 88 ticks (death clip 36, blend 12, 40 more); nothing changes its doing at death, and the hiss is
played every round of the clip (56 ticks for the open hiss) with no look at whether it lives.
**Tried to refute:** its goals stop at death, so nothing calls it off. It is the same missing question as R14-18 (the dead bite).
**Fix:** one `isAlive()` over both the bite and the hiss, with R14-18.

## Sound

- **R14-8's fix is right and whole:** a rest goes on only if the head still lies within 1.5 blocks of where it came to rest, coiled or not;
  otherwise a new spot is looked for, and the coil's ground check now refuses water.
- R14-15 to R14-18 are still open in this copy, as their file says; not reported again.
- **The hunt, step by step.** Going, creeping, waiting: each has a limit on tries or time, and 18:30 ends it. Lure: 160 ticks, then
  let go. Duet: python hurt, dead, unloaded or in another dimension, or the young the same: the other half is cut on its next
  tick; before the limp the young runs hurt, after it dies. A `/tp` in the duet is put back on the stage. Nothing of the duet is saved, so a reload
  frees both. After the swallow a cut keeps the meal (but see R14-17 for a reload).
- The duet's flat-ground check and the grub, shade and water searches ask whether land is ready before reading it; the height search does not load land.
- The python's hunger goes by game time, its evening by the day clock; `/time set` cannot lock it full or hungry for good.
- Boats and minecarts do not pick a python up (it cannot be pushed). Health, size and age come back in the right order on load.
- **The badger at a hive:** he takes no notice of hives yet; the raid is a later step and nothing in the game code starts it.
- **The badger and a python:** neither starts it. Hit, he goes for the snake's head box, which is where it can be bitten.
- **The badger against something far bigger:** his reach is measured to its side, not its middle, so he can bite it. The anger ends after
  10 s, 16 blocks or a death. A foe in the water he snarls at from the bank.
- Badger: every trip ends by time or tries; bed scraping, sniffing, digging, chewing and drinking all lead on when broken off; an insect
  bitten and then interrupted is still chewed after. Honey: one at a time, the glass comes back, honey he cannot reach is left for 20 s.
- Rail: every loop has a limit, the arrays grow with it, the track is trimmed; empty columns and roofs too low are handled.
- Names, spawn eggs, loot tables, biome files, attributes and spawn rules are there for both.

## Not reached

- `HitChain`, `Attention`, `GaitShift`, `SteadyController`, `AnimalLife` and the inside of `MoveRider` (only its `cut`): not read this time.
- `docs/plans/python-rail.md` and `honey-badger-hive-raid.md`: only searched, not read through.
- `WarthogBirths` and most of `WarthogDen`: another reader's.
- Whether the drawing sums in `RailedBody` and `SnakeRail` look right on the screen: that needs a picture, not reading.
