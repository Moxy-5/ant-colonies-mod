# Round 22, reader 4: the shared colony brain, the nest side

**Read whole**, in `framework/src/main/java/com/antcolonies/colony/`: Colony, ColonyManager, ColonyPart, ColonyParts, ColonyHooks, ColonyNews, ColonyQuestions, Nest, NestPlan, NestWalls, NestLife, NestLedger, NestLayout, BuildLife, TunnelRoute, RunwayRoute, Refuse, GroundReader, GroundTop, LandReady, Watchers, Claims, Strays, WorldDays, AwayLife, QueenCare. Also `season/Seasons`, `ModEvents`, `ShutdownChunks`, `ColonyFrameworkMod`, `entity/goal/SealGoal`, `entity/goal/DigGoal`.

**Read in part**, to follow a trail: Population, `block/WithheldTicks` (tick), the goals GoInsideGoal, QueenToRoomGoal, StayWithQueenGoal, FeedQueenGoal, AbstractAntEntity (the "inside" judges), and in the savanna mod TermiteQueenEntity, MatabeleQueenEntity, Alarm, MatabeleNest, PreyPile, `macrotermes.json`; round 1's file (whole), the R6-20 part of round 6's, `docs/OPEN-BUGS.md`, `docs/DESIGN.md` lines 738-757; Minecraft's ServerLevel and MinecraftServer (the tick).

### 1 (A, proven): a torch left on the floor of a termite queen's room makes the colony count her as "not home", so nobody feeds her, she lays no more eggs, and she starves five game days later

**In play:** Dig down into a grown mound to look at the queen, put a torch on the floor of her chamber to see her, and close it up or walk off. From that second no worker brings her food and no egg comes. After five game days without food she dies, and the colony dwindles and ends. The nest looks well all the while, and the workers may even close the ceiling over the torch, so nothing shows the cause. Any block that is not air on one of the room's nine floor blocks does it: a torch, a lantern, a carpet, a cobblestone. A queen still small enough to walk is less badly hit: she and the king leave for the little founding chamber and are fed there.

**Where:** `framework/src/main/java/com/antcolonies/colony/Nest.java:411-423` (`isFinished`, its second loop), `:383-408` (`getHomeChamber`), `:795-801` (`isDugOut`); `framework/src/main/java/com/antcolonies/colony/QueenCare.java:105-110, 116-120, 300, 454-464`.

**Proof:**
- The queen's room counts as her home only while `isFinished` is true, and that asks `isDugOut` of every block of the room: air, a heap or a soil ramp, nothing else. R6-20's fix (a torch in the chimney) loosened only the way in to the room (`isWayOpen`), not the room itself, so it is half a fix.
- With the torch there `getHomeChamber` falls through to the founding chamber. That lies on the other side of the shaft, its middle several blocks from hers.
- `isQueenHome` wants her within 2.5 blocks of the home room's middle: false.
- `needsFeeding` and `layInStream` both ask `isQueenHome`, so `FeedQueenGoal` never starts and no egg is laid. Away from the player the same answer, noted by `NestLife.watch`, stops the nurses there too (`wantsFoodAway`).
- `QueenToRoomGoal` would walk her to the founding chamber, but a termite queen past half size cannot move (`TermiteQueenEntity.isTooBigToWalk`, `too_big_to_walk_at` 0.5; full size is at 60 members).
- Her hunger clock runs while she wants food and gets none; `starve_ticks` is 120000, five days (`macrotermes.json:72`).

**Tried to refute:** I looked for anything that clears the torch. The diggers take only soil (`isSoil`), the sealers skip every planned nest block (`NestWalls.java:69`), and nothing in either mod's colony code removes a torch. Clocks that hold her hunger off (an egg on the way, a full nursery) run out once she stops laying. Taking the torch away sets everything right again, if it is done in time. The code path is proven; it was not played.

A Matabele nest is hit less: its queen can walk, so she moves to the next finished room. Only a nest with one room leaves her with no home.

**Fix:** in `isFinished`, ask `isWayOpen` of the room's blocks too. That covers everything the insects walk through. For a solid block, better still: once a room has been finished it stays the queen's home as long as its middle block and its way in are open. It changes nothing in an undisturbed nest.

**For Astra:** yes (Nest is shared; the player meets it with termites)

### 2 (B, proven): a torch at the bottom of a termite nest's shaft stops all digging and makes the colony forget that its rooms are part of the nest

**In play:** Dig down through the middle of a mound, land at the bottom of the shaft and put a torch there. The colony never digs another block: no new garden rooms, no longer galleries, and no soil from digging for the mound. By day the termites resting in the rooms think they are outdoors, so they walk out of them into the galleries. Breaking into a room raises no alarm, and a hole in a room's wall is no longer closed. It lasts until the torch is taken away.

**Where:** `framework/src/main/java/com/antcolonies/colony/Nest.java:263` and `:241` (digging), `:871` and `:876-878` (`isOpenAir`), `:892` and `:898` (`buildNestCells`).

**Proof:**
- These places still ask "is it air?" of the shaft's bottom block (or of the founding chamber's shaft block). `isWayOpen`, made for this case by R6-20's fix, is asked only in `isFinished`, `isShaftOpen` and `getRoomCells`.
- `findDigTarget` returns null at line 263, before any room, garden, gallery or mound tunnel is looked at. The catch-up digging while nobody watches (`BuildLife`) uses the same list, so it stops too.
- `buildNestCells` leaves out the whole layout and the mound's tunnels, so `isInside` is false in every room.
- From that: `GoInsideGoal` sends each termite in a room to a cell that does count; `AbstractAntEntity.mayBeAt` refuses the rooms by day; `NestWalls.getLeaks` starts from cells that no longer include the rooms; `Alarm.isBreakIn` (`Alarm.java:312-333`) says no for a room's wall.

**Tried to refute:** The queen is still fed, because `isShaftOpen` does use the new rule, and the night's foraging holes are opened by another list, so the colony does not starve. That is why this is B and not A. I also checked that the workers do not wall the rooms off as a "leak": they do not. Matabele nests take the other branch (line 896) and are not hit.

**Fix:** use `isWayOpen` in those five places. It does not change how the game plays otherwise.

### 3 (C, likely): with the game frozen by `/tick freeze`, some colonies' brains go on running, up to 20 times too fast

**In play:** Type `/tick freeze` to look at a scene. Everything stands still except the colonies' brains. One colony in twenty, by chance, has its once-a-second work done every tick: after a minute of frozen game its hidden young are 20 minutes older. The young a player cannot see hatch and grow, and a colony the player has just come back to goes on changing blocks out of sight.

**Where:** `framework/src/main/java/com/antcolonies/ModEvents.java:59-66`; `framework/src/main/java/com/antcolonies/colony/NestLife.java:234`; the same in `framework/src/main/java/com/antcolonies/block/WithheldTicks.java:57-70`, for a spectator.

**Proof:**
- Minecraft fires the level tick event also while frozen (`MinecraftServer.java:1049, 1058`), but moves the game time on only when not frozen (`ServerLevel.tick`: `tickTime()` stands under `runsNormally()`).
- `onLevelTick` picks the colonies whose turn it is by `gameTime % 20`. With the time standing still that is the same twentieth every tick.
- An egg's clock is counted down by 20 at each call (`one.left() - 20`), not read from the game time.
- For a spectator, `WithheldTicks` gives the same twentieth of the chunks a whole second of plant and block ageing every tick.

**Tried to refute:** Neither mod's server code asks whether the game is frozen; only the filming tools do. Clocks that compare game times do stand still, so hunger is not hit. "Likely" because it was not watched in the game.

**Fix:** leave `onLevelTick` at once when `!level.tickRateManager().runsNormally()`. It changes nothing else.

## Sound

- Saving and loading: every key written by Colony, Nest, NestLife, NestLedger, BuildLife, AwayLife and QueenCare is read back under the same name, with a sensible value where an older save has none. A colony record that cannot be read is kept and written back.
- Fixes of November looked at again in the code and found right and whole: R1-1, 16, 17, 18, 19, 20, 21, 22, 24, 26, 27, 28, 29, 30, 36, 42, 43, 45, 46, 47 and R5-24. Only R6-20's is half done (findings 1 and 2).
- Chunk edges: the nest code I read asks whether land is loaded before it reads a block.
- A colony dying near, or far away: ended once; insects, eggs and larvae frozen in land not loaded leave when it loads.
- A player's solid block in the shaft shuts the nest: meant so.
- Water let into a nest is never cleared, and the queen then counts as "not home" as in finding 1. Not listed as a finding: `docs/DESIGN.md` plans the colony's answer to floods for after M11.

## Not reached

- Nothing was played or run; all of this is from reading.
- Followed only as far as a trail needed: Population past its middle, Brood, the alarm, the mound.
- Doubts not settled: whether a change made only while a player is near is always marked for saving; what a colony does if its queen is counted as lost and her body then loads after all (very rare).
