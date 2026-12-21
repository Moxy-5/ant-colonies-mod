# Round 17: the making of new land (reading round, 2026-12-21)

**What was read:** the rocky steppe with its rivers, lakes and big caves; the kopjes, grottos, springs, caverns and
boulders; the drylands (deadwood flats, salt pans, dead forest, thornveld), the tumbleweeds, and the ground's own blocks.

**No grade A finding:** nothing that hangs the world builder, reaches into unloaded land or cuts a river or lake at a
chunk's edge. What was found is mostly how a few places come out.

**How it was read.** Opus readers side by side, each with its own files, read-only, every line; the brief they shared asked
for crashes, freezes, unloaded land, things lost on save, numbers that run away, animals stuck or unable to breed, server
code touching the screen's classes, and cost per tick. Vanilla facts were read in the NeoForge 21.1.256 sources. **The lead
(Claude) checked every grade A finding against the code itself; B and C findings stand as the readers traced them** (each
walked line by line where it says proven; nothing was run unless it says so).

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. Grades: **A** breaks
play, **B** looks or plays wrong, **C** small or rare.

8 findings: 0 A, 3 B, 5 C. The readers' own files: `round-17-readers/`.

## Grade B

### R17-1 (B, proven): A fig's cave roots stand as a bare pole in the open air, up to 17 blocks high, before a grotto's mouth

**Status (2026-12-21): fixed (d0d0aee81; a check in `GrottoTest`): a root hangs only from rock.**

**In play (2026-12-21):** B. at some grotto kopjes a straight column of pale root blocks rises from the mouth's floor through the fig's crown and out over its top, hanging from nothing. It is climbable, and drops to pieces when touched.

**Where:** `S/worldgen/kopje/KopjeThings.java:79`, `:85-89`, `:127-134`

**Proof:** the grotto's floor takes in its mouth columns and others with no rock over them (`Grotto.java:241-273`; `:276-284` only asks that 20 are roofed). `roof()` gives `k.tall` where a column has no rock at all, and the only guard is `roof(k, x, z) > 1`, so the column gets a root from `tall - 1` down to 0 or 1. A fig is drawn to just this place: a ledge over the grotto gets +30 and needs a drop beside it (`KopjeTrees.java:125-139`), and any floor column within 2 of its trunk counts.
It is in the unit test's own last output: `savanna/build/grotto_castle_kopje_11_outside.json` (castle, number 11, turn 0) has roots at x -5, z -7 from y 1 to y 17, and no rock box in that column over the floor (only fig leaves at 8 to 11). One of the 5 rooted grottos written out there has it. No test looks at what a root hangs from.

**Fix:** `roof(k, x, z) < k.tall` in the same condition. Only takes away the poles (another roofed column may get the root instead).

### R17-2 (B, proven for the rule, how often is my estimate): A cavern is set at the lowest ground round it and the land is never let down to it, so its rim lies buried and its way out ends at a wall

**Status (2026-12-21): fixed (a269ed2f8; `aKopjeCavernStandsWholeWithSkylightRimstonePoolsAndSaltGallery` now stands on a slope): the land round the way in and the sinkholes comes down to their rim a block at a time, in new land only.**

**Call made (2026-12-21):** "fix the medium bugs", said the user of these findings: the ground is let down, as on the approved page.

**In play (2026-12-21):** B. on the steppe's slope a sinkhole is a plain hole in the grit with part or all of its granite rim hidden, and a player (or an animal) that goes in cannot walk out again: the spiral path stops two or more blocks under the edge and he must dig. The sloped entry of the third kind can be shut with earth the same way.

**Where:** `S/worldgen/KopjeCavernStructure.java:40`, `:205-210`; `S/worldgen/kopje/KopjeCavernPlacer.java:104-122`; `S/worldgen/kopje/KopjeCavernShape.java:345-368`, `:384-390`, `:419-439`

**Proof:** the grid's surface is put at the LOWEST of five ground heights (`low - 1`), and up to 5 blocks of difference are allowed. Only the open skylight columns are cleared above it (`isSkylightColumn`, 8 up); the rim (1 or 2 high) and the path's top (floor at `SURF_Y - 1`, air to `SURF_Y + 3`) are not. So where the land is 1 higher, the edge is 2 blocks over the path's top. I walked the code's own rim, hole and path for 372 seeds of the first kind with level land 0 to 5 blocks over the grid's surface: at 0, 95 in 100 can be walked out of; at 1 or more, none.
The steppe rises about 12 to 34 from its edge to its middle (`docs/plans/whole-steppes.md:27`, `:92`), so 2 or 3 blocks across a cavern's 46 should be common. The approved page lets the land down to the rim, a block at a time (`tools/drylands/steppe_land/openings.js:71-74`); the game does not. `KopjeCavernTests` only stands them on flat ground at exactly the right height.

**Fix:** in the piece, let the land over the shell and round it down to the rim a block at a time, as the page and the grotto's apron do (the piece's box must grow by a few blocks). Changes how the ground round caverns looks, to what the page shows. Smaller: allow 1 of difference instead of 5, at the price of fewer caverns.

**Lead's check:** by the rule read here; not seen in the game.

### R17-3 (B, proven): It never rains on the rocky steppe's rivers, while it pours on both banks

**Status (2026-12-21): fixed (d0d0aee81).**

**In play (2026-12-21):** B. in a rainstorm in the highland the rain stops in a clean strip about 20 blocks wide along every river: no rain drawn, no splashes on the water, no rain sound from it. A dry rain pool or a sleeping rain plant within that strip does not fill or wake.

**Where:** `D/antcolonies/worldgen/biome/steppe_river.json:72`, `D/antcolonies/neoforge/biome_modifier/savanna_rain.json`, `D/minecraft/tags/worldgen/biome/is_savanna.json`

**Proof:** `steppe_river.json:72` has `has_precipitation: false`. The one thing that turns rain on is `RainModifier`, for `#minecraft:is_savanna`, and that tag lists the floodplain, the dry savanna, the flats, the thornveld, the rocky steppe and the open woodland, not `steppe_river` (no other modifier uses `antcolonies:rain`). The lowland's `savanna_river.json` says true for itself, so this looks forgotten. `S/worldgen/SteppeRiverCarver.java:67-70` gives that biome to all river water and what lies within 4 blocks of it (`TINTED`, line 39). Minecraft asks column by column: `LevelRenderer.java:299` draws rain only where `hasPrecipitation()`, `Level.isRainingAt` (1087) says no there, and `RockPoolBlock.java:37` and `RainPlantBlock.java:133` go by that.

**Fix:** `"has_precipitation": true` in `steppe_river.json`, as `savanna_river` has it. Changes the look only in rain. Not checked: whether anything counts on the river being dry.

## Grade C

### R17-4 (C, proven): `/antcolonies land cave` misses caves it says it looks for, and can stop the game for seconds

**Status (2026-12-21): fixed (84ea87e7d): it looks 3,000 blocks out.**

**In play (2026-12-21):** C. the command says "No big cave of the highland within 3000 blocks", or names a farther one, though a steppe with caves lies 2,050 to 3,000 blocks off. The first time it is used far from any steppe already seen, everything stands still for about 1 to 2 seconds for every steppe near.

**Where:** `savanna/.../command/DryLandCommands.java:501,505`, `worldgen/HighlandCaveStructure.java:113-124`, `worldgen/HighlandCaves.java:912-923`, `worldgen/Steppes.java:569-582`

**Proof:** the command asks `nearest(..., 3000)`, so `bigs` (916) asks `whole.within(x, z, 3000 + 104 + 8 + 1000)`. `Steppes.within` looks only in the 3 by 3 squares of 2,048 blocks round the spot (its own note says "no more than a SQUARE"), so a steppe two squares off is never looked at: from a square's edge that begins at 2,048 blocks. For every steppe it does see, `bigs` calls `of(s)` (917) before it looks at how far the cave is, and `of` works out all of a steppe's caves on the thread that asks: here the server's. The time a steppe (0.8 to 1.8 s) is `docs/plans/whole-steppes.md`'s own measure, not measured again here. World making itself never asks so far (at most 96 + 1,112 blocks), so no land is hurt.

**Fix:** let `Steppes.within` walk as many squares as `far` needs, and in `nearest` take the steppes nearest first and stop when the next steppe lies farther than the best cave could. No change to play or land.

### R17-5 (C, proven): A kopje or a lone baobab may stand on top of a cavern

**Status (2026-12-21): fixed (84ea87e7d): for new land.**

**In play (2026-12-21):** C. now and then a hero kopje's rock fills a cavern's sinkhole or part of its rooms, or a baobab stands on its thin roof or in its hole. By my estimate about 1 cavern in 35 for kopjes, and 1 or 2 in 100 for baobabs.

**Where:** `S/worldgen/KopjeCavernStructure.java:176-183`; `S/worldgen/kopje/KopjePlacer.java:80-88`; `S/worldgen/GiantTreeStructure.java:180-181`; `S/worldgen/SteppeBaobabs.java:51-65`

**Proof:** a cavern only refuses a kopje whose middle lies under 18 blocks from its own middle, but it is 46 by 32: its sinkholes lie about 12 from the middle and the sloped entry 20, and a hero kopje reaches about 11. The kopje's pieces fill 3 blocks under its foot always and up to 8 where it is hollow. The kopje's side never asks about caverns (only its spring does, `KopjeStructure.java:236-238`). A baobab asks about kopjes, rivers and the highland's caves, never about these caverns. The page refuses a cavern if any part of its 46 by 32 comes within 6 blocks of a kopje (`openings.js:67`).

**Fix:** in `plan`, measure from the kopje to the cavern's turned rectangle, not its middle, and refuse under the kopje's reach + 6; the same rectangle for a baobab's place. A few caverns move to another place.

### R17-6 (C, proven): A grotto's fig roots hung under a half block of rock all fall when one of them is touched

**Status (2026-12-21): fixed (34710c748): it holds under an upper half slab or an upside-down stair.**

**In play (2026-12-21):** C. a player breaks the lowest bit of a short hanging root and the whole strand drops; put back under the same roof, a root will not stay.

**Where:** `S/block/kopje/CaveRootBlock.java` `canSurvive`; `S/worldgen/kopje/KopjeThings.java:85-89`; `S/worldgen/kopje/Grotto.java:233`

**Proof:** the grotto's roof is often an upper half slab (`TOP_SLAB` where the vault passes through a block), and the top root is laid right under it. A root holds only to another root or to a face that is sturdy downward, and an upper slab's underside is not (it lies at half height). New land is laid without shape updates, so the roots stand until a neighbour above or below changes. In the same written-out castle 11 the root at -6, -6 (y 0 to 2) hangs under such a slab at 3.5 to 4. Breaking the tip of a strand of three turns the middle one into a tip, which updates the top one, which finds nothing to hold to.

**Fix:** let a root also hold to an upper half slab or an upside-down stair above it. No change to how it plays otherwise.

### R17-7 (C, proven for the path, the time is an estimate): TNT or a creeper among the dead trees works the same trees out again for every block it breaks

**Status (2026-12-21): fixed (82a73fbd8): each tree's shape is worked out once.**

**In play (2026-12-21):** C. an explosion in the dead forest can make one hitch, bigger the more dead wood it takes. One axe chop costs little.

**Where:** `S/block/LeadwoodLimbBlock.java:40`, `S/worldgen/DeadForestFeature.java:300` (`wake`), `:282` (`round`), `:163` (`shape`)

**Proof:** Minecraft calls `onBlockExploded` once for each block it breaks (`Explosion.java:354`, `BlockBehaviour.java:218`). Each call runs `wake`, which copies all block entities of the 4 to 9 chunks within 12 blocks and, for EVERY standing dead tree near that is in no tree book yet, builds its whole shape with `shape(seed)`. That goes straight to `LeadwoodPlacer.placed`, past the kept shapes of `TreePlacer.placed` (`TreePlacer.java:383-388`). A tree that is hit goes into the book and drops out, but trees near that are NOT hit are built again for each block. The code never stops early or remembers one. Not measured: perhaps 0.5 to 1 ms a tree.

**Fix:** in `shape`, for a standing tree ask `TreePlacer.placed(LeadwoodPlacer.KIND, tree, 1, TreeStage.SHED)`, which keeps it. No change in play.

### R17-8 (C, proven): Tumbleweeds set off the player's tripwires and wooden pressure plates, and roll through nether portals

**Status (2026-12-21): fixed (84ea87e7d): they set off no plates or tripwires and take no portals.**

**In play (2026-12-21):** C. with a base on the flats, doors or traps on wooden plates or tripwire go off by themselves as the weeds roll by all day. A lit portal in their way takes them into the Nether, each one loading (or making) the land at the other end, where it lies until it falls to pieces (at most 3 minutes).

**Where:** `S/weather/TumbleweedEntity.java` (no `isIgnoringBlockTriggers`, no `canUsePortal`); the dust devil beside it has the first (`S/weather/DustDevilEntity.java:337`)

**Proof:** `Entity.isIgnoringBlockTriggers` is false unless overridden; `BasePressurePlateBlock.java:167` and `TripWireBlock.java:159-166` count every such entity, and a wooden plate asks for `Entity.class` (`PressurePlateBlock.java:56`). `NetherPortalBlock.java:107` takes any entity whose `canUsePortal(false)` is true, which is any that is there and rides nothing (`Entity.java:2781`). About one weed to every 16 blocks is kept round a player, day and night (`DrylandsWeather.APART`), so it is not a rare visitor. `docs/plans/drylands-wind.md` says nothing of either.

**Fix:** override both in `TumbleweedEntity`: `isIgnoringBlockTriggers` true, `canUsePortal` false. A small change in play; if weeds on plates are liked, only the portal.

## Found sound (no finding)

From `1-highland-steppes.md`:

- **Locks (no deadlock found).** They are always taken in one order: the caverns' map, the caves' map, the rivers, one steppe's hill. Nothing holding a later one asks for an earlier one. `GroundHeights.warm` (side by side work, waited for) runs under the caverns' lock only, and its helpers need only the rivers' and the hills' locks, which nobody holds while waiting for it. No join, `getChunk` or structure start is waited for in these files, but for `SteppeFloraFeature`'s look at the starts within 8 chunks, which its step may read.
- **Kept answers between worlds.** Rivers, caves, kopje groups and springs hang on the world's own `RandomState` (weak), the steppes on the wired land recipe, `SiteBiomes` on the biome source and sampler, and is emptied when the server stops. The seed and the world kind are set before any land is made. No answer of one world or dimension reaches another.
- **Kept answers that grow.** Chunks, corners, cells, hollows, kopje groups and biomes are capped. Kept for good, but small: tiles, steppes, their river, hill and caves. The climate points' cap (`Steppes.KEPT`, about a million, my sum about 110 MB) is reached only after about 340 squares of 2,048 blocks (counted: 2,500 to 3,400 points a square).
- **Many threads.** The rivers' two plain maps (`rivers`, `heights`) and `known` are touched only under the rivers' lock. The one-thread `Cut` belongs to one chunk's noise; the shared one remembers per thread.
- **`SurfaceAside`.** Same code and inputs as `ChunkStatusTasks.generateSurface`; handed over the way `fillFromNoise` is; it writes only its own chunk, and a chunk in the making is not saved meanwhile.
- **Writing outside.** The carver cuts only its own chunk; the cave and stream pieces only the box they are given; pools stay inside their chunk; the flora looks 7 blocks out. No cave reaches past the 8 chunks Minecraft lays a structure over (at most about 110 blocks from its hall).
- **The carver runs everywhere.** It is added to every overworld biome, so a cave biome at height 0 does not leave a chunk without its river. Minecraft's caves dug after it are kept 12 blocks under its bed (`CaveRoof.keeps` knows the steppe river).
- **Rivers and lakes cut at a chunk's or tile's edge.** A square is worked out with 4 blocks round it, more than its last three passes look. `HighlandRivers.tile` asks `Steppes.within` for 2,128 blocks, 80 more than it looks, but over 973 steppes of 52 seeds no river went farther than 1,354 from its middle (it would take 1,920), and no two steppes' rivers met or ran into another steppe. Of 23 lakes on 4 seeds none was cut.
- **Water.** No water column without a bank or a lower pool beside it, lips one deep, rock between two waters of different heights, the ground made solid 14 deep under it.
- **Loops.** The river line's walk ends at 1,600 blocks, at 80 dry ones or when it comes round (a cell has 0, 2 or 4 crossings, never an odd number); the groves' "a better one stands" asks only better ones; the fig's search for an old form ends.
- **Cost.** The first land near a steppe pays 0.8 to 1.8 s once on the world builder's thread, written down as known in `docs/plans/whole-steppes.md`; after that each chunk's square is kept. Not measured here.

From `2-kopjes.md`:

- Caches: `Kopje.KEPT` is synchronized and holds 32; a shape depends on its pick alone, so sharing it between worlds is right. Groups, springs and caverns hang on the world's own rivers and caves (concurrent maps), so none passes to another seed. The groups are cut off at 4096; the springs map has no cut-off, but its entries are nearly all empty lists.
- Locks: `chosen` holds the caverns' lock and then takes the big caves' and the rivers'; nothing takes them the other way round.
- Nothing in making a piece asks the real level for blocks or chunks; `level.getLevel()` is only used for the noise sampler and the generator.
- Every piece saves all its fields (kopje: pick, foot, wet; cavern: kind, seed, turn, origin; spring: its columns), and each chunk lays only what lies in its own box. Reads one block over the edge stay within the 3 by 3 chunks.
- Reach: a group's farthest rock with the river's 48 aside, and a stream (under 7 chunks), stay within the 8 chunks where Minecraft lays pieces.
- Order in a chunk: rock, then its spring, then the trees. A corkwood keeps off a spring.
- Spring water: laid as it comes to rest, every side with a bank, solid 8 blocks under it; the falls are flowing states over the river, so nothing runs without end. Rain pools and rimstone pools are held on every side; slabs, stairs and walls take no flowing water.
- Searches all end: `aside` (12 rings of 16), the way up (8 rounds), rubble (60 tries), figs (10 places by 6), the cavern's walk.
- Cost: measured by the project already (about 30 to 47 ms a hero kopje, once; kept while its chunks are made). The cavern's shape is worked out again for each chunk it crosses; small.
- The lazily worked out front of `Grotto.before` is not locked, but new land's pieces run one after another on one thread, and planning a hero kopje nearly always works it out first.
- Boulders: the random bounds stay over 0 at every size, the "no ground" number does not slip through, everything stays in reach of the chunk, plants are cleared with their upper halves.
- Blocks: loot tables and pickaxe tags are there for all that ask for a tool; salt vein and rock art have no table on purpose. No block state property is set that a block lacks. The caverns' fig leaves never decay.

From `3-drylands.md`:

- **Kept answers between world making threads:** `GroundHeights` (all page reads locked, 4,096 pages a kind, by `RandomState`, weak), `SiteBiomes` (concurrent, emptied at 400,000, by biome source, forgotten when the server stops), `AcaciaLimbBlockEntity`'s shapes (locked, 4,096). `ThornThickets.Middles` lives for one call only. The counters are atomic and set back at the stop.
- **Reach of the features:** everything written stays in the chunk or within the 3 by 3: dust 3 blocks west and 1 aside, tufts 2, a dead tree 12, its stump 8. Bushes, finds, bones, logs, pools, pans and flora stay in their own chunk. No feature uses the real ServerLevel for blocks (only for its seed, noise and structures).
- **`Turf.of` while new land is made** asks the spot's own chunk (BUGS 656), not two blocks off.
- **Loops:** the pan's shrinking, the mopane's and thornveld giant's dice, `ThornThickets.one` and the `Cover` look down all end; the command's giant kinds are names the dice can give.
- **Dried pans** are the same from every chunk (one plan by the seed), only dig, never write next door, and leave out columns with something on them.
- **Dead trees:** the seed is kept in the lowest trunk block and saved; the first chop or blast enters the tree once and wipes the seed; only loaded chunks are looked at.
- **Turf** spreads and dies by Minecraft's own code, only onto and back to plain dirt; it does not creep over red earth, dust or pan. Dust piles have no random tick: they never grow, spread or move.
- **Rock pools:** at most about 50 floor blocks looked at, only loaded land, filled or dried whole, evenly for wide and small ones.
- **Tumbleweeds** are bounded by the ground round each player, gone past 96 blocks, unseen after 90 seconds, or at 3 minutes whatever happens; never saved (`noSave`, and Minecraft drops them as their chunk unloads), never in unloaded land (`LandReady`), do no harm, trample nothing, light nothing. Alight they burn out in 4 seconds.
- **Dust devils** live 16 to 24 seconds by the game's clock (`/time set` does not touch it), at most two near a player, are ended even where their land has stopped, never move an animal or insect, break nothing. Both lists are cleared when the server stops.
- **The wind** is worked out from the clock alone: nothing kept for a player or a world.
- **All ground blocks** have a drop and a tool.
