# Round 22, reader 5: the shared colony brain, food and numbers

F = `framework/src/main/java/com/antcolonies`, S = `savanna/src/main/java/com/antcolonies/savanna`.

**Read whole** (package lines and imports skipped): `F/colony/`: FoodStore, FoodMap, FoodWays, ForagingHoles,
ForagingTrails, Meals, WorkerFood, NurseFood, Population, Brood, QueenCare, AwayLife, AwayReport, FieldLife, Neighbours,
DangerMap, Caste, ColonyRole, NestLife, NestLedger, ColonyManager. All of `F/species/`: SpeciesProfile, SpeciesProfiles,
KeysRead, SpeciesBodies, SpeciesSection. `savanna/src/main/resources/data/antcolonies/species/macrotermes.json` and
`megaponera_analis.json` (every value, without their comments).
`F/entity/AntEggEntity.java`. `docs/reviews/full/round-01-colony-brain.md`.

**Read in part:** `F/colony/Colony.java` 95-1044; `F/colony/Nest.java` 224-333, 795-801, 1147-1165;
`F/colony/ColonyParts.java` and `LandReady.java` (the parts asked about); `F/entity/AbstractAntEntity.java` 2465-2600;
`F/entity/AntLarvaEntity.java` 60-231; `F/entity/WorkerHunger.java` 30-100; `F/ModEvents.java` 28-60;
`S/colony/FungusGarden.java` 60-400; `S/colony/GardenAway.java` 40-86; `S/colony/GalleryUpkeep.java` 119-440;
`S/colony/GalleryWeb.java` 259-298, 390-470, 781-893; `S/colony/GalleryCatchUp.java` 20-86;
`S/entity/TermiteQueenEntity.java` 95-270; `docs/OPEN-BUGS.md` (searched for each finding's subject); round 5's R5-52,
R5-54 and R5-85. Minecraft's own `ServerLevel`, `MinecraftServer` and `PersistentEntitySectionManager` (the parts quoted).

Nothing was run: no build, no test, no game. All of this is from reading.

### 1 (C, proven): one block the termites cannot dig, put into a gallery that leads to food, stops every new tunnel to food for as long as that food stands

**In play:** the player digs into a gallery to watch, leaves a cobblestone, a torch or water in it and covers the hole. If
that gallery is on the way to a log or hay the colony has tunnelled to, the colony digs no new tunnel to any other food:
hay or dead wood put down elsewhere by the mound is only visited over the ground. It lasts until the first food is
eaten up; a big dead log lasts long. The galleries still spread, so it looks as if the termites just ignore the new food.
**Where:** `F/colony/ForagingHoles.java:501-502` and `513-515`, `224-231`; `F/colony/Nest.java:795-801`, `1147-1165`
**Proof:**
1. Every 10 seconds `ForagingHoles.tick` goes through the tunnels to food still in use and does `digging |= !dug` (502);
   with `digging` true it returns before looking for new food (513-515, "one new tunnel at a time").
2. `dug` is `isDug` (224-231): every block of the way from the shaft must be air, a food heap or a ramp
   (`Nest.isDugOut`, 795-801). The way holds the blocks of the galleries it branches from too, so the block may lie in an
   older gallery, and a tunnel finished long ago counts again as "being dug".
3. The diggers pass over anything that is not soil (`firstDiggable`, 1153-1155), so the block is never taken out.
4. Nothing drops a tunnel whose food still stands: it is only marked spent when the food is gone (489-494), and the
   filling-in leaves a way to live food alone (`S/colony/GalleryUpkeep.java:257-261`).

This is the same fault as R5-54, whose fix changed only the gate for the spreading (`GalleryWeb.diggingLeft`). R5-54's
note says no piece starts from behind the block; this second gate, which stops pieces from everywhere, is not named.
How often a player leaves such a block on a way to food is a guess; the path itself holds.
**Tried to refute:** the builder numbers' catch-up asks the same check (`GalleryCatchUp.growNow` ->
`checkNewHolesNow` -> `tick`), so it does not help; soil that falls in is dug again, so only other blocks and water do it.
**Fix:** let line 502 ask the diggers' own question, as `GalleryWeb.diggingLeft` does: "being dug" only while
`firstDiggable` still finds a block in the tunnel. Termites then tunnel to the next food; nothing else changes.

### 2 (C, proven): with the daylight cycle switched off, each time the player walks away the colony gets a whole night's harvest at once

**In play:** in a world where the sun is held still (`/gamerule doDaylightCycle false`, handy for watching or building),
the player goes more than 80 blocks from a termite nest and stays away over a minute. At that minute the colony is
credited with one whole night of foraging in a single second: the comb store jumps up and the tufts round the open holes
are eaten off. It happens again on every such trip.
**Where:** `F/colony/FieldLife.java:386-406`, `431-438`; `F/colony/AwayLife.java:426-446`
**Proof:**
1. For the first 1200 ticks away no part runs (`AwayLife.tickAway` calls `tickPartsAway` only once `isAway`, 443-444), so
   `FieldLife`'s last look at the clocks is then at least 1200 ticks old.
2. With the cycle off Minecraft's game time goes on and the time of day does not (`ServerLevel.tickTime`, 444-453).
3. `clockJump` works out where the time of day "should" be, last time + 1200, and finds it 1200 behind. Over 200 off
   counts as a jump, and a jump back is read as going forward round the day: `floorMod(-1200, 24000)` = 22,800 ticks.
4. From midday that span holds the whole night, so `forageSkippedNight` runs with all of it (398-405). The check that
   the clock stands still comes only after, at 407.
5. From the next second on the clocks are read each second, so it is once a trip. The same happens near the nest after
   any gap of 10 seconds in which the queen's land was not loaded (`ColonyManager.tickColonies`).
**Tried to refute:** the harvest is held to the room in the store, the plants near the open holes and the foragers there
are, so it is about a day's food too much each trip, not endless. The test (`TermiteAwayTests`, about 352-366) gives
`clockJump` only gaps of 20 ticks, or pretends the standing clock with no gap.
**Fix:** ask "did the clock stand still?" (`day == wasDay`) before asking for a jump; the gap is then foraged at the
night's share, as every other second of such a world is. Nothing changes in a normal world.

### 3 (C, likely): on a dedicated server stopped with a player at a nest, the workers that were out can all starve at once when somebody comes back much later

**In play:** friends play on a server. It is stopped (or restarted) while somebody stands at a nest. It then runs an hour
or more with nobody near that nest. The next visitor finds the workers and soldiers that were real mobs (up to 50 of
200) dropping dead in the first second, though there is comb in the store. Not in a single-player world: there no time
passes between quitting and coming back.
**For Astra:** yes
**Where:** `F/ModEvents.java:38-55`; `F/colony/AwayLife.java:542-549`; `F/entity/WorkerHunger.java:61-76`;
`S/entity/TermiteWorkerEntity.java:175-179`, `S/entity/TermiteSoldierEntity.java:448-452`
**Proof:**
1. A real insect is written down for the numbers only when it leaves the loaded land (`onLeaveLevel` -> `freeze`).
   Closing the world saves insects without that message (`ServerLevel.close` -> `PersistentEntitySectionManager.close`
   -> `saveAll`; the leave event is posted only in `onTrackingEnd`). Round 1 noted this as a fact, without what follows.
2. After the restart the nest's land is not loaded, so the colony lives as numbers; these insects are in the headcount
   but not among the numbers, and nobody feeds them. `foldLoaded` cannot take them either: it needs the land loaded.
3. A 1.21.1 server goes on counting time with nobody on (no pause for an empty server in this version's `MinecraftServer`).
4. When the land loads, `cameBack` finds no record and lets each carry on with its old last meal. Once a second the
   hunger clock compares it with now: 72,000 ticks (1 hour) or more and it dies at once, with no chance to eat.
   Hungry larvae go the same way (`AntLarvaEntity`, 48,000 ticks); eggs just hatch.
**Not settled:** seen on paper only; how many are real at the stop depends on the hour.
**Tried to refute:** a server stopped with nobody near is right (they were written down as the land unloaded). A nest in
the always-loaded land round the world's spawn is right too: `foldLoaded` takes them a minute after the start.
**Fix:** as the server stops, let every colony write its loaded insects down as `freeze` does. Coming back within the
minute of grace they carry on as today; after that they are numbers, fed like the rest.

### 4 (C, likely): the check for runways and new tunnels still reads plants without asking whether their land is loaded

**In play:** with a view distance of about 8 chunks or less, the player walks away from a grown nest, still within 80
blocks of it: now and then a short hitch as the game loads a piece of land behind them that it had just put away.
**Where:** `F/colony/ForagingHoles.java:626-627`, `887-888`, `979-987`; the list: `F/colony/FoodStore.java:380-440`
**Proof:**
1. `FoodStore.plants()` is scanned at most every 100 ticks, so the list may hold plants whose land went out up to 5
   seconds ago.
2. `tickRunways` (627) and `pickFoods` (888) call `isRich` first on each plant, and `isRich` (984-987) reads the block
   with no `LandReady` before it. Reading a block of land not loaded makes the server load it there and then.
3. R1-47 named this very list ("a list up to 5 seconds old") and is marked fixed; `FieldLife` has its guard, these two not.
**Not settled:** how often a rich plant lies in the ring just unloaded. The nest counts as near up to 80 blocks and its
food reaches about 50 farther, so at the owner's view distance of 10 chunks (160 blocks) it should hardly ever happen.
**Tried to refute:** `isSmall` and the food's own checks at 489 and 601 are guarded, and the 10-second pace of the check
makes it rare; neither covers these two loops.
**Fix:** `isRich` answers "no" where `LandReady.at` does. The plant is looked at again 10 seconds later.

## Sound

- **The books, ants:** the headcount and the numbers inside change together in old age, starving, losses, hatching, going
  in and coming out; none can go below nought; an insect cannot be folded into the numbers twice (R1-43 holds).
- **The books, food:** what is eaten or crumbles while away never exceeds the old comb the brain knows of; on return the
  layers are put on, ripened, aged and only then taken off, so the eaten layers do come off. I looked for food made from
  nothing here and found it only if a player already sees all the comb in the second the nest loads.
- **Clocks:** hunger and ages by game time; a slept night, `/time set` forward or back are right with the sun running.
- **Two neighbours, danger, trails:** bounded, fade by game time, saved, forgotten.
- **Species files:** a broken file keeps the old numbers on `/reload` and stops a start with a clear message (R1-2,
  R1-42 right); the numbers divided by must be above nought (R1-4 right); both files' values make sense together. Many
  plain numbers still take a negative one, but no one does harm unless somebody types it, so it is no finding.
- **Round 1's fixes looked at again and right:** R1-1 to 4, 7 to 14, 26 to 30, 35, 37, 42, 43, 45, 46, 48. R1-47 not whole (4).
- **Too rare to list:** a colony whose last member dies while a player is there does not mark its name as ended, so a
  body of it still lying in land not loaded would wake with no colony (`ColonyManager.java:138-142` against 110-116).

## Not reached

- `Colony.java` past line 1044, `Nest.java` but for the parts above, `BuildLife`, `Strays`, `Watchers`.
- The workers' own goals (`StoreFoodGoal`, `ClipGrassGoal`, `GoInsideGoal`, `EatGoal`, `ScoutGoal`): who holds what as a
  goal is cut short was not walked from this side.
- The plans in `docs/plans/` were searched, not read.
- Cost with 100 insects: only looked at in passing, nothing measured.
- `PreyPile` and the Matabele ants' food as numbers (another agent's).
