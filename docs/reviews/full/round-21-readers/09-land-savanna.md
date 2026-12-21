Files read whole (S/worldgen unless said): `SavannaRegion`, `BigSavanna`, `FlatSavanna`, `MinecraftZones`, `SavannaSpawn`,
`PlainSurface`, `GroundHeights`, `SiteBiomes`, `RiverSites`, `RiverBends`, `RiverZones`, `SandBanks`, `RiverBankFeature`,
`RiverMudFeature`, `RiverPlantsFeature`, `RiverAlgaeFeature`, `RiverRemainsFeature`, `RiverGroveStructure`, `RiverGroves`,
`CaveRoof`, `SavannaLands`, `NestSites`, `PodSites`, `OxbowSites`, `PanSites`, `MudSites`, `OxbowFeature`, `PanFeature`,
`HippoPodFeature`, `CrocodileNestFeature`, `BuffaloHerds`, `LionPrides`, `ImpalaHerds`, `WarthogFamilyFeature`,
`SpiderBurrowFeature`, `BoulderFeature`, `BoulderShape`, `BonesFeature`, `GrassFields`, `GrassFieldsFeature`, `WildHives`,
`EagleNests`, `EagleHomes`; `animal/LandShares`; F/worldgen `DeepSoilFeature`, `SurfaceAside`.
In part: `RaisinBushFeature`, `DeadForestFeature`, `DryGroundFeature`, `ThornThicketFeature`, `ThornThickets`,
`KopjeCavernStructure`, `BoulderBlock`.
Data in `savanna/src/main/resources/data`: every biome modifier that adds or removes features, every placed feature, the start
of each configured feature, every structure and structure set, the biome tags, `biome/savanna_floodplain.json`,
`biome/savanna_river.json`.

### 1 (C, likely): where a river bends tightly round an oxbow lake, the river's low strip is cut away right beside the lake, and its water stands open like a glass wall
**In play:** a crescent lake with one to three blocks of its edge missing on the river side: a face of still water a block over the strip, nothing holding it. The first time anything changes beside it (the player digs or places a block, a plant grows) it starts to run over the strip into the river and keeps running.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/OxbowFeature.java:212`, `:280-300`, `:311`, `:395-413`; `savanna/src/main/java/com/antcolonies/savanna/worldgen/RiverBankFeature.java:150-166`, `:203-211`
**Proof:** The oxbow is laid first (step `lakes`), the river's bank after it (step `local_modifications`), in the same chunk and in every neighbour made later. The oxbow only keeps its LAKE columns more than 5 blocks from the river (`:212`, so from 5.1). The rim columns beside them are not checked (`:280-300`), and `holdWater` makes the sides solid only at that moment (`:311`). Then `bank` cuts every soft column nearer than `4 +- 0.21` from the river's edge, that is up to about 4.7 blocks from the river water, down to the river's own height (`:150-166`). A lake column 5.1 from the river (5 along, 1 across) has its neighbour at 4.1: that neighbour is cut to height 62 while the lake's water stands at 63 or higher. Minecraft gives water put down while land is made no first tick (`WorldGenRegion.setBlock` only marks blocks with `hasPostProcess`), so it hangs until a neighbour changes.
How often: I copied the two shape rules into a small script on a flat floodplain. 0 of 118 lakes opened on a straight river or a bend of radius 40 or more; 4 of 44 on a bend of radius 25. So it needs a hairpin, a side arm or a fork near the oxbow. On a wide sand bank (up to 10 blocks) the same thing reaches farther (`sandBank`, `:207-210`, takes the land down to 63), but only where the lake's water stands at 64 or 65, and the floodplain is nearly always 63 there.
**Tried to refute:** the lake's own columns are safe (water over the bed is not air, `:157`). A neighbour chunk made BEFORE the oxbow is safe too: its strip is already cut and `holdWater` raises it again. The oxbow's own bank box keeps 6 or more blocks along the line it was laid from, which is why straight rivers never show it. Not settled: how often the real rivers bend that tightly beside an oxbow site.
**Fix:** in `OxbowFeature.java:212` keep lake columns more than 6.5 blocks from the river (instead of 5), so the rim is always past the strip. A few lakes get one block narrower at the ends; nothing else changes.

### 2 (C, proven): dead river catfish and tilapia lie on the bottom of rain pans, which have no fish
**In play:** in a pan out on the open savanna the player finds a rotting or bitten catfish or tilapia on the mud, though no fish can live there.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/RiverRemainsFeature.java:53-54`, `:70-72`
**Proof:** the remains are laid in any column of the group `savanna_waters`, which holds the rivers, the floodplain AND all the dry savannas. The water is looked for from 6 blocks over sea level down (`:70`), so every pan whose water stands at height 68 or lower counts. The algae, laid by the same rule a moment before, was given a second check that leaves the open savanna out (`RiverAlgaeFeature.java:43-46`, "a pan lays its own thin algae"); the remains never got it. One chunk in five that has such water gets one or two. The plan says pans have "no catfish or crocodiles" (`docs/plans/oxbows-and-pans.md` step 5) and `RiverZones` calls them "the fishless pans" (line 84).
**Tried to refute:** looked for another gate: `BigSavanna.lives` only asks if the savanna is big; nothing else asks for the river. Pans higher than 68 are safe.
**Fix:** the same check as the algae's: `&& !MudSites.dryLand(biome)`. No change to the rivers and oxbows.

### 3 (C, proven): `/locate biome antcolonies:steppe_river` freezes the world for a while and then says there is none, even while you stand in it
**In play:** the game offers the name when typing `/locate biome`, F3 shows it at the highland's rivers, but the command stops the server while it looks through the whole 6,400 block circle and then answers that it could not find one "within reasonable distance".
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/SavannaRegion.java:119-126` (the entry "farther off than any climate")
**Proof:** the entry only makes the world KNOW the biome; no climate ever answers it (offset 100), and the river's carver paints it onto the finished chunk instead. Minecraft's `/locate biome` (`LocateCommand.locateBiome` -> `BiomeSource.findClosestBiome3d`) does not look at chunks, only at what the climate answers: the name is in `possibleBiomes()`, so it does not stop early, and then it asks 401 x 401 places at every 64 blocks of height, about a million climate questions on the server's own lane, and finds nothing.
**Tried to refute:** the other biomes of the mod (dry savanna, thornveld, flats, steppe, floodplain, savanna river) all come from the climate table and are found normally. Nothing in the mod steps into the command. How long the freeze is was not measured.
**Fix:** the smallest is to know it: use `/locate structure antcolonies:river_groves` or `/locate biome antcolonies:rocky_steppe`. A real fix is a small step into `findClosestBiome3d` that asks the highland's own river lines for this one name. No change to play.

### 4 (C, likely): a warthog burrow dug over a chunk's edge gets a tree or a boulder planted in it when the next chunk is made
**In play:** now and then a new family's burrow has a young tree growing out of its roof or its trench, or a rock lying across the way in; the family cannot use it.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/worldgen/WarthogFamilyFeature.java:199-210`; `savanna/src/main/java/com/antcolonies/savanna/animal/WarthogBurrow.java:386-411`, `:419-461`; `savanna/src/main/java/com/antcolonies/savanna/worldgen/BoulderFeature.java:72`, `:137-143`; `savanna/src/main/java/com/antcolonies/savanna/worldgen/ThornThicketFeature.java:54`
**Proof:** the burrow's top lies 2 to 13 blocks into its own chunk (`EDGE`), and the burrow runs up to 12 blocks on from there, so more than half reach into the next chunk. The dig looks only at the blocks that are there now (`unfit`). If the next chunk is not finished yet, its trees and rocks are not there to see. When that chunk is made, the boulders and thorn thickets ask only about THEIR OWN chunk ("is something dug in this chunk", `dug(level, x0 >> 4, z0 >> 4)`), not the chunk beside, and the trees ask nothing: `GiantTreePiece.cutAway` stops a tree only where the hole under its trunk is 2 blocks of air deep, so over the tunnel's roof, the bank and the shallow end of the trench it stands. The mounds are the one thing the dig asks for ahead of time (`nearMound`).
How often (worked out, not measured): about 1 burrow in 40; young trees stand in about 1 chunk in 4 of the woodlands, boulders in 1 in 13 of the dry lands, and the chunk beside must be the later one.
**Tried to refute:** in its own chunk nothing goes wrong (the burrow is dug last, step `top_layer_modification`, on level free ground). A spider's burrow never leaves its chunk. Not settled: what the family does then; it may dig a second one by its own rule, which would leave only the odd look.
**Fix:** in `dig`, refuse a place near a tree that is planned but not up yet (`RaisinBushFeature.near(level, ...)` already gives the planned trees round a chunk), and let `BoulderFeature.dug` ask the 3 by 3 chunks for warthog sites. A few boulders fewer; nothing else changes.

## Sound
- **Two threads at once:** the site lists (`RiverSites`, `SiteBiomes`, `BigSavanna`), the ground heights, the hives' kept places and the line of new hives to the hive book are all safe to write from several threads, and a double answer is the same answer. The site rule always ends and does not care which chunk asks first. `SurfaceAside` touches only its own chunk and reads only finished biomes of the others.
- **Reaching too far:** everything laid stays within the 3 by 3 chunks; the herds' and prides' look at planned trees stays within the 8 chunks Minecraft allows.
- **Water:** a pan's sides and bed are always made solid, over caves too, and pans lie 48 or more from a river, so no river bank cuts them open. Only the oxbow has the hole of finding 1.
- **Animals under later things:** I suspected boulders laid on top of a pan's buffalo or lions (the boulders do not look for them). It can happen, but both kinds free themselves every few seconds (`BuffaloEntity.java:969`, `LionEntity.java:169`), so no finding. Dead forests keep off pans; kopjes, caverns, caves, groves and steppe baobabs do too.
- **Eggs in a brand new world** get a laying time below zero; nothing reads that as "no egg".
- **Eagle and hive in a tree over several chunks:** each chunk works out the same place, and only the one that holds it puts it in, on wood that is really there.
- **The spawn point:** read whole; single-biome and flat worlds are left alone, and with no savanna in reach Minecraft's own spawn stays. Its one known slip is R8-6.
- **`/locate structure`:** every tree, cave and kopje rule asks the land's noise first and gives up cheaply where there is none.
- **Large Biomes:** the land files are full copies on the large noises (the rivers' line is shared, as in Minecraft); only the known R8-19 is wrong. **Amplified:** the highland and steppes are switched off there before land is made. **Superflat with a savanna:** the climate reads as constants, the steppe and highland reads answer "none", nothing found that would crash.

## Not reached
- Large Biomes, Amplified and superflat were only read, no world looked at; whether pans, oxbows and burrows look right on Amplified's steep land is not judged.
- The long number tables inside the land files (the height, factor and jaggedness curves) were looked at by their start and wiring only, not number by number.
- The real rate of finding 1 beside real rivers, the length of the freeze in finding 3, and the rate in finding 4 are not measured.
- The animals' spawn lists in the biome files were only glanced at.
- `HighlandCaveStructure`, `KopjeStructure`, `DriedPan` and the tree structures were read only where they meet this slice.
