# Reader 13: what the owner's own play logs say

**Read whole (by script, counted and grouped):** the 25 newest numbered play logs, `2026-12-07-1` to `2026-12-18-2`, and
`latest.log` (2026-12-19 17:11 to 17:12): 26 sessions. The 35 before them only for "since when". The six crash reports.
The `debug` logs were not read.
**Code read in part** (only what the log lines point at): `DrylandsWeather`, `InsectStock`, `GroundTop`, `LandReady`,
`EagleMind.searchForLoad`, `WarthogGoals` (bank, soft mud, shade), `CicadaEntity.inColumn`, `CrocodileEntity` (sand banks),
`ImpalaGoals` (drinking, shade), `LionGoals` (standing places), `RockPythonMind` (its day), `HoverFlight`,
`DeathsHeadHawkMothEntity` (to a hole), `TreePlacer.place`, `AcaciaTrunkBlock`, `FlatsPlant`, `FlatsPlantBlock`, `AnimalLives`,
`LifeNumbers`, `AnimalLife`, `Turf`, `FungusCombBlock`, `FungusGarden`, `SteadyController`; from Minecraft: `LevelChunk`,
`ProtoChunk`, `WorldGenRegion`, `ChunkMap`, `ChunkHolder`, `GoalUtils`, `LandRandomPos`, `SynchedEntityData`, `ChunkAccess`.

**The dates that matter.** The last long play log is 2026-12-18 19:15. The big fix of the freezes (`b4c37c041`, BUGS 681) was
made that evening at 20:39, and the thorn tree warnings were fixed on 2026-12-21 (`82a73fbd8`). `latest.log` is under a
minute long. So **no long play log of today's game exists yet**: "fixed" below means read in the code, not seen in play.

## The table

| Line in the log | Seen, in how many of the 26 | First, last | Today |
|---|---|---|---|
| Block entity "but failed", thorn tree trunks | about 204,000 in 21 | 12-09, 12-19 | fixed 12-21 (entry 2) |
| The same for plain air | 1,965 in 12 | 11-15, 12-13 | harmless (entry 2) |
| Slow server moments `[spike]`, `[stall]` | 1,233 in 25 | 11-18, 12-19 | mostly fixed (entries 1, 3, 4) |
| Slow frames `[frame]`, `[freeze]` | 116 in 25 | whole time | 100 of them in the first 10 s of a world (entry 5) |
| "Custom Instruction Keyframe", no handler | about 2,100 in 24 | 11-30, 12-19 | still so, harmless (entry 6) |
| "missing model for variant" | 864 in 6 (144 a start) | 12-16, 12-19 | still so, harmless (entry 7) |
| "defineId called for" | one a kind of animal at each start | 11-19, 12-19 | still so, harmless (entry 8) |
| "No animal life file for savanna_locust" | 23 in 22 | 12-09, 12-19 | still so, harmless (entry 9) |
| "Unprimed heightmap" | 289 in 1 | 12-13 | a test command's (entry 10) |
| "Maximum sound pool size" | 123 in 1 | 12-13 | the same moment (entry 10) |
| "Exception generating new chunk" | 2 in 2 | 12-13 | fixed 12-13 (entry 11) |
| Crash reports | 6 in all | 10-10, 12-10 | all gone (entry 11) |

# The one finding

### 1 (C, proven): four animals' looks, and the tumbleweeds, can still stop the game for a quarter of a second to 1.6 seconds at the edge of new land
**In play:** the player flies or rides over land never seen before. Every animal and block stands still for a moment, then
goes on. In the 26 logs these five places did it 12 times, 5.8 seconds in all, the longest 1.6 s: about one hiccup in
every second session.
**Where** (all in `savanna/src/main/java/com/antcolonies/savanna`):
- `animal/ImpalaGoals.java:981-982`, an impala picking its place at the water: 5 times, 250 to 649 ms
- `animal/RockPythonMind.java:530-533`, a python picking where to go: 1,628 ms and, very likely, 260 ms (that log's stack is
  cut off before the animal's name)
- `weather/DrylandsWeather.java:226`, a tumbleweed put down: 309 and 337 ms
- `animal/CrocodileEntity.java:1458-1460` with `2018-2025`, a crocodile looking for a sand bank: 113 and 596 ms
- `animal/ImpalaGoals.java:1221-1231`, an impala looking for shade: 223 ms

**Proof:** the evening fix of 2026-12-18 made the game ask "is this land made yet" (`LandReady`) before reading a column.
These five ask it for the spot itself and then read the blocks **beside** it, which may lie in the next chunk, not made yet;
the server then waits for that chunk.
- Impala, water: `Grazing.bankStand` checks its own column (`Grazing.java:193`), then line 982 reads the water one block to
  the side, unchecked. The logs' stacks name this very read (`getFluidState` straight from `alongShore`), and `git` shows
  these lines are the same as when they were logged.
- Impala, shade: line 1226 reads the height of 49 columns up to 3 blocks round a checked one.
- Crocodile: line 1443 checks the spot, `waterBeside` then reads 3 blocks round it.
- Tumbleweed: `top` checks the spot (line 232), `noCollision` then looks at every block its body touches.
- Python: Minecraft's own `LandRandomPos` looks at a spot up to 32 blocks off and the blocks beside it
  (`GoalUtils.hasMalus`), with no check at all.

An animal only moves once the land within 2 chunks of it is made (`ChunkMap.prepareEntityTickingChunk:385`), so only looks
that reach past 32 blocks can meet this: the impala's water (64 and 8 more), its shade (32 and more), the crocodile's bank
(64), the python's walk (32 and the block beside). The tumbleweeds are put up to 72 blocks from the player.
**Tried to refute:** the build check `LandReadyTest` only catches the wrong question, not a missing one. The lion had this
same fault and was given the right check for its whole body (`LionGoals.java:717-722`); nobody did it for these five. The
elephant's look for water (72 blocks) checks every column it reads: sound.
**Fix:** ask `LandReady.box` / `LandReady.round` for the few blocks read, as the lion does; for the python, look at most
24 blocks off instead of 32. The only change in play: a python's walks out are a little shorter.

# The other lines, one entry each (none is a new bug)

### 2: "Tried to load a block entity for block ... but failed" on thorn tree trunks. Fixed 2026-12-21, nothing was lost
- **What asks:** while new land is made, Minecraft notes "this block may keep something" for every trunk block
  (`WorldGenRegion.java:285-302`). As the chunk wakes, it asks the block, and an uncut trunk rightly answers "nothing"
  (`AcaciaTrunkBlock.newBlockEntity:105`). One warning a block, never twice for one block in a session.
- **The rings are safe:** only a cut trunk keeps rings, and it does get its block entity.
- **Cost:** at worst 484 lines in one second, 40,070 in a session: small, and a log nobody could read. The save carried a
  small note a trunk only for chunks that were made but never woken (the rim of the seen land).
- **Today:** `TreePlacer.noNote:1093` takes the note away as the trunk is laid, both where a trunk is laid and where it is
  carried down to the ground. Right and whole for new land. An old world will still write each rim chunk's warnings once.
- **"DUMMY block entity ... air":** the same note on a thorn tree's limb block that was taken away between the chunk being
  made and waking. Minecraft throws the note away (`LevelChunk:555-559`). What took the limbs away I did not find; last seen
  2026-12-13. Nothing is lost by it.

### 3: The slow server moments that waited for land. The mod's share is fixed but for finding 1
344 of the 1,233 slow moments, and 148 of their 234 seconds, were the server waiting for a chunk being made:

| Who asked | Times | Longest | Today |
|---|---|---|---|
| Minecraft's vault block (trial chambers) | 112 | 1.2 s | Minecraft's own, BUGS 183, open |
| The eagle looking for a stick for its nest | 99 | 1.1 s | fixed (`EagleMind.java`, `LandReady` before the read) |
| Tumbleweeds, dust devils | 25 | **6.9 s** | fixed (`DrylandsWeather.java:232`), but for finding 1 |
| Warthog and grazers: water, mud, grass | 52 | 1.3 s | fixed (`WarthogGoals`, `Grazing.java:156, 193`) |
| Minecraft's trial spawner | 31 | 0.8 s | Minecraft's own, the same fault as BUGS 183 |
| Lion choosing where to lie | 6 | 0.9 s | fixed (`LionGoals.java:717`) |
| Cicadas put on trees | 1 | 2.9 s | fixed (`CicadaEntity.java:356`) |
| Impala, crocodile, python | 10 or so | 1.6 s | half: finding 1 |

**Worth knowing:** with the mod's own waits gone, the vault and the trial spawner are now the largest cause left, 143 stops
and 56 seconds, in 24 of the 26 sessions. BUGS 183 speaks of rare freezes of 8 to 13 s; the logs show many short ones.

### 4: The slow server moments that were real work
- **Termite mounds put into new land** (`NewLandMounds`): 355 times, 35.6 s in all, mostly 70 to 135 ms, the longest 501 ms;
  the longest ones come within seconds of a world opening. The largest group left that is the mod's own. **For Astra:** yes.
- **Trees growing in or catching up** (`Forest`): 83 times, 7.4 s, longest 146 ms. Small.
- **The death's-head moth looking for a way to a tree hole:** 66 times, 6.8 s, longest 237 ms. The search was made about five
  times cheaper on 2026-12-21 (R16-4, `4e459d1eb`). One look still tries several holes, each with its own search, so look at
  this line again in the next play log.
- **The first animal of a kind reading its clips file** (`Clips.read`): 26 times, longest 134 ms, once a kind a session.
- **The python's route search** (`RockPythonEntity.goTo`): 12 times, 73 to 146 ms. Small.
- The rest is colony work under 200 ms, Minecraft sending chunks, saving, and Java loading code for the first time.
- Java clearing memory is not a cause: 0 ms in all the big ones.

### 5: The slow frames. Not a fault of the mod
100 of the 116 come in the first 10 seconds of a world: Java and the graphics card load everything for the first time
(up to 0.8 s each). Of the 16 later ones, 9 are the creative menu opened for the first time (0.11 to 0.15 s). None of the
16 names an animal or a plant being drawn.

### 6: "Custom Instruction Keyframe found for ..." No sound or effect is missing
The notes inside the clips are for the tools and for the game's own reading ("step", "path", "arc", "stage", "made against").
The buffalo, the impala and the lion have only such notes. The badger has two "hit" notes: one marks the moment
its bite lands, and the server does that bite with its sound itself (`HoneyBadgerEntity.java:385-404`); the other is in the
clip `hive_raid_swipe`, which the game does not play at all. The python's lines stopped on
2026-12-09, when it was given an empty handler. **The spotted hyena will now write them too** (its clips carry "laugh",
"growl", "bite", "hit", "crunch"), and there also nothing is missing: its sounds are played by the server
(`SpottedHyenaEntity.java:619-622`). To quieten all at once: one empty handler in `SteadyController`'s constructor (an
animal's own handler set later still wins). No change in play.

### 7: 144 block states without a model. The game can never place one
The five plants (carrion starfish, alkali samphire, balloon milkweed, savanna aloe, sansevieria) have a shape number, and the
missing ones are all a sprout or a young plant with a shape above 0. Every way to get one was followed:
- **a seed planted:** always the default, shape 0 (`FlatsPlantBlock.getStateForPlacement:134`)
- **the block from the creative list:** a grown plant (`grownAt`)
- **growing:** a sprout keeps shape 0 as it turns young, and gets its shape only as it grows up (`moveOn`)
- **picking a samphire:** back to young from the default, shape 0
- **new land:** young ones are made from the sprout, shape 0 (`FlatsFloraFeature:107, 176`, `SteppeFloraFeature:151, 154`)
- **bone meal:** does nothing to them; **middle click:** gives the seed item, not a block state

Only `/setblock` or the debug stick can make one. Log noise.

### 8: "defineId called for: class ..." Harmless
NeoForge warns when a class's synced number is asked for from another class's code. Here each animal asks for its own class,
through the shared helper `AnimalLife.dataFor`, as its class is first loaded; all 23 places name their own class, and no
other class adds a number to an animal that is not its own. The numbers come out the same on client and server.

### 9: "No animal life file for antcolonies:savanna_locust". No difference a player could name
The locust came on 2026-12-08 without its life file. The defaults give it two sexes, no breeding, and a size of 0.85 to 1.15
where the other insects have 0.9 to 1.1 (`LifeNumbers.java:55`, `sun_beetle.json`). It is the only animal that uses the kit
and has no file. Fix: add the file, a copy of the sun beetle's.

### 10: "Unprimed heightmap" and "Maximum sound pool size reached". A test command's
Both fall in the one second (2026-12-13 05:50:34 to 05:50:35) in which a test command laid dry ground over 289 chunks: one
line a chunk. Never seen in ordinary play. The height warning is only written in a development start.

### 11: The crashes. Every cause is gone from today's code
- **10-10, ants, "Index -1":** the route follower has been written anew; that line no longer exists.
- **10-13, termite, spire is no doorway:** the follower now keeps the doorway itself instead of assuming the block is one.
- **10-15 `TestFilter` and 12-10 `DragonflyEntity$Why` "class not found":** not bugs. The mod was built again in the folder the
  game was running from, and the game then asked for a class file that was gone. Both classes exist. Rule 9 forbids this now.
- **10-24 and 11-04, fungus comb that is air:** both places check that the comb is still there
  (`FungusGarden.java:206`, `FungusCombBlock.java:88`; BUGS 71 and 95).
- **12-13, twice, no crash report but the world stopped: "Requested chunk unavailable during world generation"**, beside a pan
  and beside an oxbow: `Turf.of` asked for a land's name up to 2 blocks off. Fixed the same day (BUGS 656); `Turf.java:69` now
  reads the spot's own chunk, and both callers go through it.

### 12: Small lines
- "Missing textures in model silver_hollow_log" (one log, 12-14): gone from every later log.
- "Unused frames in sprite prey_pile_legs": two painted frames are never shown. Harmless.
- "Unable to play empty soundEvent" (cod, salmon, tropical fish), "Missing sound" (goat horn): Minecraft's own sounds.
- `[rule]` lines (raider stuck, nothing to go for, ant in a block; 4 in the 26 logs): the ants' own watch, not my subject.
- The rest is Sodium, Iris and its shader pack, TerraBlender and NeoForge at the start.

## Sound
- `LandReady` itself (`getChunkNow`, never waits), and its use in the eagle's look for sticks, the cicadas, the tumbleweeds'
  and dust devils' own column, the warthog's water, mud and shade, `Grazing`'s stands, the lion's whole body, the elephant's
  look for water.
- The trunk warnings' fix, the five plants' states, the synced numbers, the clip notes.
- No line in the 26 sessions shows a list that only grows, a failed save or a failed load.

## Not reached
- The `debug` logs, and the logs before 2026-11-18 except through the crash reports.
- What took the thorn tree limbs away before a chunk woke (entry 2).
- Whether other new-land features ask for a land's name too near the edge of what they may read (the cause in entry 11): only
  `Turf.of` was checked; that is the land readers' subject.
- How today's game really runs: it needs one new log of 10 minutes of flying over new land.
