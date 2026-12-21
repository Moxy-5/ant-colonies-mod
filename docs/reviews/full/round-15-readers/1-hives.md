Round 15, reader 1: the honey bees' hives: the hive book and everything in `bee/`, the hive blocks, their registry, and the wild hives of new land.

S = `savanna/src/main/java/com/antcolonies/savanna`. "Vanilla" = the unpacked Minecraft source.

### 1 (B, proven): after `/time set day` the hives stop swarming, stop looking for flowers and stop leaving, for as many days as the world had run
**In play:** in a world 30 days old, one `/time set day` (or noon, night) and for about 30 days of play no hive looks round its land again (flowers planted or gone make no difference), none swarms, a starving hive does not leave, and a swarm's cluster hanging that night hangs on for a month.
**Where:** `S/bee/HiveBook.java:319-322`, `:386`, `:326`; `S/bee/HiveLife.java:165-167`, `:182`, `:188`, `:202`
**Proof:** the hives' clock is the day clock (`HiveBook.clock` 70 -> `Colony.dayTimeAt` -> `level.getDayTime()`). Vanilla `/time set day` sets it outright to 1000 (`TimeCommand.java:19`, `:64-66`). `work` then only does `h.time = now`; the page's other clocks stay 30 days ahead: `lookedDay >= today` returns from `look` at once (386); `since(settledAt)` and `since(cupsSince)` are about -30, so `cups` (needs 12), a starving leave (needs 3) and `Due.SWARM` (needs 2) all wait; a cluster waits for `now >= h.leaveAt` (326). Same fault as R5-19 (dead mounds) and R13-4 (eagles).
**Fix:** at line 321 move the whole page: `h.shift(now - h.time)`, and in the same place `leaveAt` by as much and `lookedDay = min(lookedDay, today - 1)` (`shift` leaves those two out). Changes nothing else in play.

### 2 (B, proven in the code): hives laid in the last moments before the game is left never get a page: a dead hive for good
**In play:** you explore new land, press Escape and quit. Later you find a hive there with its bees drawn on it, but none fly, it never warns or stings, holds no honey, and one snip of the shears takes the whole comb down. It never swarms either.
**Where:** `S/bee/HiveBook.java:57`, `:196-198`, `:215-224`, `:295-301`; `S/SavannaEvents.java:308-316`, `:323-333`
**Proof:** world making puts the block and adds the hive to the static queue `LAID`; no block code runs in a chunk being made, so this queue is the hive's only way to a page. Only `HiveBook.tick` empties it into the saved list, every 40 ticks of the world. The pause screen stops the world's ticks (vanilla `IntegratedServer.java:106-107`), but land already asked for goes on being made (`MinecraftServer.waitUntilNextTick` -> `pollTaskInternal` -> the chunk source's own tasks), and so while the server closes (`stopServer:614-623`). Those chunks are saved, the queue is not. `NewLandMounds` and `Forest` take their queues in on the world's closing (`onLevelUnload`, R8-11); the hives have no such step, and no look at a loaded chunk finds a hive with no page. The queue is not cleared either, so the next world opened takes the old world's places onto its own waiting list (`takeLaid` checks the dimension only); harmless there, since no hive block stands at them.
**Fix:** a `HiveBook.closing(level)` (takeLaid, then save) called in `onLevelUnload`, and `LAID.clear()` in `onServerStopped`. `tree/TreeHoles.LAID` (`TreeHoles.java:374-387`) has the same hole: its holes stay in the trunk but never reach the list of homes; the same two lines there.

### 3 (B, likely): a hive's daily look counts land that is not loaded as land with no flowers, and all the days you were away are lived on that number
**In play:** you fly or ride past a hive; days later you come back and find an empty old comb, though it stands among flowers. Most likely with a short view distance, at speed, or for a hive well to the side of your way.
**Where:** `S/bee/FlowerSurvey.java:110-119`; `S/bee/HiveBook.java:340-347`, `:392-403`
**Proof:** `step` passes over a chunk that is not loaded (113-117) but counts it as looked at, so `h.flowers` is only what was loaded. The hive takes its turn as soon as 6 blocks round it are ready (`landReady`), while the look reaches 48 blocks (49 chunks, 4 a turn: about 26 seconds, west to east). So a hive at the edge of the loaded land gets a part of its flowers, as its first look too, and keeps the number for the day. When the land comes back, `work` starts a new look but in the same turn lives `now - h.time`, all the days away, on the old number (343). A full hive eats 1.2 kg a day and a point gives 0.06, so under 20 points it starves: under 4 in 10 of the woodland's 52. Its half-full store is gone in about 10 days and it leaves (`HiveLife.due`). Not measured: how often a look sees that little (half the land seen still feeds a woodland hive; a poorer spot not).
**Fix:** `Look` counts the chunks it could not read; a look with any missing keeps the larger of the old and new number (a first one: scaled up by the share seen) and does not set `lookedDay`, so it is done again. Hives then starve only for want of flowers.

### 4 (C, proven): a swarm in the air when you quit is lost; the code meant to save it never runs
**In play:** a swarm pours off a hive, you save and quit within the next half minute or so (longer if it is on the way to its home): that half of the colony, or all of it if it was leaving, is gone when you come back.
**Where:** `S/animal/BeeSwarm.java:347-355`, `:371-374`; `S/bee/HiveSwarming.java:198-203`
**Proof:** `settleBySums` waits for the swarm's removal with its chunk. The swarm says `shouldBeSaved() == false`, and vanilla hands only entities that should be saved to the unloading (`PersistentEntitySectionManager.java:194-209`: the filter, then `list.forEach(entityAction)`, the one place that calls `unloadEntity`). So it is never removed: in the same game it stands frozen and goes on when its land is back (fine), and on quitting it vanishes. Its hive gave the bees away at the start (`HiveSwarming.go:162-177`). The test calls `s.remove(UNLOADED_TO_CHUNK)` by hand (`HiveSwarmTests.java:404`), which the game never does.
**Fix:** keep the swarms in the air in the hive book (from, home, bees, honey), saved, and settle those left over at the first tick after a load; or settle them in `ServerStoppingEvent`, while the land is still loaded.

### 5 (C, likely): a swarm on its way reads its goal's block every tick, also when that land is no longer loaded
**In play:** a short hitch as you walk away from a flying swarm.
**Where:** `S/bee/HiveSwarming.java:129-137` (`landingPoint`), called each tick from `S/animal/BeeSwarm.java:293`
**Proof:** the goal (up to 120 blocks off) was loaded when it was picked; walk the other way for the up to 40 seconds of the flight and it can lie outside the loaded land while the swarm still ticks. `level.getBlockState(goal)` then reads that chunk from disk on the server thread and holds it loaded till the swarm lands. The land was made before, so it is a hitch, not a long freeze.
**Fix:** work the landing point out once, when the goal is picked, and again only within `DESCENT` of it.

### 6 (C, proven): shears cut 3 honeycomb off a swarm's cluster, which has no comb
**In play:** shears on the ball of bees hanging from a branch give 3 honeycomb (or an empty bottle, two honey bottles), with no anger, because a cluster is gentle.
**Where:** `S/bee/HiveHarvest.java:73-102`; `S/bee/HiveSwarming.java:271`
**Proof:** a cluster has a page with `min(honey, STORE[0]) = 1.0` kg (a full hive's swarm carries 4 to 5); `take` asks only `h.honey < 1.0`, never the stage or `h.bivouac`, though old wax at `STAGE_0` gives nothing (77). A new hive with no comb yet gives the same.
**Fix:** in `take`, return null for `h.comb == 0`. A player can then take nothing until the first comb is built.

## Checked and sound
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

## Read in full
`bee/` Hive, HiveBook, HiveDefence, HiveSlots, HiveBees, HiveSwarming, HiveLife, HiveHomes, FlowerSurvey, HiveHarvest, HiveSmoke; `block/hive/` HiveBlock, CavityHiveBlock, HangingHiveBlock, HiveModels, HiveStage, HiveWall; `registry/HiveBlocks`; `worldgen/WildHives`. Also `animal/BeeSwarm` and `block/hole/TreeHoleBlock`, and the parts of `AngryBeeSwarm`, `TreeHoles`, `TreePlacer`, `Forest` and `SavannaEvents` they lean on.
