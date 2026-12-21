Read: the honey bees as living mobs and swarms, and how they are drawn (19 files, listed at the end), with the hive code (S/bee) as far as the findings needed. S = `savanna/src/main/java/com/antcolonies/savanna`; vanilla = the unpacked `minecraft/` source.

### 1 (A, proven by reading, plus a small stand-alone check of the list step; not seen in the game): a calm swarm in the air when its land goes out of memory can crash the world, or break "Save and Quit"
**In play:** a swarm flies (about 15 s of whirling, then up to 40 s of flight), and the player quits, changes dimension or flies off far enough that the land unloads. The game crashes with "Exception ticking world". On quitting, the server's stop breaks off before its last save.
**Where:** `S/animal/BeeSwarm.java:349-359` (the loop at 356-358), swarmers made at 244-250.
**Proof:**
- The chunk goes hidden: vanilla `PersistentEntitySectionManager.updateChunkStatus` walks the section's live entity list and calls `stopTracking` on each; `ServerLevel.java:1819` then calls `onRemovedFromLevel()` with no removal reason set.
- `BeeSwarm.java:356` discards its three real bees whatever the reason. `Callback.onRemove` takes them out of the same section's list while it is being walked (they circle 1 to 2.4 blocks from the swarm, so usually the same section).
- Run alone with the same list and Guava iterator: order "b S b b", "b b b S" and "S b b b X" throw ConcurrentModificationException; "S b b b" alone does not. So not every time, but whenever a bee crossed into the section first or another mob came in after.
- Nothing catches it: `DistanceManager.runAllUpdates` > `ServerChunkCache.tick` > `ServerLevel.tick:382` > `MinecraftServer.java:1053`. On quitting it happens in the loop at `MinecraftServer.java:614-623`, before `saveAllChunks` (625) and `storageSource.close` (642). The pause menu's own save limits the loss; closing the window or a dedicated server loses all since the last autosave. The world may also stay locked until the game is restarted (likely, not checked).
- The one test (`HiveSwarmTests.java:404`) calls `remove(UNLOADED_TO_CHUNK)` by hand, which the game never does to this entity (finding 2).
**Fix:** delete the loop at 356-358. `BeeSwarmer.tick` (line 40) already discards a bee whose swarm is removed; for bees left in hidden land, let the swarm make new ones or discard them on a later tick. No change to play.

### 2 (B, proven): a swarm in the air is lost on save and quit; its "settles by the sums" never runs
**In play:** quit while a swarm flies and its bees are gone for good: 55 in 100 of the hive's bees for a swarm, the whole colony for a leaving hive or a cluster setting off. A swarm that flies out of the land that ticks also hangs still in the air until someone comes near.
**Where:** `S/animal/BeeSwarm.java:349-355` and `372` (`shouldBeSaved` false).
**Proof:**
- The settling needs a removal reason that is set and does not destroy (line 351), so only an unload.
- Vanilla unloads only entities that are to be saved: `storeChunkSections` filters by `shouldBeSaved` before it hands them to `unloadEntity`. This swarm is never in that list, so it never gets `UNLOADED_TO_CHUNK`. When its land hides, `onRemovedFromLevel` comes with a null reason and line 351 skips.
- The hive's page was already cut or forgotten at the start (`HiveSwarming.java:162-177`), and nothing saves the swarm. No other place settles it (`settleBySums` has this one caller).
- Even with the reason fixed it would come too late on quitting: `ServerLevel.save` writes the hive book (817) before the entities (824), and by then the home's land is out of memory (`landReady`, `HiveSwarming.java:206`).
**Fix:** keep the swarms in the air (bees, honey, from, home) in the saved hive book from `BeeSwarm.pour` until they land or scatter, and settle those left over once their home's land is ready after a load. Plays as the class comment already promises.

### 3 (B, proven): break the wood over a comb during its warning and 20 bees follow you with no end
**In play:** you come near a hanging hive, its guards buzz round your head, and you chop the log it hangs from. The hive falls away, but the guards stay round your head, faster than you can sprint and through walls, buzzing. They end only when you die, change dimension, log out or leave them in land that no longer ticks.
**Where:** `S/animal/AngryBeeSwarm.java:348-354`, `S/bee/HiveDefence.java:278-296` and `319-337`.
**Proof:**
- Breaking the log is no break of a hive, so `onBreak` (384) does not erupt it. `HiveBlock.updateShape` turns the comb to air, `onRemove` calls `HiveBook.removed`, and its page is gone.
- The warning is ended only inside the loop over `HiveBook.all()` (296), which no longer holds this hive. The loop at 278 drops a WARNING only when its swarm is already removed.
- The swarm's WARN state has no limit of its own: no time, no distance, no look at its hive (`hive`, line 346, is used only in HOME). It follows at 0.3 blocks a tick; a sprint is about 0.28.
- The same follows when a fire or hunger empties the hive in the 5 s of a warning (`HiveBook.leaveEmpty`).
**Fix:** in the loop at 278, a WARNING whose hive has no page in the book calls `t.swarm.calm()`. Its guards then fly to where the comb was and are gone.

### 4 (C, proven): an angry swarm that has used up its bees chases on, unseen and silent
**In play:** mostly a creative player (never hurt) who stays within 50 blocks: after 4 to 5 minutes the cloud is empty, yet the hive stays "angry", its wall thin and no bees out, until the player goes past 50 blocks or under water.
**Where:** `S/animal/AngryBeeSwarm.java:404-437`.
**Proof:** each stinger takes one bee out of the cloud (`HiveBees.java:225-228`, `takeOne`) and dies after its sting. At 0 bees no more come out (`HiveBees.java:222`), `nextStinger` gives null and line 433 tries again every 5 ticks. `chase` never looks at `bees()`. `SwarmRenderer.java:165` draws nothing and `SwarmBuzzSound.java:53` is at volume 0.
**Fix:** in `chase`, with `bees() == 0` and no stinger out, go HOME. An angry hive then calms after its last sting.

### 5 (C, likely): after the game's resources load again, every wall and swarm bee can be frozen in an odd pose
**In play:** change a resource pack or the language, or press F3+T, in a world where a real bee was drawn before: the still bees on hives keep the wing and leg pose that bee last had, until the next reload.
**Where:** `S/client/bee/BeeFaces.java:336-360`.
**Proof:** `clear()` runs in `ModifyBakingResult`, in the preparing part of the reload. GeckoLib swaps in its new models only in the applying part, later (from knowledge of GeckoLib, its source was not at hand). The world is still drawn meanwhile (`GameRenderer.java:1028`), so `SwarmRenderer.java:66` calls `ready()` each frame and makes `rest` from the OLD model, whose bones still stand as the last real bee was posed. `rest` is then non-null and is never made again.
**Fix:** remember which `BakedGeoModel` the poses were made from and make them again when `GeckoLibCache` holds another. Looks only.

### 6 (C, proven path, cost not measured): a swarm flying to a far home reads its home's block while that land may be out of memory
**In play:** walk away from a swarm that flies the other way and there may be one short hitch.
**Where:** `S/animal/BeeSwarm.java:293`, `S/bee/HiveSwarming.java:129-136`.
**Proof:** `fly` calls `landingPoint` every tick, which does `level.getBlockState(goal)` with no `landReady` check. A home is up to 120 blocks off (`HiveHomes.HOME_FAR`) and was ready only when it was chosen. The swarm still ticks within the player's simulation distance while its goal lies up to 120 blocks beyond. The read then loads the chunk on the server thread; asked again every tick, it stays loaded, so one hitch, not many.
**Fix:** work the landing point out once when the goal is set, and read it again only within `DESCENT` blocks and with `landReady`. No change to play.

### 7 (C, proven, cost not measured): a swarm's slots are read out of the JSON file again every frame
**In play:** a little frame time lost for each swarm in view.
**Where:** `S/client/bee/SwarmRenderer.java:176-180`, `S/bee/HiveSlots.java:244-256`, `290-303`.
**Proof:** `HiveSlots.launchers` and `all` go through `read(JsonArray)`, which makes new arrays and turns up to 265 slots of 7 numbers from text for each swarm, each frame. `WallCrawlers` keeps its walls in a map; this path keeps nothing.
**Fix:** keep the read slots by stage in `HiveSlots` (never changed by callers: `half` clones). No change to looks.

## Checked and sound
- The real bees, the queen and the angry swarm: never saved; a bee more than 48 blocks from every player is discarded, also when its world has no players. Counts are capped (10 a player, 4 stingers, 3 swarmers, 1 queen a hive).
- An angry swarm whose target dies, logs out, changes dimension or turns spectator goes home. A respawned player is not chased again. A hive broken by hand while its swarm is out: the swarm rises and is gone. A stinger whose swarm is gone is discarded.
- An angry swarm in land that goes hidden stays in memory and goes on when the land is back; it discards nothing in `onRemovedFromLevel`, so finding 1 is the calm swarm's only.
- Spectators are never targets. Creative players are chased but not hurt (meant so).
- A swarm landing at the moment of a quit: its hive already has its page, and `landing` is not saved.
- `HiveBees` and `HiveDefence` static maps are cleared when the server stops. The buzz stops with its entity.
- Drawing: a missing hive, a missing ridden creature and 0 bees are handled. The batch closes both its buffers each frame and lets go of its poses. Wall and crawler caches are bounded.
- `HoverFlight`: the search is bounded (4000 cells), a flight has a time limit, and unloaded land counts as a wall.
- `WallCrawlers` keeps the last client world until the next one is drawn: one world at most, not growing.

## Read in full
S/animal: HoneyBeeEntity, HoneyBeeQueenEntity, AngryBeeSwarm, BeeSwarm, BeeDefender, BeeSwarmer, SwarmCloud, HoverFlight. S/client/bee: BeeBatch, BeeFaces, BeeWall, HiveWallModel, SwarmRenderer, WallCrawlers. S/client: HoneyBeeModel, HoneyBeeRenderer, HoneyBeeQueenRenderer, SwarmBuzzSound. Also, as far as needed: S/bee HiveBees, HiveDefence, HiveSwarming, HiveHomes, HiveBook, HiveSlots, HiveSmoke; part of S/block/hive/HiveBlock.
