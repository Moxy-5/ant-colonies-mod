Round 17, reader 2: the making of the kopjes, grottos, springs, caverns and boulders, their blocks and registries (list of files at the end).

### 1 (B, proven): A fig's cave roots stand as a bare pole in the open air, up to 17 blocks high, before a grotto's mouth
**In play:** at some grotto kopjes a straight column of pale root blocks rises from the mouth's floor through the fig's crown and out over its top, hanging from nothing. It is climbable, and drops to pieces when touched.
**Where:** `S/worldgen/kopje/KopjeThings.java:79`, `:85-89`, `:127-134`
**Proof:** the grotto's floor takes in its mouth columns and others with no rock over them (`Grotto.java:241-273`; `:276-284` only asks that 20 are roofed). `roof()` gives `k.tall` where a column has no rock at all, and the only guard is `roof(k, x, z) > 1`, so the column gets a root from `tall - 1` down to 0 or 1. A fig is drawn to just this place: a ledge over the grotto gets +30 and needs a drop beside it (`KopjeTrees.java:125-139`), and any floor column within 2 of its trunk counts.
It is in the unit test's own last output: `savanna/build/grotto_castle_kopje_11_outside.json` (castle, number 11, turn 0) has roots at x -5, z -7 from y 1 to y 17, and no rock box in that column over the floor (only fig leaves at 8 to 11). One of the 5 rooted grottos written out there has it. No test looks at what a root hangs from.
**Fix:** `roof(k, x, z) < k.tall` in the same condition. Only takes away the poles (another roofed column may get the root instead).

### 2 (B, proven for the rule, how often is my estimate): A cavern is set at the lowest ground round it and the land is never let down to it, so its rim lies buried and its way out ends at a wall
**In play:** on the steppe's slope a sinkhole is a plain hole in the grit with part or all of its granite rim hidden, and a player (or an animal) that goes in cannot walk out again: the spiral path stops two or more blocks under the edge and he must dig. The sloped entry of the third kind can be shut with earth the same way.
**Where:** `S/worldgen/KopjeCavernStructure.java:40`, `:205-210`; `S/worldgen/kopje/KopjeCavernPlacer.java:104-122`; `S/worldgen/kopje/KopjeCavernShape.java:345-368`, `:384-390`, `:419-439`
**Proof:** the grid's surface is put at the LOWEST of five ground heights (`low - 1`), and up to 5 blocks of difference are allowed. Only the open skylight columns are cleared above it (`isSkylightColumn`, 8 up); the rim (1 or 2 high) and the path's top (floor at `SURF_Y - 1`, air to `SURF_Y + 3`) are not. So where the land is 1 higher, the edge is 2 blocks over the path's top. I walked the code's own rim, hole and path for 372 seeds of the first kind with level land 0 to 5 blocks over the grid's surface: at 0, 95 in 100 can be walked out of; at 1 or more, none.
The steppe rises about 12 to 34 from its edge to its middle (`docs/plans/whole-steppes.md:27`, `:92`), so 2 or 3 blocks across a cavern's 46 should be common. The approved page lets the land down to the rim, a block at a time (`tools/drylands/steppe_land/openings.js:71-74`); the game does not. `KopjeCavernTests` only stands them on flat ground at exactly the right height.
**Fix:** in the piece, let the land over the shell and round it down to the rim a block at a time, as the page and the grotto's apron do (the piece's box must grow by a few blocks). Changes how the ground round caverns looks, to what the page shows. Smaller: allow 1 of difference instead of 5, at the price of fewer caverns.

### 3 (C, proven): A kopje or a lone baobab may stand on top of a cavern
**In play:** now and then a hero kopje's rock fills a cavern's sinkhole or part of its rooms, or a baobab stands on its thin roof or in its hole. By my estimate about 1 cavern in 35 for kopjes, and 1 or 2 in 100 for baobabs.
**Where:** `S/worldgen/KopjeCavernStructure.java:176-183`; `S/worldgen/kopje/KopjePlacer.java:80-88`; `S/worldgen/GiantTreeStructure.java:180-181`; `S/worldgen/SteppeBaobabs.java:51-65`
**Proof:** a cavern only refuses a kopje whose middle lies under 18 blocks from its own middle, but it is 46 by 32: its sinkholes lie about 12 from the middle and the sloped entry 20, and a hero kopje reaches about 11. The kopje's pieces fill 3 blocks under its foot always and up to 8 where it is hollow. The kopje's side never asks about caverns (only its spring does, `KopjeStructure.java:236-238`). A baobab asks about kopjes, rivers and the highland's caves, never about these caverns. The page refuses a cavern if any part of its 46 by 32 comes within 6 blocks of a kopje (`openings.js:67`).
**Fix:** in `plan`, measure from the kopje to the cavern's turned rectangle, not its middle, and refuse under the kopje's reach + 6; the same rectangle for a baobab's place. A few caverns move to another place.

### 4 (C, proven): A grotto's fig roots hung under a half block of rock all fall when one of them is touched
**In play:** a player breaks the lowest bit of a short hanging root and the whole strand drops; put back under the same roof, a root will not stay.
**Where:** `S/block/kopje/CaveRootBlock.java` `canSurvive`; `S/worldgen/kopje/KopjeThings.java:85-89`; `S/worldgen/kopje/Grotto.java:233`
**Proof:** the grotto's roof is often an upper half slab (`TOP_SLAB` where the vault passes through a block), and the top root is laid right under it. A root holds only to another root or to a face that is sturdy downward, and an upper slab's underside is not (it lies at half height). New land is laid without shape updates, so the roots stand until a neighbour above or below changes. In the same written-out castle 11 the root at -6, -6 (y 0 to 2) hangs under such a slab at 3.5 to 4. Breaking the tip of a strand of three turns the middle one into a tip, which updates the top one, which finds nothing to hold to.
**Fix:** let a root also hold to an upper half slab or an upside-down stair above it. No change to how it plays otherwise.

## Checked and sound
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

## Files read in full
S/worldgen/kopje: all nine. S/worldgen: KopjeStructure, KopjeSpring, KopjeSpringPiece, KopjeCavernStructure, KopjeCavernPiece, KopjePiece, RockShade, BoulderFeature, BoulderShape. S/block/kopje: all nine. S/registry: KopjeBlocks, StoneBlocks. S/block/stone/BoulderBlock. Nothing was built or run in the game; finding 1 comes from files an earlier unit test left in `savanna/build`, finding 2 from a small script of my own that copies the shape's rules.
