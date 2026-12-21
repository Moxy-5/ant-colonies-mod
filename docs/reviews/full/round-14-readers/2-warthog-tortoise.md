Read: the warthog (entity, goals, den, burrow, births, new-land feature, burrow blocks, client) and the leopard tortoise (entity, goals, client), their life files, spawning, and the life kit as far as they use it.

S = `savanna/src/main/java/com/antcolonies/savanna`. No grade A findings. Everything below is read in the code; nothing was run.

### 1 (B, proven): piglets without their mother dive into the burrow and walk straight back out to the danger, over and over; at night they stand awake at its mouth
**In play:** kill a sow (or let lions do it) and stay near: her piglets race down the hole, turn round inside and trot back out to you, run down again, and so on. At night the orphans stand beside the hole till morning instead of going in. It also happens once per flight while the sow is still outside fighting you.
**Where:** `S/animal/WarthogDen.java:368-373`, `:472-477`, `:480-484`; `S/animal/WarthogGoals.java:468`, `:522-533`
**Proof:** a young one needs no leader to run home (`sleepsIn` 185-187, `runsHome` 472), so it dives (`runHome` 468) and ends INSIDE with `hiding` true (631-635). On its next tick by day (355, 368-372) `leader(w)` is null, or its `den() == OUT`, so `hiding` is cleared and `followOut` starts at once. The leader has to pass "clear for 30 s, then a peek" (361-366); the young have no danger check. `AFTER` (607-614) lets it out at once for the same reason. Outside, `look` sends it running again.
Night: `NightGoal.canUse` is true through `onItsOwn` (no mother), `toBurrow` brings it to the entry, but `mayGoIn` is false when the leader is null (482), so it only does `standStill` (532) for the whole night.
**Fix:** inside, a young one that is hiding with no leader (or a leader who is out) waits by the leader's own rule (nothing within `WATCH_REACH` for `CLEAR_FOR`) before `followOut`; and `mayGoIn` lets it in when there is no leader. Orphans then hide and sleep in the burrow, as meant.

### 2 (B, proven): a warthog that cannot reach its burrow runs (or stands trying) without end
**In play:** fence in, leash or trap a warthog within 40 blocks of its burrow, or wall the burrow's top off. After its first fright it runs against the fence for good: no grazing, drinking, sleep or watching. A sow who can never get to the top at dusk stands awake every night, and if she carries a litter it is never born.
**Where:** `S/animal/WarthogGoals.java:242-254`, `:536-542`; `S/animal/WarthogBirths.java:133-137`
**Proof:** in `FleeGoal.tick`, once `runsHome` is true, line 247 puts `fleeUntil` 20 ticks ahead every time, so `fleeing()` never ends; the 160-tick limit (`FLEE_TICKS`) and the 5-leg limit (264) are on the branch it never reaches. When the route ends short, `isDone()` (248) plans a new route every goal tick (every 2 ticks, up to 512 squares: follow range 32 x 16).
`NightGoal.toBurrow` counts `tries` but uses them only within 4 blocks of the top (524); farther off it plans a new route every goal tick all night and never lies down. `lyingIn` accepts only INSIDE while the burrow is whole, so `carrying` stays at 0.
**Fix:** count failed routes in both. After about 5 that got no nearer, the flight goes on as a flight with no burrow, and the night (and `lyingIn`) falls back to lying down where it is. Nothing changes for a warthog that can get home.

### 3 (B, likely): a grown warthog coming from the east or south gives up at the edge of its wallow or water
**In play:** about half the time a warthog walks up to the mud or the pool and turns away: it lies down beside the mud instead of rolling, or goes back to grazing without a drink, and does not try again that day.
**Where:** `S/animal/WarthogGoals.java:722-746` (mud), `:822-841` (drink)
**Proof:** a grown one's box is 1.1 to 1.37 wide, so Minecraft aims its route at the corner between 4 blocks (`Path.getEntityPosAtNode`: node + `(int)(width + 1) * 0.5` = node + 1.0) and calls it arrived within half its width (`PathNavigation.followThePath`). Coming from +x or +z it stops at about 1.6 past the target block's edge: 1.1 or more from the block's middle, over the NEXT block.
Mud: the nearest mud is the edge block, so its middle is over dry ground, `inSoftMud` is false (722), and the 3 more tries plan the same route, which is done after a step; then `shadeDay` is set (740). Drink: it must be within 0.6 (822), but the straight-on nudges at 836 share the `tries` limit (832): only 3 nudges of about 0.06 blocks before it gives up.
Both game tests walk in from the west (`WarthogTests` warthog at x 20, mud and pool at x 30), the side that works. The arithmetic is from the source; not run.
**Fix:** within about 2.5 blocks of the spot, walk straight onto the block's middle with the move control and a time limit (say 5 s), not counted as tries (the tortoise's drink, `LeopardTortoiseGoals.java:274`, already asks "near" before counting). Plays as designed.

### 4 (B, proven that it loads land; the stutter likely): a warthog far from home loads its burrow's land from disk every second
**In play:** small server stutters, all night long, while a family or a visiting boar is near the edge of the loaded land and its burrow lies past it.
**Where:** `S/animal/WarthogDen.java:215-225`, `:472-477`; `S/animal/WarthogBurrow.java:591-603`; callers `S/animal/WarthogGoals.java:473`, `:493`, `S/animal/WarthogBirths.java:135`
**Proof:** `whole(w)` calls `WarthogBurrow.whole`, up to about 40 plain `level.getBlockState` reads, with no loaded-land check. On the server thread `Level.getBlockState` -> `ServerChunkCache.getChunk(..., true)` waits for the chunk. `NightGoal` asks once a second from wherever the warthog is; `runsHome` asks BEFORE it checks the 40-block distance (475-476). A boar on a visit is up to 160 blocks from home, a son who moves is given a burrow that far off (`WarthogBirths.leaveHome:239`), and grazing is up to 40 blocks away.
**Fix:** in `whole(w)`, when the site's chunks are not loaded (`LandReady.box` over its two far corners), keep the last answer (true at first) and read nothing; and put the distance check first in `runsHome`. No change in play. Callers that then act (`den.tick`) are at the burrow, so loaded.

### 5 (B, proven): a tortoise that sees grass or fruit it cannot reach stands staring at it and plans routes non-stop
**In play:** a tortoise by a fence, a wall or a ledge with grass (6 blocks) or ripe fruit (12 blocks) behind it plods to the nearest point and stays there for the rest of its grazing time, each day again.
**Where:** `S/animal/LeopardTortoiseGoals.java:361-375`, `:395-407`
**Proof:** the route to the closest point ends, `isDone()` is true and the plant is 2.5 or more off, so 374 calls `seek()`. `grazed` was not set, so `nextPlant` / `fruitNear` name the same plant; `until` is set 900 ticks ahead again (405), so the "it never got there: another" way out at 361-363 can never come. The new route is one square long and done at once: every 2 ticks a route search, a 25x25x3 fruit scan and a 13x13 grass scan.
**Fix:** at 374, when `plant != null`, set `grazed = plant` before `seek()`; and remember the last few it missed (two unreachable plants more than 2 blocks apart would otherwise take turns), or walk a few blocks on after a miss. The warthog's melons already do this (`missed`).

### 6 (C, proven): a family whose leader is a grown son never breeds
**In play:** after a sow dies, her family may never have piglets again though grown daughters live in it; the boars just never come.
**Where:** `S/animal/WarthogBirths.java:78-83`; `S/animal/WarthogDen.java:169-182`
**Proof:** with the mother gone nobody is `underMother`, and `leader` takes the lowest id of ANY sex. If that is a son, `leader(w) == w` is false for every daughter, so `breeder` and `ready` are false and `find()` never picks one. He leaves only if a boar home with fewer than 3 is loaded within 160 blocks (`leaveHome`); sons never die of age.
**Fix:** `leader` prefers a grown female over any male (a male only where no grown female lives). Changes only which grown one sleeps in the doorway.

### 7 (C, proven): a warthog killed on its way in or out of the burrow goes on gliding while it dies
**In play:** kill the sow as she charges out of the hole at night: her body slides backward down the tunnel while the death clip plays.
**Where:** `S/animal/WarthogEntity.java:836-837`
**Proof:** `tick()` runs `den.tick(this)` with no check for being alive; `follow` moves it by `setPos` (`WarthogDen.java:648-650`), and a dying body lasts 46 ticks (`tickDeath`). The same line lets a dying sow with a litter due (`carrying == 0`, INSIDE) still give birth (`WarthogBirths.tick:124`).
**Fix:** `if (!isAlive()) return;` before line 836 (after `caught`). No other change.

### 8 (C, proven): a young warthog being drawn in by a python stays drawn if the python dies in that moment
**In play:** kill a python in one blow (or have its chunk unload) in the at most 8 seconds it is luring a piglet: the piglet walks back to that spot and stands there day and night until the world is loaded again; only fright moves it, for a while.
**Where:** `S/animal/WarthogGoals.java:151-159`; `S/animal/WarthogEntity.java:288-292`
**Proof:** the lure is let go only by the python's own hunt goal (`RockPythonHunt.end` / `release`), and a dead or unloaded python's goals no longer run (Minecraft skips `serverAiStep` for the dead), so nothing calls `stop()`. `LureGoal` asks only `lure() != null` and stands above all but the flight. A blow that does not kill does end it.
**Fix:** in `LureGoal.canUse`, let go when the python is dead or removed (`w.lure(null, null, null)`).

## Checked and sound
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
