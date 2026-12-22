# Round 15: the honey bees and their hives (reading round, 2026-12-21)

**What was read (about 8,300 lines):** the hive book and everything in `bee/`, the hive blocks, the wild hives of new land;
the bees, the queen, the calm and the angry swarm, and how they are drawn.

**How it was read.** Opus readers side by side, each with its own files, read-only, every line; the brief they shared asked
for crashes, freezes, unloaded land, things lost on save, numbers that run away, animals stuck or unable to breed, server
code touching the screen's classes, and cost per tick. Vanilla facts were read in the NeoForge 21.1.256 sources. **The lead
(Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced them** (each
walked line by line where it says proven; nothing was run unless it says so).

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

11 findings: 4 A, 2 B, 5 C. The readers' own files: `round-15-readers/`.

## Grade A

### R15-1 (A, proven, checked): after `/time set day` the hives stop swarming, stop looking for flowers and stop leaving, for as many days as the world had run

**Status (2026-12-21): fixed (2258853b1; test `aHiveGoesOnAfterTheClockIsSetBack`): the whole page goes back with the clock (`Hive.clockBack`).**

**In play (2026-12-21):** A. in a world 30 days old, one `/time set day` (or noon, night) and for about 30 days of play no hive looks round its land again (flowers planted or gone make no difference), none swarms, a starving hive does not leave, and a swarm's cluster hanging that night hangs on for a month.

**Where:** `S/bee/HiveBook.java:319-322`, `:386`, `:326`; `S/bee/HiveLife.java:165-167`, `:182`, `:188`, `:202`

**Proof:** the hives' clock is the day clock (`HiveBook.clock` 70 -> `Colony.dayTimeAt` -> `level.getDayTime()`). Vanilla `/time set day` sets it outright to 1000 (`TimeCommand.java:19`, `:64-66`). `work` then only does `h.time = now`; the page's other clocks stay 30 days ahead: `lookedDay >= today` returns from `look` at once (386); `since(settledAt)` and `since(cupsSince)` are about -30, so `cups` (needs 12), a starving leave (needs 3) and `Due.SWARM` (needs 2) all wait; a cluster waits for `now >= h.leaveAt` (326). Same fault as R5-19 (dead mounds) and R13-4 (eagles).

**Fix:** at line 321 move the whole page: `h.shift(now - h.time)`, and in the same place `leaveAt` by as much and `lookedDay = min(lookedDay, today - 1)` (`shift` leaves those two out). Changes nothing else in play.

**Lead's check:** raised from B, as R13-4 (the eagles' same fault) was an A: every hive in the world stops for days or weeks after one `/time set day`.

### R15-2 (A, proven in the code, checked): hives laid in the last moments before the game is left never get a page: a dead hive for good

**Status (2026-12-21): fixed (c122e6850; no test: it needs a world closing): the queues of laid hives and tree holes are taken into the saved lists as the world closes, and emptied after.**

**In play (2026-12-21):** A. you explore new land, press Escape and quit. Later you find a hive there with its bees drawn on it, but none fly, it never warns or stings, holds no honey, and one snip of the shears takes the whole comb down. It never swarms either.

**Where:** `S/bee/HiveBook.java:57`, `:196-198`, `:215-224`, `:295-301`; `S/SavannaEvents.java:308-316`, `:323-333`

**Proof:** world making puts the block and adds the hive to the static queue `LAID`; no block code runs in a chunk being made, so this queue is the hive's only way to a page. Only `HiveBook.tick` empties it into the saved list, every 40 ticks of the world. The pause screen stops the world's ticks (vanilla `IntegratedServer.java:106-107`), but land already asked for goes on being made (`MinecraftServer.waitUntilNextTick` -> `pollTaskInternal` -> the chunk source's own tasks), and so while the server closes (`stopServer:614-623`). Those chunks are saved, the queue is not. `NewLandMounds` and `Forest` take their queues in on the world's closing (`onLevelUnload`, R8-11); the hives have no such step, and no look at a loaded chunk finds a hive with no page. The queue is not cleared either, so the next world opened takes the old world's places onto its own waiting list (`takeLaid` checks the dimension only); harmless there, since no hive block stands at them.

**Fix:** a `HiveBook.closing(level)` (takeLaid, then save) called in `onLevelUnload`, and `LAID.clear()` in `onServerStopped`. `tree/TreeHoles.LAID` (`TreeHoles.java:374-387`) has the same hole: its holes stay in the trunk but never reach the list of homes; the same two lines there.

**Lead's check:** raised from B, as R8-11 (the mounds' same fault) was an A. The path is walked, not seen in the game; the window is short (land still being made as you quit).

### R15-3 (A, proven by reading, plus a small stand-alone check of the list step; not seen in the game, checked): a calm swarm in the air when its land goes out of memory can crash the world, or break "Save and Quit"

**Status (2026-12-21): fixed (c6457466a): the loop is gone; the bees go by themselves once their swarm is gone.**

**In play (2026-12-21):** A. a swarm flies (about 15 s of whirling, then up to 40 s of flight), and the player quits, changes dimension or flies off far enough that the land unloads. The game crashes with "Exception ticking world". On quitting, the server's stop breaks off before its last save.

**Where:** `S/animal/BeeSwarm.java:349-359` (the loop at 356-358), swarmers made at 244-250.

**Proof:**
- The chunk goes hidden: vanilla `PersistentEntitySectionManager.updateChunkStatus` walks the section's live entity list and calls `stopTracking` on each; `ServerLevel.java:1819` then calls `onRemovedFromLevel()` with no removal reason set.
- `BeeSwarm.java:356` discards its three real bees whatever the reason. `Callback.onRemove` takes them out of the same section's list while it is being walked (they circle 1 to 2.4 blocks from the swarm, so usually the same section).
- Run alone with the same list and Guava iterator: order "b S b b", "b b b S" and "S b b b X" throw ConcurrentModificationException; "S b b b" alone does not. So not every time, but whenever a bee crossed into the section first or another mob came in after.
- Nothing catches it: `DistanceManager.runAllUpdates` > `ServerChunkCache.tick` > `ServerLevel.tick:382` > `MinecraftServer.java:1053`. On quitting it happens in the loop at `MinecraftServer.java:614-623`, before `saveAllChunks` (625) and `storageSource.close` (642). The pause menu's own save limits the loss; closing the window or a dedicated server loses all since the last autosave. The world may also stay locked until the game is restarted (likely, not checked).
- The one test (`HiveSwarmTests.java:404`) calls `remove(UNLOADED_TO_CHUNK)` by hand, which the game never does to this entity (finding 2).

**Fix:** delete the loop at 356-358. `BeeSwarmer.tick` (line 40) already discards a bee whose swarm is removed; for bees left in hidden land, let the swarm make new ones or discard them on a later tick. No change to play.

**Lead's check:** walked in Minecraft's own code: `updateChunkStatus` streams the section's live list, `onRemovedFromLevel` runs inside that walk, and `discard` takes the bees out of the same list.

### R15-4 (A, proven, checked): break the wood over a comb during its warning and 20 bees follow you with no end

**Status (2026-12-21): fixed (894a3024d; test `theGuardsGoWhenTheirHiveIsGoneMidWarning`): a hive gone in the middle of its warning calls its guards off.**

**In play (2026-12-21):** A. you come near a hanging hive, its guards buzz round your head, and you chop the log it hangs from. The hive falls away, but the guards stay round your head, faster than you can sprint and through walls, buzzing. They end only when you die, change dimension, log out or leave them in land that no longer ticks.

**Where:** `S/animal/AngryBeeSwarm.java:348-354`, `S/bee/HiveDefence.java:278-296` and `319-337`.

**Proof:**
- Breaking the log is no break of a hive, so `onBreak` (384) does not erupt it. `HiveBlock.updateShape` turns the comb to air, `onRemove` calls `HiveBook.removed`, and its page is gone.
- The warning is ended only inside the loop over `HiveBook.all()` (296), which no longer holds this hive. The loop at 278 drops a WARNING only when its swarm is already removed.
- The swarm's WARN state has no limit of its own: no time, no distance, no look at its hive (`hive`, line 346, is used only in HOME). It follows at 0.3 blocks a tick; a sprint is about 0.28.
- The same follows when a fire or hunger empties the hive in the 5 s of a warning (`HiveBook.leaveEmpty`).

**Fix:** in the loop at 278, a WARNING whose hive has no page in the book calls `t.swarm.calm()`. Its guards then fly to where the comb was and are gone.

**Lead's check:** raised from B: there is no way to shake them off but dying, leaving the world or outflying them.

## Grade B

### R15-5 (B, likely): a hive's daily look counts land that is not loaded as land with no flowers, and all the days you were away are lived on that number

**Status (2026-12-21): fixed (2b9587f1b; checks added to `theLookCountsThePlantsInFlower`): a look that saw less than three quarters of its land changes nothing and is done again; the little it missed is taken to be as rich as the rest.**

**In play (2026-12-21):** B. you fly or ride past a hive; days later you come back and find an empty old comb, though it stands among flowers. Most likely with a short view distance, at speed, or for a hive well to the side of your way.

**Where:** `S/bee/FlowerSurvey.java:110-119`; `S/bee/HiveBook.java:340-347`, `:392-403`

**Proof:** `step` passes over a chunk that is not loaded (113-117) but counts it as looked at, so `h.flowers` is only what was loaded. The hive takes its turn as soon as 6 blocks round it are ready (`landReady`), while the look reaches 48 blocks (49 chunks, 4 a turn: about 26 seconds, west to east). So a hive at the edge of the loaded land gets a part of its flowers, as its first look too, and keeps the number for the day. When the land comes back, `work` starts a new look but in the same turn lives `now - h.time`, all the days away, on the old number (343). A full hive eats 1.2 kg a day and a point gives 0.06, so under 20 points it starves: under 4 in 10 of the woodland's 52. Its half-full store is gone in about 10 days and it leaves (`HiveLife.due`). Not measured: how often a look sees that little (half the land seen still feeds a woodland hive; a poorer spot not).

**Fix:** `Look` counts the chunks it could not read; a look with any missing keeps the larger of the old and new number (a first one: scaled up by the share seen) and does not set `lookedDay`, so it is done again. Hives then starve only for want of flowers.

### R15-6 (B, proven): a swarm in the air is lost on save and quit; its "settles by the sums" never runs

**Status (2026-12-21): fixed (c6457466a, with R15-3; test `aSwarmInTheAirAsTheWorldClosesSettlesByTheSums`): as the server stops, land still loaded, each swarm in the air settles by the sums. Left: a swarm frozen in land already unloaded at that moment is still lost.**

**In play (2026-12-21):** B. quit while a swarm flies and its bees are gone for good: 55 in 100 of the hive's bees for a swarm, the whole colony for a leaving hive or a cluster setting off. A swarm that flies out of the land that ticks also hangs still in the air until someone comes near.

**Where:** `S/animal/BeeSwarm.java:349-355` and `372` (`shouldBeSaved` false).

**Proof:**
- The settling needs a removal reason that is set and does not destroy (line 351), so only an unload.
- Vanilla unloads only entities that are to be saved: `storeChunkSections` filters by `shouldBeSaved` before it hands them to `unloadEntity`. This swarm is never in that list, so it never gets `UNLOADED_TO_CHUNK`. When its land hides, `onRemovedFromLevel` comes with a null reason and line 351 skips.
- The hive's page was already cut or forgotten at the start (`HiveSwarming.java:162-177`), and nothing saves the swarm. No other place settles it (`settleBySums` has this one caller).
- Even with the reason fixed it would come too late on quitting: `ServerLevel.save` writes the hive book (817) before the entities (824), and by then the home's land is out of memory (`landReady`, `HiveSwarming.java:206`).

**Fix:** keep the swarms in the air (bees, honey, from, home) in the saved hive book from `BeeSwarm.pour` until they land or scatter, and settle those left over once their home's land is ready after a load. Plays as the class comment already promises.

## Grade C

### R15-7 (C, proven): shears cut 3 honeycomb off a swarm's cluster, which has no comb

**Status (2026-12-21): fixed (85ce19360): a cluster with no comb gives none.**

**In play (2026-12-21):** C. shears on the ball of bees hanging from a branch give 3 honeycomb (or an empty bottle, two honey bottles), with no anger, because a cluster is gentle.

**Where:** `S/bee/HiveHarvest.java:73-102`; `S/bee/HiveSwarming.java:271`

**Proof:** a cluster has a page with `min(honey, STORE[0]) = 1.0` kg (a full hive's swarm carries 4 to 5); `take` asks only `h.honey < 1.0`, never the stage or `h.bivouac`, though old wax at `STAGE_0` gives nothing (77). A new hive with no comb yet gives the same.

**Fix:** in `take`, return null for `h.comb == 0`. A player can then take nothing until the first comb is built.

### R15-8 (C, proven): an angry swarm that has used up its bees chases on, unseen and silent

**Status (2026-12-21): fixed (85ce19360): it goes home.**

**In play (2026-12-21):** C. mostly a creative player (never hurt) who stays within 50 blocks: after 4 to 5 minutes the cloud is empty, yet the hive stays "angry", its wall thin and no bees out, until the player goes past 50 blocks or under water.

**Where:** `S/animal/AngryBeeSwarm.java:404-437`.

**Proof:** each stinger takes one bee out of the cloud (`HiveBees.java:225-228`, `takeOne`) and dies after its sting. At 0 bees no more come out (`HiveBees.java:222`), `nextStinger` gives null and line 433 tries again every 5 ticks. `chase` never looks at `bees()`. `SwarmRenderer.java:165` draws nothing and `SwarmBuzzSound.java:53` is at volume 0.

**Fix:** in `chase`, with `bees() == 0` and no stinger out, go HOME. An angry hive then calms after its last sting.

### R15-9 (C, likely): after the game's resources load again, every wall and swarm bee can be frozen in an odd pose

**Status (2026-12-21): fixed (85ce19360): with R20-58.**

**In play (2026-12-21):** C. change a resource pack or the language, or press F3+T, in a world where a real bee was drawn before: the still bees on hives keep the wing and leg pose that bee last had, until the next reload.

**Where:** `S/client/bee/BeeFaces.java:336-360`.

**Proof:** `clear()` runs in `ModifyBakingResult`, in the preparing part of the reload. GeckoLib swaps in its new models only in the applying part, later (from knowledge of GeckoLib, its source was not at hand). The world is still drawn meanwhile (`GameRenderer.java:1028`), so `SwarmRenderer.java:66` calls `ready()` each frame and makes `rest` from the OLD model, whose bones still stand as the last real bee was posed. `rest` is then non-null and is never made again.

**Fix:** remember which `BakedGeoModel` the poses were made from and make them again when `GeckoLibCache` holds another. Looks only.

### R15-10 (C, proven path, cost not measured): a swarm flying to a far home reads its home's block while that land may be out of memory

**Status (2026-12-21): fixed (85ce19360): that land is no longer loaded.**

**In play (2026-12-21):** C. walk away from a swarm that flies the other way and there may be one short hitch.

**Where:** `S/animal/BeeSwarm.java:293`, `S/bee/HiveSwarming.java:129-136`.

**Proof:** `fly` calls `landingPoint` every tick, which does `level.getBlockState(goal)` with no `landReady` check. A home is up to 120 blocks off (`HiveHomes.HOME_FAR`) and was ready only when it was chosen. The swarm still ticks within the player's simulation distance while its goal lies up to 120 blocks beyond. The read then loads the chunk on the server thread; asked again every tick, it stays loaded, so one hitch, not many.

**Fix:** work the landing point out once when the goal is set, and read it again only within `DESCENT` blocks and with `landReady`. No change to play.

### R15-11 (C, proven, cost not measured): a swarm's slots are read out of the JSON file again every frame

**Status (2026-12-21): fixed (85ce19360): read from file once.**

**In play (2026-12-21):** C. a little frame time lost for each swarm in view.

**Where:** `S/client/bee/SwarmRenderer.java:176-180`, `S/bee/HiveSlots.java:244-256`, `290-303`.

**Proof:** `HiveSlots.launchers` and `all` go through `read(JsonArray)`, which makes new arrays and turns up to 265 slots of 7 numbers from text for each swarm, each frame. `WallCrawlers` keeps its walls in a map; this path keeps nothing.

**Fix:** keep the read slots by stage in `HiveSlots` (never changed by callers: `half` clones). No change to looks.

## Dropped after the lead's check

- Reader 1, 4: a swarm in the air when you quit is lost; the code meant to save it never runs. The same finding as reader 2's second, kept there
- Reader 1, 5: a swarm on its way reads its goal's block every tick, also when that land is no longer loaded. The same finding as reader 2's sixth, kept there

## Found sound (no finding)

From `1-hives.md`:

- A hive broken, burnt out, pushed by a piston, blown up, or replaced by `/setblock` or `/fill`: every way runs `HiveBlock.onRemove`, so its page and its place on the list of empty combs go; a change of stage or wall keeps them. A page whose block is gone is dropped on its next turn (`HiveBook.work`).
- The two halves: neither is left alone (`updateShape`), and a hollow is swapped for a hole and back in one go (`TreeHoleBlock.setPair`).
- World making never touches the live book: only the thread-safe queue; `WildHives.put` writes only inside its own chunk box, and every chunk works out the same site.
- Hives in land not loaded: the book, the tempers and the bees all ask `landReady` first (6 blocks round, as far as the fire check and the smoke read); the search for a home and for a cluster spot too.
- Swarms do not grow without end: 100 blocks between living hives, and a new land's hive too near one is taken away. Nor do they die out by the sums: a hive that swarms keeps 45 in 100 of its bees.
- Bees between the hive and the world: the few real bees are looks only and take nothing from the hive's number; a swarm's share comes off the hive as it leaves; stings are taken off once.
- Honey and wax: every take comes out of the store; breaking either half drops the wax once, none in creative; a closed hollow opens first and drops nothing.
- Loops: the catch-up after days away always ends (an hour a step, 64 swarms at most a turn).
- All fields of a page are saved; `landing` is not, on purpose. Tempers and bees are cleared when the server stops.
- A swarm chasing a player when its land unloads: it freezes and goes home when the land is back; the hive is not left angry.
- Every stage a hanging hive or a hollow can have has its bee places in both slot files, the empty ones too (none, so no swarm comes from an old comb).

From `2-bees.md`:

- The real bees, the queen and the angry swarm: never saved; a bee more than 48 blocks from every player is discarded, also when its world has no players. Counts are capped (10 a player, 4 stingers, 3 swarmers, 1 queen a hive).
- An angry swarm whose target dies, logs out, changes dimension or turns spectator goes home. A respawned player is not chased again. A hive broken by hand while its swarm is out: the swarm rises and is gone. A stinger whose swarm is gone is discarded.
- An angry swarm in land that goes hidden stays in memory and goes on when the land is back; it discards nothing in `onRemovedFromLevel`, so finding 1 is the calm swarm's only.
- Spectators are never targets. Creative players are chased but not hurt (meant so).
- A swarm landing at the moment of a quit: its hive already has its page, and `landing` is not saved.
- `HiveBees` and `HiveDefence` static maps are cleared when the server stops. The buzz stops with its entity.
- Drawing: a missing hive, a missing ridden creature and 0 bees are handled. The batch closes both its buffers each frame and lets go of its poses. Wall and crawler caches are bounded.
- `HoverFlight`: the search is bounded (4000 cells), a flight has a time limit, and unloaded land counts as a wall.
- `WallCrawlers` keeps the last client world until the next one is drawn: one world at most, not growing.
