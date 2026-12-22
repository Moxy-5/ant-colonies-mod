# Round 14: the land animals (reading round, 2026-12-21)

**Why:** the first of six rounds over the code written since about 2026-11-27 that no round had read (about 97,000 lines in
392 files, counted 2026-12-21; `savanna/climb`, 3,500 lines, is left out: nothing in play uses it yet).

**What was read (about 16,000 lines):** the impala and the gemsbok; the warthog with its burrow and the leopard tortoise;
the rock python with its body rail and the honey badger; their drawing, spawning and life files.

**How it was read.** Opus readers side by side, each with its own files, read-only, every line; the brief they shared asked
for crashes, freezes, unloaded land, things lost on save, numbers that run away, animals stuck or unable to breed, server
code touching the screen's classes, and cost per tick. Vanilla facts were read in the NeoForge 21.1.256 sources. **The lead
(Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced them** (each
walked line by line where it says proven; nothing was run unless it says so).

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

18 findings: 1 A, 7 B, 10 C. The readers' own files: `round-14-readers/`.

## Grade A

### R14-1 (A, proven, checked): a gemsbok leader, or one alone, that is calm in water never leaves it, and its herd stays with it

**Status (2026-12-21): fixed (af8a97e09; test `aCalmGemsbokWalksOutOfAPool`): calm and in water it walks to dry ground.**

**In play (2026-12-21):** A. gemsbok that end a flight in a pool or a wet pan stand bobbing there for good: no grazing, no rest, no sleep, no calf born, until something scares them again.

**Where:** `S/animal/GemsbokGoals.java:209`; `S/animal/GemsbokEntity.java:209-228`, `:335-350`

**Proof:**
- `DayGoal.canUse` is `calm() && !isInWater()`, and it has no other `canContinueToUse`, so in any touching water it does not run.
- The other goals that move it: the fight (needs a target), the flight (needs a scare), hiding (a newborn), and `FollowHerdGoal`, which needs an anchor. The leader and a lone one have none (`anchor()` returns null, line 349). What is left is floating and looking about, neither of which walks.
- Followers only walk to the leader when over 10 blocks off (`GemsbokGoals.java:142`), so those in the water beside it stay too. `breed()` also asks `!isInWater()` (line 739): a due calf waits.
- How it gets there: the flight's end stops the route wherever it is (`FleeGoal.stop`, `:86`), routes may cross water, and a knock in a fight. How often a flight ends in water was not measured.

**Fix:** a small goal between `FollowHerdGoal` and `DayGoal`: in water and calm, walk to the nearest dry ground (`LandRandomPos`). Looks the same otherwise.

**Lead's check:** raised from B: the animal is stuck for good by ordinary play (a flight into a pool), and its herd with it. `DayGoal.canUse` asks for dry feet and no other goal walks a leader.

## Grade B

### R14-2 (B, proven): in water over 0.4 deep an impala's own goals are cut off again and again (the warthog's BUGS 646, still in the impala)

**Status (2026-12-21): fixed (6c7b885b5; test `anImpalaFleesThroughARiver`): the impala's, rams' and hare's goals no longer take the jump the swim goal needs.**

**In play (2026-12-21):** B. a herd that runs from the player or a lion through a river or a pool stops fleeing in the middle of it, bobs there, stands "watching" for up to 20 s, and then dithers for a long while before it gets out.

**Where:** `S/animal/ImpalaGoals.java:71`, `:183`, `:339`, `:409`, `:526`, `:597`, `:666`, `:758`, `:987`, `:1186`; `S/animal/ImpalaRams.java:175`, `:453`, `:512`, `:763`, `:976`

**Proof:**
- Every impala goal takes `Flag.JUMP`. Minecraft's `FloatGoal` (priority 0) takes it too, whenever the water at its feet is deeper than 0.4 (`FloatGoal.canUse`), so each time it bobs down, `GoalSelector.tick` (lines 97-106) stops the goal that is running.
- `FleeGoal.stop` (`ImpalaGoals.java:276-281`) drops the route AND ends the flight (`fleeUntil` = now) and sets a 400-tick watch. `WatchGoal` then stands still in the water (`:366`), as does every restart of it.
- After that `GrazeGoal.start` picks a new patch at each restart; for the leader or a lone one that is a new random way each time (`:1331`).
- It gets there: `FloatGoal` sets `canFloat`, so routes may cross water, and `clearAhead` (`:1106`) only asks for dry ground at the far end, 12 blocks on.
- BUGS 646 (`docs/archive/BUGS-all-before-2026-12-19.md`) is the same fault, measured on a boar; `WarthogGoals.java:56-61` says why no goal there takes the jump.

**Fix:** take `Flag.JUMP` out of the impala's and the rams' goals, as the warthog. Changes nothing on land. (`ScrubHareGoals.java:100, 176, 211, 361` has the same flags; not my lane.)

**Lead's check:** left for the session at work in the impala's files.

### R14-3 (B, proven): piglets without their mother dive into the burrow and walk straight back out to the danger, over and over; at night they stand awake at its mouth

**Status (2026-12-21): fixed (9c569d37d; test `orphansHideAndSleepInTheirBurrow`).**

**In play (2026-12-21):** B. kill a sow (or let lions do it) and stay near: her piglets race down the hole, turn round inside and trot back out to you, run down again, and so on. At night the orphans stand beside the hole till morning instead of going in. It also happens once per flight while the sow is still outside fighting you.

**Where:** `S/animal/WarthogDen.java:368-373`, `:472-477`, `:480-484`; `S/animal/WarthogGoals.java:468`, `:522-533`

**Proof:** a young one needs no leader to run home (`sleepsIn` 185-187, `runsHome` 472), so it dives (`runHome` 468) and ends INSIDE with `hiding` true (631-635). On its next tick by day (355, 368-372) `leader(w)` is null, or its `den() == OUT`, so `hiding` is cleared and `followOut` starts at once. The leader has to pass "clear for 30 s, then a peek" (361-366); the young have no danger check. `AFTER` (607-614) lets it out at once for the same reason. Outside, `look` sends it running again.
Night: `NightGoal.canUse` is true through `onItsOwn` (no mother), `toBurrow` brings it to the entry, but `mayGoIn` is false when the leader is null (482), so it only does `standStill` (532) for the whole night.

**Fix:** inside, a young one that is hiding with no leader (or a leader who is out) waits by the leader's own rule (nothing within `WATCH_REACH` for `CLEAR_FOR`) before `followOut`; and `mayGoIn` lets it in when there is no leader. Orphans then hide and sleep in the burrow, as meant.

### R14-4 (B, proven): a warthog that cannot reach its burrow runs (or stands trying) without end

**Status (2026-12-21): fixed (8f9789220; test `aWalledInSowGivesUpHerWayHome`): no nearer its burrow for 5 seconds it flees another way, for 15 on its way to bed it sleeps where it is.**

**In play (2026-12-21):** B. fence in, leash or trap a warthog within 40 blocks of its burrow, or wall the burrow's top off. After its first fright it runs against the fence for good: no grazing, drinking, sleep or watching. A sow who can never get to the top at dusk stands awake every night, and if she carries a litter it is never born.

**Where:** `S/animal/WarthogGoals.java:242-254`, `:536-542`; `S/animal/WarthogBirths.java:133-137`

**Proof:** in `FleeGoal.tick`, once `runsHome` is true, line 247 puts `fleeUntil` 20 ticks ahead every time, so `fleeing()` never ends; the 160-tick limit (`FLEE_TICKS`) and the 5-leg limit (264) are on the branch it never reaches. When the route ends short, `isDone()` (248) plans a new route every goal tick (every 2 ticks, up to 512 squares: follow range 32 x 16).
`NightGoal.toBurrow` counts `tries` but uses them only within 4 blocks of the top (524); farther off it plans a new route every goal tick all night and never lies down. `lyingIn` accepts only INSIDE while the burrow is whole, so `carrying` stays at 0.

**Fix:** count failed routes in both. After about 5 that got no nearer, the flight goes on as a flight with no burrow, and the night (and `lyingIn`) falls back to lying down where it is. Nothing changes for a warthog that can get home.

### R14-5 (B, likely): a grown warthog coming from the east or south gives up at the edge of its wallow or water

**Status (2026-12-21): fixed (79e8e576f; checks in `warthogsWallowInWetMudAtMidday` and `aWarthogDrinksOnceADay`): the last 2.5 blocks it walks straight onto its spot.**

**In play (2026-12-21):** B. about half the time a warthog walks up to the mud or the pool and turns away: it lies down beside the mud instead of rolling, or goes back to grazing without a drink, and does not try again that day.

**Where:** `S/animal/WarthogGoals.java:722-746` (mud), `:822-841` (drink)

**Proof:** a grown one's box is 1.1 to 1.37 wide, so Minecraft aims its route at the corner between 4 blocks (`Path.getEntityPosAtNode`: node + `(int)(width + 1) * 0.5` = node + 1.0) and calls it arrived within half its width (`PathNavigation.followThePath`). Coming from +x or +z it stops at about 1.6 past the target block's edge: 1.1 or more from the block's middle, over the NEXT block.
Mud: the nearest mud is the edge block, so its middle is over dry ground, `inSoftMud` is false (722), and the 3 more tries plan the same route, which is done after a step; then `shadeDay` is set (740). Drink: it must be within 0.6 (822), but the straight-on nudges at 836 share the `tries` limit (832): only 3 nudges of about 0.06 blocks before it gives up.
Both game tests walk in from the west (`WarthogTests` warthog at x 20, mud and pool at x 30), the side that works. The arithmetic is from the source; not run.

**Fix:** within about 2.5 blocks of the spot, walk straight onto the block's middle with the move control and a time limit (say 5 s), not counted as tries (the tortoise's drink, `LeopardTortoiseGoals.java:274`, already asks "near" before counting). Plays as designed.

### R14-6 (B, proven that it loads land; the stutter likely): a warthog far from home loads its burrow's land from disk every second

**Status (2026-12-21): fixed (dec006adc; test `aBurrowInUnloadedLandIsNotLookedAt`).**

**In play (2026-12-21):** B. small server stutters, all night long, while a family or a visiting boar is near the edge of the loaded land and its burrow lies past it.

**Where:** `S/animal/WarthogDen.java:215-225`, `:472-477`; `S/animal/WarthogBurrow.java:591-603`; callers `S/animal/WarthogGoals.java:473`, `:493`, `S/animal/WarthogBirths.java:135`

**Proof:** `whole(w)` calls `WarthogBurrow.whole`, up to about 40 plain `level.getBlockState` reads, with no loaded-land check. On the server thread `Level.getBlockState` -> `ServerChunkCache.getChunk(..., true)` waits for the chunk. `NightGoal` asks once a second from wherever the warthog is; `runsHome` asks BEFORE it checks the 40-block distance (475-476). A boar on a visit is up to 160 blocks from home, a son who moves is given a burrow that far off (`WarthogBirths.leaveHome:239`), and grazing is up to 40 blocks away.

**Fix:** in `whole(w)`, when the site's chunks are not loaded (`LandReady.box` over its two far corners), keep the last answer (true at first) and read nothing; and put the distance check first in `runsHome`. No change in play. Callers that then act (`den.tick`) are at the burrow, so loaded.

### R14-7 (B, proven): a tortoise that sees grass or fruit it cannot reach stands staring at it and plans routes non-stop

**Status (2026-12-21): fixed (91f596e55; test `aTortoiseGrazesAndPlods`): a plant it cannot get to is left alone.**

**In play (2026-12-21):** B. a tortoise by a fence, a wall or a ledge with grass (6 blocks) or ripe fruit (12 blocks) behind it plods to the nearest point and stays there for the rest of its grazing time, each day again.

**Where:** `S/animal/LeopardTortoiseGoals.java:361-375`, `:395-407`

**Proof:** the route to the closest point ends, `isDone()` is true and the plant is 2.5 or more off, so 374 calls `seek()`. `grazed` was not set, so `nextPlant` / `fruitNear` name the same plant; `until` is set 900 ticks ahead again (405), so the "it never got there: another" way out at 361-363 can never come. The new route is one square long and done at once: every 2 ticks a route search, a 25x25x3 fruit scan and a 13x13 grass scan.

**Fix:** at 374, when `plant != null`, set `grazed = plant` before `seek()`; and remember the last few it missed (two unreachable plants more than 2 blocks apart would otherwise take turns), or walk a few blocks on after a miss. The warthog's melons already do this (`missed`).

### R14-8 (B, proven): after a flight the python takes up its old rest wherever the flight ended, even afloat in the river

**Status (2026-12-21): fixed (e72706634; test `aPythonThatFledToWaterRestsAtANewSpot`): moved off its spot it looks for a new one, and never coils on water.**

**In play (2026-12-21):** B. walk up to a python resting in its coil until it slips away. It flees (to water first, if any is within 16 blocks) and then curls up right there: floating coiled on the river, on a slope or half inside a bank, and stays so until its part of the day is over (basking up to 2.5 minutes, the shade rest up to 5; much longer after a meal, when the night counts as shade too).

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonMind.java:385-391`, `:479-485`, `:194-197`

**Proof:** resting, `DayGoal.phase` is REST and `coiling` true (463, 474-476). A foe pressing it ends in `p.flee` (287; also `RockPythonEntity.hurt` 714). `FleeGoal` stops `DayGoal`, whose `stop()` (394-397) leaves the phase. The flight ends the moment it is in the water (194-195). `DayGoal.start` -> `restart()` returns early for phase REST in the same part of the day (387-388), so `rest()` asks for COILED/SLEEP (480-482). The checks for water (459) and for level ground (`coilFits`, 463) are only in `arrive()`, which is not run again. `coilHere()` then only tests that its small box fits.

**Fix:** in `restart()`, keep the rest only if it still lies where it rested (remember the place; else `plan()`). It then goes to a proper new spot, as `arrive()` says it should ("never rests afloat").

## Grade C

### R14-9 (C, proven): a bachelor called to a herd with no ram turns back to his old herd within ten seconds

**Status (2026-12-21): fixed (2aaa5784a): he keeps to the herd that called him.**

**In play (2026-12-21):** C. kill a herd's ram and the bachelor who should take it over walks to and fro near his own herd; the ewes have no ram, so no fawns, until a bachelor herd's afternoon visit happens to come within 64 blocks.

**Where:** `S/animal/ImpalaRams.java:641-672`; `S/animal/ImpalaEntity.java:1088-1116`, `:1165-1168`

**Proof:**
- `callRam` sets his home to the ewes' and nothing more. He may be up to 160 blocks off, but `herd()` only finds mates within 64, so on the way his herd is empty.
- Every 200 ticks his own `leaveForBachelors` runs: grown with an empty herd is `alone` (line 1091), so he takes the nearest home with rams only and fewer than 6: the herd he just left (2 to 5 rams).
- The lead ewe calls again every 200 ticks. He trots 2.5 blocks a second, so he covers at most 25 blocks before he turns; when his check falls in the first half of the ewe's 200 ticks he never gets nearer at all.
- The test `anEmptyHerdTakesABachelorRam` puts him 73 blocks off, about 10 from the 64 where it works, so it passes. A bachelor with no mates left does arrive.

**Fix:** in `leaveForBachelors`, a ram whose home was given by `callRam` is not `alone` until he has reached it (a saved mark, cleared within 48 blocks of home). No other change in play.

### R14-10 (C, proven): a ram whose sparring partner dies at one blow (or is unloaded) stands frozen

**Status (2026-12-21): fixed (2aaa5784a): a spar ends when a partner is gone.**

**In play (2026-12-21):** C. shoot one of two sparring rams dead with a single strong arrow from far off and the other stands there, not grazing, drinking or lying down, until something frightens or hurts it or the world is loaded again.

**Where:** `S/animal/ImpalaRams.java:971-1001`, `:882-886`; `S/animal/ImpalaEntity.java:879-889`

**Proof:** only ram A ticks the spar (`s.a == i`, line 997). `hurt` ends a spar through `flee`, but only while `isAlive()` (line 881), and there is no `die` or `remove` hook. With A gone nobody calls `Spar.tick`, so `b.spar` is never cleared. `SparGoal.canUse` and `canContinueToUse` are `i.spar != null` (lines 981, 986), at priority 2 with the move flag, over all the day's goals. `Duets.Player.tick` cuts B's drawn duet (partner gone) but knows nothing of `spar`.

**Fix:** let either ram end it: in `SparGoal.tick`, when `s.a` is dead or removed, call `s.end(false)`. No change in play.

### R14-11 (C, proven): a gemsbok that grew up from a calf has about half a grown one's health for life

**Status (2026-12-21): half fixed (2aaa5784a): it keeps its share of health as it grows. Left: ones already grown in older worlds keep their low health.**

**In play (2026-12-21):** C. a grown bull born in the herd dies in half the hits of one the world spawned.

**Where:** `S/animal/GemsbokEntity.java:258-267`

**Proof:** a calf has 14 health of 14. When it turns teen `grew()` calls `fitHealth`, which sets the most to 28 (24 for a cow) and only ever lowers the health it has. Nothing in the gemsbok heals, and Minecraft does not heal a plain `PathfinderMob`, so it stays at 14. The impala's `fitHealth` (`ImpalaEntity.java:529-540`) keeps the share instead.

**Fix:** keep the share of health when the most changes, as the impala does.

### R14-12 (C, proven): new land's fawns lose their mother's name as they are laid (R13-1's kind of fault, almost unseen)

**Status (2026-12-21): fixed (2aaa5784a): fawns laid with new land know their mothers.**

**In play (2026-12-21):** C. now and then a fawn laid with new land takes the wrong ewe, and her coat, as its mother.

**Where:** `S/worldgen/ImpalaHerds.java:215-220`, `:251`

**Proof:** `add` ends with `level.addFreshEntity`, which in world making goes to the unfinished chunk (`WorldGenRegion.java:319-325`) and is written to NBT there and then; `mother.adopt(fawn)` comes after, so `Mother` is never saved. In the world `ImpalaEntity.mother()` (lines 519-524) takes the nearest grown ewe, mostly the right one (the fawn is laid within 2.5 blocks of its own). The age, home and health are set before the add and are kept.

**Fix:** hand the mother to `add` and adopt before `addFreshEntity`.

### R14-13 (C, proven): a family whose leader is a grown son never breeds

**Status (2026-12-21): fixed (9deb83348): a sow leads before a boar.**

**In play (2026-12-21):** C. after a sow dies, her family may never have piglets again though grown daughters live in it; the boars just never come.

**Where:** `S/animal/WarthogBirths.java:78-83`; `S/animal/WarthogDen.java:169-182`

**Proof:** with the mother gone nobody is `underMother`, and `leader` takes the lowest id of ANY sex. If that is a son, `leader(w) == w` is false for every daughter, so `breeder` and `ready` are false and `find()` never picks one. He leaves only if a boar home with fewer than 3 is loaded within 160 blocks (`leaveHome`); sons never die of age.

**Fix:** `leader` prefers a grown female over any male (a male only where no grown female lives). Changes only which grown one sleeps in the doorway.

### R14-14 (C, proven): a warthog killed on its way in or out of the burrow goes on gliding while it dies

**Status (2026-12-21): fixed (9deb83348): a dead one goes no further along its line.**

**In play (2026-12-21):** C. kill the sow as she charges out of the hole at night: her body slides backward down the tunnel while the death clip plays.

**Where:** `S/animal/WarthogEntity.java:836-837`

**Proof:** `tick()` runs `den.tick(this)` with no check for being alive; `follow` moves it by `setPos` (`WarthogDen.java:648-650`), and a dying body lasts 46 ticks (`tickDeath`). The same line lets a dying sow with a litter due (`carrying == 0`, INSIDE) still give birth (`WarthogBirths.tick:124`).

**Fix:** `if (!isAlive()) return;` before line 836 (after `caught`). No other change.

### R14-15 (C, proven): a young warthog being drawn in by a python stays drawn if the python dies in that moment

**Status (2026-12-21): fixed (c70431aa1): a lured young one is let go.**

**In play (2026-12-21):** C. kill a python in one blow (or have its chunk unload) in the at most 8 seconds it is luring a piglet: the piglet walks back to that spot and stands there day and night until the world is loaded again; only fright moves it, for a while.

**Where:** `S/animal/WarthogGoals.java:151-159`; `S/animal/WarthogEntity.java:288-292`

**Proof:** the lure is let go only by the python's own hunt goal (`RockPythonHunt.end` / `release`), and a dead or unloaded python's goals no longer run (Minecraft skips `serverAiStep` for the dead), so nothing calls `stop()`. `LureGoal` asks only `lure() != null` and stands above all but the flight. A blow that does not kill does end it.

**Fix:** in `LureGoal.canUse`, let go when the python is dead or removed (`w.lure(null, null, null)`).

### R14-16 (C, proven): a python moved while it lies coiled is drawn at its old place, and jumps back there when it uncoils

**Status (2026-12-21): fixed (c70431aa1): the coil is dropped when it is moved or its ground is gone.**

**In play (2026-12-21):** C. teleport (`/tp`) or pull on a lead a python that is coiled: the snake stays drawn at the old spot while its head box is at the new one, and as it uncoils it snaps back to the old spot (at the new height, so possibly inside the ground or in the air). Dug from under, it falls but is still drawn floating.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonEntity.java:567-577`, `:729-732`, `:1151-1159`; `savanna/src/main/java/com/antcolonies/savanna/client/RockPythonModel.java:87-92`

**Proof:** `coilHere` stores the coil's x, y, z in `DATA_COIL` (559). Nothing compares it with the box again: `tick()` only holds the heading (730-732). `uncoil()` sets x and z from the stored coil with `getY()` of now (570-571), with no check for room. The save writes the same mixed place as `Pos` (1152-1158), and `Pos` is overwritten because Minecraft writes it before `addAdditionalSaveData` (`Entity.saveWithoutId`, 1737-1742). Python and lead: `Mob.canBeLeashed` (1405) is not overridden, and a lead's pull adds to the movement of any mob (`Leashable`, 166-173). A move to another dimension is safe (a new entity, the coil is not saved).

**Fix:** in the server's `tick()`, when the box is farther from the coil's middle than its head lay (plus a block), or off its height, clear `DATA_COIL` and go to CALM without moving the box. No change to normal play.

### R14-17 (C, proven): the python's meal is counted only when its swallowing clip is over, not when the young one is gone

**Status (2026-12-21): fixed (c70431aa1): it is fed from the moment it swallows.**

**In play (2026-12-21):** C. leave the world in the 3 to 4 seconds after the young warthog disappears down its throat: on return the python is hungry and hunts another. The other way round: with the pair in loaded land that stands still (past the simulation distance) for the rest of the duet, the python counts as fed though the young one is still alive beside it.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonHunt.java:505-519`, `:532-537`, `:585-589`; `framework/src/main/java/com/antcolonies/entity/body/Duets.java:808-812`, `:819-824`

**Proof:** the young is discarded at the clips' tick 300 (piglet) or 382 (teen) (Duets 824), the duet ends at 360 or 460 (table `duets/african_rock_python.json`). Until then only `ateSeen` is set (508), which `save` does not write (585-589); `fullUntil` is set in `fed()` at the end (516). The duet itself is not saved, so after a reload nothing is owed to it. Second case: `Player.tick` returns DONE as soon as the game time is past the length (809-811), before the swallow at 819, and the hunt calls `fed` on any DONE (515). (Only with a short simulation distance: past 128 blocks the python is removed.)

**Fix:** call `fed(duet)` once, the first tick `ate()` is true, and at the end only put it in its FULL pose when `ateSeen`. No visible change.

### R14-18 (C, proven): a python or a badger killed in the middle of its bite still lands it

**Status (2026-12-21): fixed (c70431aa1): a dead one bites no more.**

**In play (2026-12-21):** C. you kill the snake (or the badger) as it lunges, and up to a second later the dying body still hurts you and knocks you back.

**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonEntity.java:755-763`, `:664-682`; `savanna/src/main/java/com/antcolonies/savanna/animal/HoneyBadgerEntity.java:466-470`, `:385-400`

**Proof:** a dying mob goes on ticking (both have their own `tickDeath` of about 2 to 4 s). Neither `tick()` asks `isAlive()` before the clip's bite tick, and nothing resets the doing at death; `bite()` and `biteLands()` check only the other one. The bite comes 22 ticks after a strike starts (python, blend 12 + 10) and 12 after (badger).

**Fix:** `if (d == STRIKE && isAlive() && ...)`, and the same for the badger's BITE. No other change.

## Found sound (no finding)

From `1-impala-gemsbok.md`:

- **Both can breed and their young grow up.** The life kit's clock is run for every animal in one place (`AnimalLife.tickEvery`), saved and loaded; carrying, hiding, mother and home are saved. Impala: 3 days carrying, 5 and 5 days growing; gemsbok: 2 days, 4 and 3. Births wait for midday and are not lost by sleeping or `/time set`.
- **Neither grows without limit.** The impala stops at 11 (its whole herd and everything within 48 blocks, those on the way counted), the gemsbok at 6 within 48 blocks. Gemsbok are removed past 96 to 128 blocks (the distance handed in is squared, and is compared squared).
- **Neither dies out by itself.** Neither has a death of age. The impala is laid with the land and kept, not respawned, as its notes say. The gemsbok's spawner fills up to 3 within 64 blocks and births do the rest.
- **Gemsbok spawning:** the category, spawn list, placement rule and attributes are all registered; the first of a group is never a calf.
- **Impala herds in new land:** blocks read stay within the chunk; no bound of 0; a bachelor herd or a chunk with no stands is handled.
- **Unloaded land:** the searches for water, shade, grass, open ground and flight spots all ask `LandReady` first. The widest are once a day for a leader.
- **Lists and nulls:** herd lists are copies, remade and never changed while walked; dead or removed rivals, scares and mothers are handled (but for finding 4).
- **`GemsbokEntity.isSleeping`** hides Minecraft's own method of that name: it then "wakes" it each tick, which only sets the standing pose again. Harmless.
- **Creative players** scare both on purpose; spectators never do.
- **Client:** models and renderers are used only from client classes; every look has its model and picture named.

From `2-warthog-tortoise.md`:

- New land: everything is set on a warthog before `addFreshEntity` (not R13-1); the burrow stays inside the chunks a feature may write; the site's choice reads noise only; warthogs are MISC and kept, so they fill no spawn group.
- Save and load: home, burrow, mother, litter, newborn days and life are all saved; saved mid-line it is put back on its bed; a burrow gone meanwhile puts it out on top. No suffocation inside (`noPhysics`), and gravity and box come back when out.
- A burrow broken, built into or flooded: water replaces the shadow air, `whole` turns false within a second and the family is put out on top, unhurt. (Digging a new one is the plan's part D, not built: not a bug.)
- Array bounds: beds, queue and out spots all go by rank modulo 4; replaced lines (peek, watch, burst) restart at step 0.
- Warthog numbers: the local limit of 8 is checked at the mating and again at the birth, a litter is cut to the room, no new homes are made. The life kit ticks for all, so young grow up; the season is always the rains today, so breeding is always open.
- One mating a visit; a visit is one try a day, only to a sow in live land.
- The tortoise does not breed by decision (its life file). Its own spawn group (cap 2), its spawn rule and its removal past 96 blocks agree; a named one stays.
- Mud, water, shade, grass and cover searches read loaded land only (cover: within 12 blocks of a ticking animal) and are bounded. Grazing asks mob griefing.
- Client: models and renderers trust nothing missing; server code touches no client class. Burrow block states are all valid; shovel and loot files are there.

Read in full: WarthogEntity, WarthogGoals, WarthogDen, WarthogBurrow, WarthogBirths, LeopardTortoiseEntity, LeopardTortoiseGoals, WarthogFamilyFeature, BurrowAirBlock, SpoilBlock, TroddenRampBlock, TurfLipBlock, BurrowBlocks, WarthogModel, WarthogRenderer, LeopardTortoiseModel, LeopardTortoiseRenderer, BurrowBlocksClient; with them AnimalLife, HomeGroup, Grazing, HeavyTurn, SlowWalk, RoomToBreed, TrueFloors, the life, spawn, feature and loot files. In part: LifeNumbers, RockPythonHunt, Minecraft's route code.

From `3-python-badger.md`:

- Breeding: neither breeds, on purpose (`"breeds": false` in both life files, "No breeding yet", "a later step"). Numbers hold without it: each has its own spawning group (cap 2 pythons, never within 48 blocks of another; cap 1 badger), kept within 96 blocks of a player, gone past 128, spawned anew. They neither die out nor pile up. A named one is kept and leaves the count, as in Minecraft.
- Growing up: about one python in six spawns young; `AnimalLife.tickEvery` counts its age, `grew()` raises health and bite; age, size and sex are saved.
- Spawning: biome files, placement rules and both `canSpawn` agree with the plans; the spawn rules load no land; an old giant's size is inside `max_size`.
- Prey in the python's duet: the duet lives only in synced data, so a reload or unload frees both halves with nothing stuck; a killed or removed partner cuts the other half the same tick; hit, the python lets go; the young runs hurt or dies if already limp. No player can be held or swallowed (only young warthogs are prey).
- The lure: the young is let go on every way the hunt ends (`end()` -> `release()`), and after 160 ticks.
- That pythons hardly ever get to hunt is BUGS 643, not reported again.
- The rail: laid anew on first sight, growth, a jump of over 2 blocks and after a clip had the body; every loop is bounded (400 rounds, then 8n + 50; track trimmed behind the tail); its tables stay small. It runs on screens only and reads the screen's own land, so it can load nothing. Cost per python is a few hundred track points, block columns read once a tick; at most a few pythons are near.
- `SnakeWay`, `BlockColumns`, `ClipMap`: array growth, empty columns, NaN and infinite ground are handled; no way clip leads to a posture that does not exist in either plan.
- Python on the server: watch every 4 ticks, hunt search every 100 ticks in its evening only and off after 3 misses; `Duets.fits` asks for ready land.
- Badger: all land searches ask `LandReady`; every trip has a time limit; sniff, dig, hunt and chew all lead on; anger ends after 10 s, 16 blocks or the foe's death; `usedTo` and `dug` are cleaned; honey and grub digging ask mob griefing; the honey stack goes down by one and a bottle gives its glass back; his bed and drink days are saved.
- Creative players being hissed at and snarled at is written as meant (spectators are left out in both).
- The models and renderers guard missing bones; no client-only class is used from the animals' code.
