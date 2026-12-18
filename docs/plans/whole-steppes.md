# Whole steppes: the rocky steppe as its own biome with its own river (planned 2026-12-17, checked again and step 1 begun the same day; nothing in the game yet)

The user, after walking the highland: "its not its own biome at all the surrounding biomes just become deformed"; "i simply want it to be its own
rocky biome with its own river"; "its own grass its rock like look to neons model viewers"; about 750 blocks, and about one to a big savanna ("that sounds good").

**Read with:** the artifacts "The rocky steppe's own look" (approved: "that look amazing"; `tools/drylands/steppe_look/`) and "Map of the bigger steppes"
(`tools/drylands/highland/map.js`, the rule `steppes.js`); `docs/plans/highland.md` (the highland as it is in the game, and "The bigger steppes", the measurements).

## What was wrong, and why

| What the user saw | Why |
|---|---|
| No biome, just a river | The steppe is cut out of the dry land, which comes in patches 500 to 700 wide: scraps. 77 percent of its river lies outside it |
| Rock walls in the other lands | Every dry land on the climb gets the ledges, whatever its biome (`DryGroundFeature`, `highland_ledged`): 86 percent of them outside the steppe |
| The river takes over the floodplain's | It runs wherever the land is raised, the wet land too (`Highland.Running.here`) |
| No caves to find | Big caves open in a gorge or by a plain skylight; the caverns fell from 51 to 27 places with the highland, and their test asks only for 8 |

## The new idea, in one sentence

Each steppe is **one place chosen for it** (a middle, a size, a ragged round edge, one river), and everything asks that place, where today it is whatever is left
over where four climate limits meet.

## What it will be

1. **The land.** One whole round steppe, 650 to 800 across, about one to a big savanna, none in small ones. It stands over what was there; the flats are spared where it can be.
2. **The hill.** The climb begins about 200 blocks out in the land before the steppe and is hardly seen (the user, 2026-12-17: "spread it out into the prior biome on like a
   200 block range to where it feels seamless and barely noticeable"): one even swell, about 9 high at the edge and 12 by 80 blocks inside, never steeper than 1 in 15, with no bench
   at the edge; then gently on to about 32 at the top, where its river is born. The land outside keeps its own turf and grass, no ledge, no granite. Where the savanna's river or the
   sea lies at its foot the climb starts from that.
   *(Tried on the page and dropped the same day: the plain kept flat and the rock climbing 12 within 80 blocks inside the edge. The user saw it and asked for the gentle climb. So
   the steppe does not show from the plain; it is come upon.)*
3. **The edge.** About 30 blocks: gravel showing through, then flat granite, then the first low shelf.
4. **The ground, as on the look page.** Pale silver turf, silver grass thick between the rocks, dark wine-red grass in patches (fewer and darker than the thornveld's
   pink), granite shelves a block at a time, big grey rocks standing out, mostly warm grey with darker stone in the shade. No gold grass or straw turf in it.
5. **The river.** Born by a kopje near the top, all its big falls and its gorge inside the steppe; about two thirds of the way across, then out. Beyond the edge
   it goes on as itself, narrower, between low soft banks, and meets the savanna's river once, where that one begins. It never runs in the savanna's own valley.
   With none within 1,000 blocks it ends in a pool. Rings of the river line inside the steppe stay lakes ("turn the river loops into lakes").
6. **The caves, found by walking.** Every steppe: at least one big cave whose skylight is a wide sinkhole with a fig leaning over it, and two or three of Neon's
   caverns with their rimmed sinkholes. The grotto kopjes get a wide dark mouth at their foot, seen from the plain. The hollows in the gorge stay.
7. **The kopjes** stay exactly as they are, spacing too ("perfect"). With whole land round them far fewer are lost at edges: 11 to 22 groups to a steppe, 19 to 41 kopjes (counted in step 1).
8. **Not in this:** the kopjes' animals (hyrax, klipspringer, agama, the lions' lookout), their own job next; the small river plants, the user's to rebuild; nothing of the termites (no mounds here, as today).

## How it goes into the game

- **One place to ask:** a new `worldgen/Steppes` holds the page's rule (`steppes.js`, held to it by a build test as the others are): the steppes near a spot, and how many
  blocks inside one it lies. `Drylands.intoSteppe` answers from it, so the kopjes, caverns, plants, baobabs, boulders and ground follow without rules of their own.
  About 30 ms a square of 2,048 blocks, once (offline time), kept.
- **The biome:** Minecraft gives a biome by climate, not by place. The world's weirdness is already our own function (`Drylands.RiversEnd`), so inside a steppe it answers a
  number no other land has, and `SavannaRegion` gives that number the steppe. `ridges_folded` (ours too) keeps the land flat there. The old cut by `STEPPE_INLAND` goes; that land is
  gold plain again. *The one part never done before: built and proved first.* Beside Biomes O' Plenty its own regions still cut a steppe, as they cut savannas today.
- **How dry it is inside:** `Drylands.dryness` answers "dry" in a steppe, wherever it stands.
- **The other lands stop at its edge** (found 2026-12-17): `Drylands.intoFlats` and `intoThornveld` answer by the climate, and a steppe stands on them (8 of 21 on more than
  two fifths thornveld, 7 on more than a quarter flats), so both must answer "outside" in a steppe, never deeper in than its edge allows; `DriedPan` asks `intoFlats` with no look at the
  biome. The same for whoever reads the savanna's river line where none runs now (`RiverBends.weirdness`: the sand banks, the nest sites, the dead forest).
- **The marker stays out of the land's shape** (found 2026-12-17): Minecraft's `factor` reads the weirdness in 34 places and `jaggedness` in 7, beside `ridges_folded`, so a number no land has
  would make a wall of odd land along the edge. In normal worlds both must read the weirdness without the marker (two more files of ours, as Large Biomes worlds have already). Proved first in step 2.
- **The hill:** `Highland.Rise` reads the steppe's place in place of its soft disc, and the land is raised up to 200 blocks outside one (other lands' ground, raised only, nothing else of theirs changed); `highland_ledged` becomes "inside the steppe", and the ledges 3 high become shelves one high.
- **The river:** `HighlandRivers` keeps its tracing, levels, falls, banks; `Land.here` becomes "this steppe's own river". The falls' foam, spray and sound follow.
- **The grass:** two blocks, the turf (in the tag `colonyframework:turf`) and the wine-red grass, food for the grazers as the silver grass is; no termite food.
- **Taken out:** the soft disc, the climate cut of the steppe, the ledges outside it, the steppe's leftover straw turf, the colour bands that jump every 9 blocks. Fewer rules than today.

## The steps (each seen before the next)

1. **One whole steppe, offline.** A page to walk: the hill, the shelves, the river from its spring to the savanna's, the edge, the cave mouths, the kopjes, in the approved look. *The user looks before any game code.* **Built 2026-12-17, below; waits for the user's look.**
2. **The land in the game.** The places, the biome, the hill, the edge, the ground and the two grasses; the other lands cleared of ledges and granite.
3. **The river in the game.** Spring, falls, gorge, the run through other lands, the one meeting.
4. **The caves' openings.** Sinkholes, the kopje mouths, the caverns back; tests that count them to a steppe.
5. **The check.** A new world walked; the time new land takes beside today's; steppes, kopjes, caverns and rivers counted on the four seeds.

A new world is needed from step 2 on: land already made keeps its shape.

## How we know it works (the tests' numbers)

Every steppe in one piece, 600 to 900 across; no ledge, granite or steppe ground outside one past its edge; one river to a steppe, one meeting with the savanna's, none of it in the
savanna's valley beyond that; all falls inside; at least one big cave with a sinkhole and two caverns a steppe; no step over one block on open ground outside the gorge, the kopjes and the rocks; new land as fast as today.

## Not sure yet

- *Settled in step 1:* the river always runs down, every steppe has room for three caverns, and the top can stay at 32.

## Step 1, as built (2026-12-17, offline only, nothing in the game)

The page "Walk one whole steppe" (`references/rocky_steppe/whole_steppe.html`, the artifact of that name): three steppes of the user's own world seed, each 1,408 blocks square with the
lands round it. Made by `python tools/drylands/steppe_land/pictures.py`, then `node tools/drylands/steppe_land/build.js`. The rule, for step 2 to copy into Java:

- **`steppe_land/steppe.js`**, the land: the hill on a 16-block grid; the one river, born where its way lies deepest inside the steppe, between 15 and 45 in 100 of the way along, its great
  falls as high as its spring needs (8 to 11), narrower beyond the edge; granite shelves three high a block at a time; the big grey rocks. A last pass lets no open ground step more than one block.
- **`steppe_land/openings.js`**, what opens into it: the kopjes spaced as picked; a mouth in about two hero kopjes in three, chosen by how much of it shows from the plain, with level ground
  before it; up to two big caves, the skylight a sinkhole 16 across with a fig over it; three of Neon's caverns by his own generator (`tools/kopje_caverns_shape.js`), each with its rim.
- **`highland/steppes.js`**, the places: the deadwood flats weigh more (0.7 to 2.5): as many steppes, less than half the flats covered. `highland/caves.js` takes two new settings
  (`best`, `sink`); without them it makes what it made, and `golden.js` still writes the same files.
- **`steppe_land/check.js`** makes and walks every steppe of the four seeds. With the gentle climb, all 22, in one piece, 645 to 857 across and 27 to 34 high at the top: no step over a block on open ground, no water leaking or rising, one river each, always down, both great falls inside the edge but at one steppe (424242, by -6070 2126: its second fall, 4 high, 30 blocks outside); all 125 kopje mouths, 34 big caves and 66 caverns walked into from the plain. One steppe in the 22 (20261106, by 2254 -3426) has no room for a big cave.

**Not drawn on the page:** the savanna's own trees and mounds outside, the baobabs on the granite, lichen, rain pools and the rock paintings (all in the game already, all staying). The river
trees are Neon's, placed by the page's simple rule and not the game's.

## Step 2, as built (2026-12-17, the land in the game; new worlds only)

**The places.** `worldgen/Steppes` is `tools/drylands/highland/steppes.js` and the hill of `tools/drylands/steppe_land/steppe.js` in Java, held to the
page by `SteppesTest` and `HighlandTest` against `savanna/src/test/resources/steppes_page.json` (`node tools/drylands/steppe_land/golden.js`: 18
steppes of a made-up climate, their rivers' lengths, 4,680 spots' depth, hill and shelf). Change the page first, then the golden file, then Java.
`Drylands.intoSteppe` now asks it; the flats' and the thornveld's own depth numbers stop at a steppe's edge; inside a steppe the dryness is 1.

**The biome by place (the one new trick).** Minecraft gives a biome by climate, never by place. The weirdness is already our own function, so inside a
steppe the weirdness the biomes read answers 3.0, a number no land has (`Steppes.Mark`, `antcolonies:steppe_mark`, in `minecraft:overworld/ridges`), and
the biome table has one more entry, the rocky steppe at weirdness 3.0 whatever the rest (`SavannaRegion.table`). The land's own shape reads the weirdness
without the mark (`antcolonies:overworld/land_ridges`; Minecraft's `factor` and `jaggedness` are written out for that alone, every number Minecraft's;
`tools/flat_savannas/flat_json.py`). The old cut of the dry savanna far inland (`STEPPE_INLAND`) is gone: that land is gold plain again.
**Not solved, said plainly:** beside another biome mod (Biomes O' Plenty) a steppe that falls in that mod's zone gets the mark but not our table, so
that mod's table picks some biome of its own there under our hill. With no other biome mod every zone is ours and it cannot happen.

**The hill and the shelves.** `Highland.Rise` is the steppes' hill; `Highland.Cut` cuts the page's shelves (`Highland.shelves`), eased so the ground
never steps more than a block from one column to the next (the page's last pass, here "no higher than any column within 4 steps plus the steps to it").
The old highland (a climb by how much steppe climate lay round a spot, with ledges and granite in other lands) is gone, so the lands round a steppe are
clear of ledges and granite. Measured on the three survey seeds: the highest steppe spot 30 over the plain (ground 98, the plain 71), a square on the way
up all walked, no step over one block, no water. In a steppe and 60 blocks round it the savanna's own rivers end (`Drylands.RiversEnd`, `nearSteppe`).

**The ground and the two grasses.** New blocks: `steppe_turf` (the silver turf, a `StrawTurfBlock`, in every tag the straw turf is in) and `wine_grass`
(`block/WineGrassBlock`, four shapes); pictures and files by `python tools/drylands_game.py whole_steppe` from the approved paints
(`tools/drylands/steppe_look/painted.py`). `DryGround.steppe` is the page's rule: silver turf, gravel, flat granite, broken rock (`Kind.ROCK`) on every
step's edge and in stony patches, a frayed fringe of gravel and flat rock reaching at most 24 blocks out. `GrassFields.steppe`: wine grass in patches,
silver Bushman grass elsewhere, no gold grass inside. Deep in, counted: silver turf 52%, rock and granite 33%, gravel 16%; wine grass on 4% of the land, silver grass on 25%.
The silver turf has no ragged edge picture yet (the edge drawing holds six grounds; a seventh is a small step of its own).

**Left for the next steps.** The rivers are still the old highland's and do not fit the new hill (BUGS 676; step 3). Kopjes, caves, trees and plants
stand as before, on the new ground (step 4 looks at them). The sansevieria is one clump to 4 shaded spots (was 12): its spots round a kopje are few
now that the land there is turf. Tests: `worldgen`, `ground`, and the kopje, steppe plant and steppe tree tests, 6 servers; all pass but the two of BUGS 676.
A world from before this step keeps its old chunks; new chunks beside them will not line up. Not looked at by me in a running world.

## Step 3, as built (2026-12-17, the one river in the game; new worlds only)

**The rule.** `HighlandRivers.own` is the page's river (`steppe_land/steppe.js`, `whole`) in Java: the steppe's line from where it is born (the top of its hill), on to where
the savanna's river is whole, a point every 2 blocks, the land along it never rising again; two great falls as high as its spring needs (8 to 11); at most 9 wide inside,
4.5 beyond the edge. `SteppesTest.thePagesRivers` holds it to the page on 18 steppes (length, the falls' height, where it ends, every level, the width), from
`steppes_page.json` (`node tools/drylands/steppe_land/golden.js`). Everything after that is the highland's river code as it was: the gorge, the banks, the falls, the cut into
the chunk, the caves, the kopjes' springs, the river trees, the falls' foam and sound.

**No other river.** With whole steppes (`HighlandRivers.Land.steppes`) the line is no longer followed for rivers at all; only its rings well inside a steppe (40 blocks) are
still looked for, and one deep inside (70) and clear of the river stays a lake.

**Two things the game does that the page does not** (the page's land is made up, the game's is real):
- The river reads the world's own land too and takes the lower of the two, so it never stands over real ground.
- Beyond the edge it comes down no faster than 1 in 17 (on the page too now, where it changes almost nothing), so a sudden dip in the real land makes no great fall out there.
- A river whose way would run more than 2,000 blocks from its steppe's middle ends in a pool there (never seen on the survey seeds; it keeps the search for rivers near a chunk small).

**A fault of step 2 found and fixed (BUGS 676).** Where no shelf is cut the rivers took the land for 64 high, so banks and trees outside the shelves were worked out against
ground 10 to 14 blocks too low. And where no shelf is cut Minecraft's real ground lies up to two and a half blocks over its own measure, so a soft bank now runs out into
the ground as it really is (`HighlandRivers.Square.bank`), with no step 16 blocks from the water.

**Counted on the three survey seeds** (`HighlandTests.everySteppeHasItsOneRiver`): 27 steppes, 27 rivers, 430 to 1,820 blocks long, born 18 to 28 over the plain, never
running up; 69 great falls, 2 of them outside a steppe (each just past the edge); 25 run on to the savanna's river and all 25 come down level with its water, where the
world's own river bed lies; 2 end in a pool. No leak at a fall, a lake or a mouth (`theHighlandsRiversHoldTheirWater`). The caves: 6 big ones, 16 hollows, 5 streams on
the three seeds (fewer hollows than the old highland's many rivers gave; the test asks 10).

**Left (then).** Step 4, the caves' openings: below.

## Step 4, as built (2026-12-17): the caves' openings

**In plain words.** Every whole steppe now has ways in that are found by walking. One or two big caves by its river, each with a sinkhole 16 blocks across over its
lake, a broken ring of rock round the hole and an old rock fig beside it. Three of Neon's caverns, one of each kind, at least 170 blocks from each other and 110 from a
big cave. And the grotto kopjes' mouths are 6 to 9 blocks across and about 5 high, chosen so that they show from the plain, with the land before them levelled.

**The code.**
- `worldgen/HighlandCaves`: `of(Steppe, Around)`, a whole steppe's big caves (the page's `w.best`: the best places beside its one river, `BEST` 2, `APART` 240),
  worked out once a steppe; `Hall` takes `sink` (`SINK` 8: the page's `w.sink`); `Cut.rim` (the page's `rim`, block runs of the new kind `RIM`); `Hall.fig`, the fig's
  place 12 blocks from the sinkhole's middle (`Cave.fig`); `bigs` answers from the steppes. `HighlandCaveStructure` adds the fig as a tree piece (an old rock fig) and
  takes each chunk's big cave from its steppe.
- `worldgen/kopje/Grotto`: the page's sizes (half its width 3.1 to 4.6, 4.6 or 5.4 high), its `SEEN` rule (9 open lines from 7 blocks out to 2 blocks in) and its
  score; never hollowed under a pocket of soil; `before(x, z)`, where a column lies before the mouth. `KopjePlacer.apron` is the page's rule (level 3 out and 5 aside,
  then up 3 in 5, 16 out and 9 aside; land lying lower brought up to the floor right before the mouth; never by water). No corkwood before a mouth (`KopjeTrees`).
- `worldgen/KopjeCavernStructure`: `chosen`, a steppe's three caverns: of the grid's chunks 45 blocks or more inside it, in an order of their own, the first three
  where one fits, apart, one of each kind (was: any grid chunk that fitted, the kind by dice).

**Where the game differs from the page.** The page picks the side of a kopje its mouth opens to by the land before it. In the game a kopje is worked out from its
number alone, before the land is known, so the side is the one where most of the mouth shows, and the land is levelled before it whatever side that is (my pick).
The big grey rocks of the page are still not in the game.

**Counted on the three survey seeds** (`HighlandTests.everySteppeHasItsWaysIn`, the 8 steppes within 3,000 blocks): 12 big caves, every steppe with one or two, all 12
with a sinkhole and a fig, each one made by new land where it lies; 24 caverns, three to every steppe, 8 of each kind; 36 of 59 hero kopjes with a mouth (one
steppe's 5 hero kopjes have none). Grottos fit every hero kopje picked for one but some sentinels (115 of 130, was 49 of 130), every floor still lit (`GrottoTest`).

**Time (step 5 was cut to this by the user, 2026-12-17: "Yes, timing only").** Measured in the tests, not in a running world. The first time new land comes near a
steppe its big caves are worked out once: 0.8 to 1.8 seconds a steppe, on a worker thread. After that nothing new is paid: a kopje or cavern place takes 26 to 46 ms
(the kopje's own shape, 34 ms before this step and 34 ms now by `GrottoTest`), the longest 342 ms. Not measured: frames in a real world while this happens.

**Tests run:** `worldgen`, `ground`, `trees` on 6 servers. From the first run the grotto test found three things, all fixed: the land before a mouth column that
lies behind the outermost one, a grotto hollowed under a soil pocket, and a fig's limb in a grotto (the test now takes it as tree wood). Flakes: BUGS 657 again, and
two tree-cutting tests once (BUGS, the last entry).

