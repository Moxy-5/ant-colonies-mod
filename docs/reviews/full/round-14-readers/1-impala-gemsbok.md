Round 14, reader 1: the impala and the gemsbok (their entities, goals, rams, herds in new land, models, renderers, life files, spawning), read 2026-12-21. Read only, nothing run.

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.

### 1 (B, proven): in water over 0.4 deep an impala's own goals are cut off again and again (the warthog's BUGS 646, still in the impala)
**In play:** a herd that runs from the player or a lion through a river or a pool stops fleeing in the middle of it, bobs there, stands "watching" for up to 20 s, and then dithers for a long while before it gets out.
**Where:** `S/animal/ImpalaGoals.java:71`, `:183`, `:339`, `:409`, `:526`, `:597`, `:666`, `:758`, `:987`, `:1186`; `S/animal/ImpalaRams.java:175`, `:453`, `:512`, `:763`, `:976`
**Proof:**
- Every impala goal takes `Flag.JUMP`. Minecraft's `FloatGoal` (priority 0) takes it too, whenever the water at its feet is deeper than 0.4 (`FloatGoal.canUse`), so each time it bobs down, `GoalSelector.tick` (lines 97-106) stops the goal that is running.
- `FleeGoal.stop` (`ImpalaGoals.java:276-281`) drops the route AND ends the flight (`fleeUntil` = now) and sets a 400-tick watch. `WatchGoal` then stands still in the water (`:366`), as does every restart of it.
- After that `GrazeGoal.start` picks a new patch at each restart; for the leader or a lone one that is a new random way each time (`:1331`).
- It gets there: `FloatGoal` sets `canFloat`, so routes may cross water, and `clearAhead` (`:1106`) only asks for dry ground at the far end, 12 blocks on.
- BUGS 646 (`docs/archive/BUGS-all-before-2026-12-19.md`) is the same fault, measured on a boar; `WarthogGoals.java:56-61` says why no goal there takes the jump.
**Fix:** take `Flag.JUMP` out of the impala's and the rams' goals, as the warthog. Changes nothing on land. (`ScrubHareGoals.java:100, 176, 211, 361` has the same flags; not my lane.)

### 2 (B, proven): a gemsbok leader, or one alone, that is calm in water never leaves it, and its herd stays with it
**In play:** gemsbok that end a flight in a pool or a wet pan stand bobbing there for good: no grazing, no rest, no sleep, no calf born, until something scares them again.
**Where:** `S/animal/GemsbokGoals.java:209`; `S/animal/GemsbokEntity.java:209-228`, `:335-350`
**Proof:**
- `DayGoal.canUse` is `calm() && !isInWater()`, and it has no other `canContinueToUse`, so in any touching water it does not run.
- The other goals that move it: the fight (needs a target), the flight (needs a scare), hiding (a newborn), and `FollowHerdGoal`, which needs an anchor. The leader and a lone one have none (`anchor()` returns null, line 349). What is left is floating and looking about, neither of which walks.
- Followers only walk to the leader when over 10 blocks off (`GemsbokGoals.java:142`), so those in the water beside it stay too. `breed()` also asks `!isInWater()` (line 739): a due calf waits.
- How it gets there: the flight's end stops the route wherever it is (`FleeGoal.stop`, `:86`), routes may cross water, and a knock in a fight. How often a flight ends in water was not measured.
**Fix:** a small goal between `FollowHerdGoal` and `DayGoal`: in water and calm, walk to the nearest dry ground (`LandRandomPos`). Looks the same otherwise.

### 3 (C, proven): a bachelor called to a herd with no ram turns back to his old herd within ten seconds
**In play:** kill a herd's ram and the bachelor who should take it over walks to and fro near his own herd; the ewes have no ram, so no fawns, until a bachelor herd's afternoon visit happens to come within 64 blocks.
**Where:** `S/animal/ImpalaRams.java:641-672`; `S/animal/ImpalaEntity.java:1088-1116`, `:1165-1168`
**Proof:**
- `callRam` sets his home to the ewes' and nothing more. He may be up to 160 blocks off, but `herd()` only finds mates within 64, so on the way his herd is empty.
- Every 200 ticks his own `leaveForBachelors` runs: grown with an empty herd is `alone` (line 1091), so he takes the nearest home with rams only and fewer than 6: the herd he just left (2 to 5 rams).
- The lead ewe calls again every 200 ticks. He trots 2.5 blocks a second, so he covers at most 25 blocks before he turns; when his check falls in the first half of the ewe's 200 ticks he never gets nearer at all.
- The test `anEmptyHerdTakesABachelorRam` puts him 73 blocks off, about 10 from the 64 where it works, so it passes. A bachelor with no mates left does arrive.
**Fix:** in `leaveForBachelors`, a ram whose home was given by `callRam` is not `alone` until he has reached it (a saved mark, cleared within 48 blocks of home). No other change in play.

### 4 (C, proven): a ram whose sparring partner dies at one blow (or is unloaded) stands frozen
**In play:** shoot one of two sparring rams dead with a single strong arrow from far off and the other stands there, not grazing, drinking or lying down, until something frightens or hurts it or the world is loaded again.
**Where:** `S/animal/ImpalaRams.java:971-1001`, `:882-886`; `S/animal/ImpalaEntity.java:879-889`
**Proof:** only ram A ticks the spar (`s.a == i`, line 997). `hurt` ends a spar through `flee`, but only while `isAlive()` (line 881), and there is no `die` or `remove` hook. With A gone nobody calls `Spar.tick`, so `b.spar` is never cleared. `SparGoal.canUse` and `canContinueToUse` are `i.spar != null` (lines 981, 986), at priority 2 with the move flag, over all the day's goals. `Duets.Player.tick` cuts B's drawn duet (partner gone) but knows nothing of `spar`.
**Fix:** let either ram end it: in `SparGoal.tick`, when `s.a` is dead or removed, call `s.end(false)`. No change in play.

### 5 (C, proven): a gemsbok that grew up from a calf has about half a grown one's health for life
**In play:** a grown bull born in the herd dies in half the hits of one the world spawned.
**Where:** `S/animal/GemsbokEntity.java:258-267`
**Proof:** a calf has 14 health of 14. When it turns teen `grew()` calls `fitHealth`, which sets the most to 28 (24 for a cow) and only ever lowers the health it has. Nothing in the gemsbok heals, and Minecraft does not heal a plain `PathfinderMob`, so it stays at 14. The impala's `fitHealth` (`ImpalaEntity.java:529-540`) keeps the share instead.
**Fix:** keep the share of health when the most changes, as the impala does.

### 6 (C, proven): new land's fawns lose their mother's name as they are laid (R13-1's kind of fault, almost unseen)
**In play:** now and then a fawn laid with new land takes the wrong ewe, and her coat, as its mother.
**Where:** `S/worldgen/ImpalaHerds.java:215-220`, `:251`
**Proof:** `add` ends with `level.addFreshEntity`, which in world making goes to the unfinished chunk (`WorldGenRegion.java:319-325`) and is written to NBT there and then; `mother.adopt(fawn)` comes after, so `Mother` is never saved. In the world `ImpalaEntity.mother()` (lines 519-524) takes the nearest grown ewe, mostly the right one (the fawn is laid within 2.5 blocks of its own). The age, home and health are set before the add and are kept.
**Fix:** hand the mother to `add` and adopt before `addFreshEntity`.

## Checked and sound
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

## Read in full
`ImpalaEntity`, `ImpalaGoals`, `ImpalaRams`, `GemsbokEntity`, `GemsbokGoals`, `ImpalaHerds`, `ImpalaModel`, `ImpalaRenderer`, `GemsbokModel`, `GemsbokRenderer` (without their import lines); `HomeGroup`, `Grazing`, `F/animal/AnimalLife`, `LifeStage`, `RoomToBreed`; the life files, biome modifiers and features of both. In part: `HeavyTurn`, `Wariness`, `WarthogGoals` (`bank`, `shade`, `register`), `Duets.Player.tick`, `RiverZones.room`, `LandReady`, `SavannaEvents` (spawn placements), `ImpalaTests`, the loot tables.
