# Round 20, reader 7: the honey bees and their hives

Read (all by reading, nothing run): `S/bee/` whole; the eight bee files in `S/animal/`; `S/block/hive`, `S/block/hole`; `HiveBlocks`, `TreeHoleBlocks`; `S/worldgen/WildHives`; the parts of the tree code that take wood away; `S/client/bee` (see "Not reached"); round 15's digest. S = `savanna/src/main/java/com/antcolonies/savanna`.

### 1 (B, proven): take away what a hanging comb hangs from and the whole colony is gone in silence: no angry bees, no swarm, no wax
**In play:** you chop the log or limb over a hanging hive (or a piston or a blast takes it, or its tree falls). The comb pops, its bees fly up and are gone, and the colony is dead. Hitting the comb itself brings out up to 120 angry bees, so chopping one block higher is the safe way to be rid of any hanging hive. When a tree falls, a hive in its trunk sends its bees off as a swarm to a new home; one hanging from its bough simply dies.
**Where:** `S/block/hive/HiveBlock.java:96-111`, `:123-129`, `:165-181`; `S/bee/HiveBook.java:120-124`; `S/bee/HiveDefence.java:374-405`; `S/worldgen/TreePlacer.java:1270-1273`; `S/tree/TreeFall.java:300-315`
**Proof:** 1. The wood goes; the game tells the block under it, and `updateShape` (`HiveBlock:106`) answers "air", as nothing holds the comb. 2. The game then destroys the comb with no player in it (`Block.updateOrDestroy`), so `onDestroyedByPlayer`, the only place that drops wax, is not run, and the block has no loot table. 3. `onRemove` calls `HiveBook.removed`, which only drops the page: no swarm, no anger. 4. `HiveDefence.onHit` and `onBreak` look only at the block hit or broken: a log is no hive, so nothing is provoked. 5. In a falling tree the wood is set to air with neighbours told, so the same happens; `housedIn` knows only hollows and tree holes, so `HiveSwarming.felled` is never asked for a hanging comb. It happens every time.
**Tried to refute:** the plan says "take the wood away and the comb falls (it breaks; no drops yet, stage 5 brings honey and wax)", so the comb going is meant; but stage 5 gave wax only to a comb broken by hand, and nothing in the plan says the colony should die unseen. The blast event does anger hives near it, but a blast that takes only the log leaves the angry swarm without a home. Smoke, tempers and `HiveBook.work` do not come into it: the page is already gone. Round 15 mentions this chop only as the way to its finding R15-4, not as a fault.
**Fix:** when the upper block goes because its support went, let the colony leave as a felled hollow's does (`HiveSwarming.go` with `Why.FELLED`), and drop the comb's wax; if the wood was chopped by a player, provoke the hive at that player first. It changes play: chopping above a hive is no longer free.

### 2 (C, proven): a hive robbed six times without smoke sends its bees out twice, and the angry ones then go home into a dead comb
**In play:** hold the shears on a ripe hive for six or seven cuts, no fire under it. Its angry cloud pours out at you. Within two seconds (between 9:00 and 15:00, dry), while they chase you, the whole colony pours off the same comb a second time as a calm swarm, more bees than there were, and flies off; the comb turns old and empty. When you get away, the angry cloud flies back, settles on the empty comb and vanishes into it.
**Where:** `S/bee/HiveHarvest.java` (`take`: `h.robbed++`), `S/bee/HiveLife.java` (`due`: `robbed >= ROBBED`), `S/bee/HiveBook.java:378-399`, `S/bee/HiveSwarming.java:151-196`, `S/animal/AngryBeeSwarm.java` (`tick`, HOME and LAND), `S/client/bee/SwarmRenderer.java:176-180`
**Proof:** 1. Each cut takes 1 kg and adds one to the robbed count; a mature hive starts half full (7.5 kg), so six quick cuts work (seven, if its turn falls between them: the count falls a hair each turn), and the first one angers it. 2. On its next turn (at most 40 ticks) `due` answers "leave". `liveFor` asks only for a watcher and flying weather, never whether the hive is angry, and calls `go`. 3. `go` draws every slot of a hanging comb (`HiveSlots.all`), also those whose bees are already in the angry cloud. 4. `leaveEmpty` drops the page and leaves the block as an old comb. 5. The angry cloud asks only "is there a hive block at home", and an old comb is one, so it lands there; `HiveDefence.home` finds no page.
**Tried to refute:** `HiveDefence.holdsWall` keeps the wall during anger, but only in `show`, not in `go`. The hour matters: at other hours the leaving waits, usually until the anger is over. The bees in the hive book are right; only what is seen is wrong. The same path is open to a swarm or a fire during anger, much more rarely.
**Fix:** in `liveFor`, a hive that is angry (`HiveDefence.holdsWall`) and watched waits with its swarm or its leaving until its bees are home (it does so already for bad weather). It leaves a minute later; nothing else changes.

### 3 (C, proven): a hollow hive is wood, but an axe cuts it no faster than a bare hand
**In play:** breaking into a hollow hive, and breaking it away once open, takes 3 seconds each with any tool, a diamond axe too, while the trunk round it and an empty tree hole go quickly.
**Where:** `savanna/src/main/resources/data/minecraft/tags/block/mineable/axe.json` (has `antcolonies:tree_hole`, not `antcolonies:cavity_beehive_acacia` or `antcolonies:cavity_beehive_baobab`); `S/registry/HiveBlocks.java` (strength 2, sound of wood)
**Proof:** Minecraft's axe is fast only on blocks in that tag (`Tool.getMiningSpeed`, `AxeItem` with `MINEABLE_WITH_AXE`), else speed 1. No file under either mod's `data` names the hives, and no code adds them.
**Tried to refute:** looked for the names in all data of both mods and for code adding to the tag: only a test of the acacias. The hanging comb is so soft (0.3) that it does not matter there.
**Fix:** add the two hollows to the axe tag. Breaking in gets quicker with an axe; unsmoked, the bees still come at the first hit.

### 4 (C, proven): a lead or a name tag used on a honey bee or the queen is lost
**In play:** right-click one of the real bees (or the queen in an opened hollow) with a lead or a named name tag. It takes it. A little later the bee goes into its hive, or you walk away, and the item is gone for good.
**Where:** `S/animal/HoneyBeeEntity.java` and `S/animal/HoneyBeeQueenEntity.java` (neither says it cannot be led or named); `S/bee/HiveBees.java` (`send`, `queens`: `discard`)
**Proof:** 1. Vanilla's `Mob.canBeLeashed` says yes to everything that is not an enemy, and `Entity.interact` then takes the lead; `NameTagItem` takes the tag on any living thing but a player. 2. The bees are never saved and end with `discard()`. 3. `discard` only removes the creature: the lead is dropped only by `Leashable.tickLeash`, which a removed creature no longer runs.
**Tried to refute:** a bee that flies more than 10 blocks from the holder does drop the lead, so a forager on a long trip gives it back; one that stays near does not, nor does the queen. The fly cloud already answers "no" to leads (`FlyCloudEntity.java:453`), so the bees look forgotten, not meant.
**Fix:** both bees answer no to a lead and pass a name tag by. No change to play otherwise.

### 5 (C, likely): changing the language or a resource pack beside a hive can, rarely, crash the game
**In play:** stand within 16 blocks of a hive (or near a flying swarm), change the language or a resource pack, or press F3+T. Nearly always fine; now and then the game stops with a crash report.
**Where:** `S/client/bee/BeeFaces.java` (`clear`, `ready`, `rest`), `S/client/bee/SwarmRenderer.java:66-86`, `S/client/bee/WallCrawlers.java:137,147,251`, `S/client/bee/BeeBatch.java` (`end`), `S/client/bee/BeeWall.java:43-46`
**Proof:** 1. `clear()` sets the resting pose to nothing in `ModifyBakingResult`. Vanilla's `ModelManager.reload` runs that step on a background thread (`loadModels` on `backgroundExecutor`). 2. The world goes on being drawn meanwhile (`GameRenderer.java:1028`). 3. A frame asks `ready()` once at its start, then takes `BeeFaces.rest()` for each bee, unguarded. If the clearing falls between, it gets nothing, `BeeBatch.add` keeps it, and `end` reads `faces.body` of nothing: a crash. `BeeWall.quads` has the same gap on the threads that draw land.
**Tried to refute:** `ready` and `clear` are each locked, but the lock is let go between `ready()` and `rest()`. The next frame makes the pose again, so only the one frame under way is at risk: a small share of a frame, once a reload. Not seen happening, hence "likely". R15-9 is about the same place but another fault (a wrong pose kept); one fix can serve both.
**Fix:** do not empty the poses in the background step: keep the old ones and swap in new ones on the drawing thread once GeckoLib holds another model. Looks and play unchanged.

## Sound
Read and found right (by reading only):
- **Round 15's fixes** R15-1 to R15-6 are whole in the code: the clock set back, hives laid as the game closes, the swarm's bees no longer discarded in the closing walk, the warning called off when its hive goes, a look over half-loaded land, a swarm in the air on save and quit. What R15-6 leaves (a swarm frozen in hidden land) is already written there.
- **Block, page and list of old combs** go together for a player's break, `/setblock`, pistons (a hanging comb breaks, hollows do not move), blasts and either half gone. Hives drop no block, so silk touch cannot move one.
- **A tree growing or dying** does not shake a hanging comb off: a limb living or dead is the same block, only its cubes change. Hollows and holes go with their tree and the hollow's bees leave.
- **Days away** are lived in bounded steps; a due swarm waits for its hours when watched; a cluster sets off in the morning.
- **Swarms:** a home taken on the way gives a new home or a lost swarm, never two pages for one comb. The mark "landing" is not saved, so a wall cannot stay thin for good.
- **Anger:** target dead, gone, in another dimension, under water or over 50 blocks off all end the chase. Two players: the first stays the target; the cap of 10 bees counts for each player. Tempers are not saved, so a hive is calm after a load.
- **Harvest and smoke:** cuts come out of the store, creative gives no wax, a closed hollow opens first, smoke stops every kind of anger.
- **Looks:** every stage, facing, half and opening of the three hives has a line in its state file and a model that exists; items and names are there. The slot places are worked out in double numbers, so they hold far from the world's middle.

Looked at and dropped: a swarm may choose an old comb with a lasting fire beside it and leave again at once (rare, sorts itself out); flowers that cannot be reached make a hive send a bee a second that stays in (cost not measured).

## Not reached
- Nothing was run: no build, test or game. Costs were not measured.
- `docs/plans/east-african-honey-bees.md` was not read; `honey-bees-game.md` and `tree-holes.md` only in the parts on the questions above.
- Round 15's two readers' files were only searched; its digest was read whole.
- The slot files' numbers and the models' shapes were not checked, only that the files exist and are read rightly.
- The honey badger's and the hawk moth's raids on hives were read only where they touch the hive book.
