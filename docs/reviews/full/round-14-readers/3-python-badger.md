Round 14, reader 3: the rock python (its entity, mind, hunt, route finder, body rail) and the honey badger, their models, spawning and breeding.

### 1 (B, proven): after a flight the python takes up its old rest wherever the flight ended, even afloat in the river
**In play:** walk up to a python resting in its coil until it slips away. It flees (to water first, if any is within 16 blocks) and then curls up right there: floating coiled on the river, on a slope or half inside a bank, and stays so until its part of the day is over (basking up to 2.5 minutes, the shade rest up to 5; much longer after a meal, when the night counts as shade too).
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonMind.java:385-391`, `:479-485`, `:194-197`
**Proof:** resting, `DayGoal.phase` is REST and `coiling` true (463, 474-476). A foe pressing it ends in `p.flee` (287; also `RockPythonEntity.hurt` 714). `FleeGoal` stops `DayGoal`, whose `stop()` (394-397) leaves the phase. The flight ends the moment it is in the water (194-195). `DayGoal.start` -> `restart()` returns early for phase REST in the same part of the day (387-388), so `rest()` asks for COILED/SLEEP (480-482). The checks for water (459) and for level ground (`coilFits`, 463) are only in `arrive()`, which is not run again. `coilHere()` then only tests that its small box fits.
**Fix:** in `restart()`, keep the rest only if it still lies where it rested (remember the place; else `plan()`). It then goes to a proper new spot, as `arrive()` says it should ("never rests afloat").

### 2 (C, proven): a python moved while it lies coiled is drawn at its old place, and jumps back there when it uncoils
**In play:** teleport (`/tp`) or pull on a lead a python that is coiled: the snake stays drawn at the old spot while its head box is at the new one, and as it uncoils it snaps back to the old spot (at the new height, so possibly inside the ground or in the air). Dug from under, it falls but is still drawn floating.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonEntity.java:567-577`, `:729-732`, `:1151-1159`; `savanna/src/main/java/com/antcolonies/savanna/client/RockPythonModel.java:87-92`
**Proof:** `coilHere` stores the coil's x, y, z in `DATA_COIL` (559). Nothing compares it with the box again: `tick()` only holds the heading (730-732). `uncoil()` sets x and z from the stored coil with `getY()` of now (570-571), with no check for room. The save writes the same mixed place as `Pos` (1152-1158), and `Pos` is overwritten because Minecraft writes it before `addAdditionalSaveData` (`Entity.saveWithoutId`, 1737-1742). Python and lead: `Mob.canBeLeashed` (1405) is not overridden, and a lead's pull adds to the movement of any mob (`Leashable`, 166-173). A move to another dimension is safe (a new entity, the coil is not saved).
**Fix:** in the server's `tick()`, when the box is farther from the coil's middle than its head lay (plus a block), or off its height, clear `DATA_COIL` and go to CALM without moving the box. No change to normal play.

### 3 (C, proven): the python's meal is counted only when its swallowing clip is over, not when the young one is gone
**In play:** leave the world in the 3 to 4 seconds after the young warthog disappears down its throat: on return the python is hungry and hunts another. The other way round: with the pair in loaded land that stands still (past the simulation distance) for the rest of the duet, the python counts as fed though the young one is still alive beside it.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonHunt.java:505-519`, `:532-537`, `:585-589`; `framework/src/main/java/com/antcolonies/entity/body/Duets.java:808-812`, `:819-824`
**Proof:** the young is discarded at the clips' tick 300 (piglet) or 382 (teen) (Duets 824), the duet ends at 360 or 460 (table `duets/african_rock_python.json`). Until then only `ateSeen` is set (508), which `save` does not write (585-589); `fullUntil` is set in `fed()` at the end (516). The duet itself is not saved, so after a reload nothing is owed to it. Second case: `Player.tick` returns DONE as soon as the game time is past the length (809-811), before the swallow at 819, and the hunt calls `fed` on any DONE (515). (Only with a short simulation distance: past 128 blocks the python is removed.)
**Fix:** call `fed(duet)` once, the first tick `ate()` is true, and at the end only put it in its FULL pose when `ateSeen`. No visible change.

### 4 (C, proven): a python or a badger killed in the middle of its bite still lands it
**In play:** you kill the snake (or the badger) as it lunges, and up to a second later the dying body still hurts you and knocks you back.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/RockPythonEntity.java:755-763`, `:664-682`; `savanna/src/main/java/com/antcolonies/savanna/animal/HoneyBadgerEntity.java:466-470`, `:385-400`
**Proof:** a dying mob goes on ticking (both have their own `tickDeath` of about 2 to 4 s). Neither `tick()` asks `isAlive()` before the clip's bite tick, and nothing resets the doing at death; `bite()` and `biteLands()` check only the other one. The bite comes 22 ticks after a strike starts (python, blend 12 + 10) and 12 after (badger).
**Fix:** `if (d == STRIKE && isAlive() && ...)`, and the same for the badger's BITE. No other change.

## Checked and sound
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

## Read in full
RockPythonEntity, RockPythonMind, RockPythonHunt, PythonNavigation, HoneyBadgerEntity, HoneyBadgerGoals, SnakeRail, RailedSnake, SnakeWay, BlockColumns, ClipMap, RockPythonModel, RockPythonRenderer, HoneyBadgerModel, HoneyBadgerRenderer; with them AnimalLife, HitChain, Placement, GroundTop, LandReady, most of Duets, the warthog's half of the duet, both life, spawn and loot files. Not read: RiverZones, BigSavanna, MoveRider.
