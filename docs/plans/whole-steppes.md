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
