# Whole steppes: the rocky steppe as its own biome with its own river (planned 2026-12-17; nothing in the game yet)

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
2. **The hill.** The climbing is done **inside** the steppe: about 10 high at its edge, about 32 at its top, which lies toward the side its river is born on.
   Outside, the land leans up over some 200 blocks, with its own turf and grass, no ledge, no granite; flat again before the savanna's river or the sea.
   *(Changed from the map's first rise, whole 260 inside and gone 430 outside: that had the edge 22 high, so the falls would have stood outside the steppe.)*
3. **The edge.** About 30 blocks: gravel showing through, then flat granite, then the first low shelf.
4. **The ground, as on the look page.** Pale silver turf, silver grass thick between the rocks, dark wine-red grass in patches (fewer and darker than the thornveld's
   pink), granite shelves a block at a time, big grey rocks standing out, mostly warm grey with darker stone in the shade. No gold grass or straw turf in it.
5. **The river.** Born by a kopje near the top, all its big falls and its gorge inside the steppe; about two thirds of the way across, then out. Beyond the edge
   it goes on as itself, narrower, between low soft banks, and meets the savanna's river once, where that one begins. It never runs in the savanna's own valley.
   With none within 1,000 blocks it ends in a pool. Rings of the river line inside the steppe stay lakes ("turn the river loops into lakes").
6. **The caves, found by walking.** Every steppe: at least one big cave whose skylight is a wide sinkhole with a fig leaning over it, and two or three of Neon's
   caverns with their rimmed sinkholes. The grotto kopjes get a wide dark mouth at their foot, seen from the plain. The hollows in the gorge stay.
7. **The kopjes** stay exactly as they are, spacing too ("perfect"). With whole land round them far fewer are lost at edges: about ten groups to a steppe (to be counted).
8. **Not in this:** the kopjes' animals (hyrax, klipspringer, agama, the lions' lookout), their own job next; the small river plants, the user's to rebuild; nothing of the termites (no mounds here, as today).

## How it goes into the game

- **One place to ask:** a new `worldgen/Steppes` holds the page's rule (`steppes.js`, held to it by a build test as the others are): the steppes near a spot, and how many
  blocks inside one it lies. `Drylands.intoSteppe` answers from it, so the kopjes, caverns, plants, baobabs, boulders and ground follow without rules of their own.
  About 30 ms a square of 2,048 blocks, once (offline time), kept.
- **The biome:** Minecraft gives a biome by climate, not by place. The world's weirdness is already our own function (`Drylands.RiversEnd`), so inside a steppe it answers a
  number no other land has, and `SavannaRegion` gives that number the steppe. `ridges_folded` (ours too) keeps the land flat there. The old cut by `STEPPE_INLAND` goes; that land is
  gold plain again. *The one part never done before: built and proved first.* Beside Biomes O' Plenty its own regions still cut a steppe, as they cut savannas today.
- **How dry it is inside:** `Drylands.dryness` answers "dry" in a steppe, wherever it stands.
- **The hill:** `Highland.Rise` reads the steppe's place in place of its soft disc; `highland_ledged` becomes "inside the steppe", and the ledges 3 high become shelves one high.
- **The river:** `HighlandRivers` keeps its tracing, levels, falls, banks; `Land.here` becomes "this steppe's own river". The falls' foam, spray and sound follow.
- **The grass:** two blocks, the turf (in the tag `colonyframework:turf`) and the wine-red grass, food for the grazers as the silver grass is; no termite food.
- **Taken out:** the soft disc, the climate cut of the steppe, the ledges outside it, the steppe's leftover straw turf, the colour bands that jump every 9 blocks. Fewer rules than today.

## The steps (each seen before the next)

1. **One whole steppe, offline.** A page to walk: the hill, the shelves, the river from its spring to the savanna's, the edge, the cave mouths, the kopjes, in the approved look. *The user looks before any game code.*
2. **The land in the game.** The places, the biome, the hill, the edge, the ground and the two grasses; the other lands cleared of ledges and granite.
3. **The river in the game.** Spring, falls, gorge, the run through other lands, the one meeting.
4. **The caves' openings.** Sinkholes, the kopje mouths, the caverns back; tests that count them to a steppe.
5. **The check.** A new world walked; the time new land takes beside today's; steppes, kopjes, caverns and rivers counted on the four seeds.

A new world is needed from step 2 on: land already made keeps its shape.

## How we know it works (the tests' numbers)

Every steppe in one piece, 600 to 900 across; no ledge, granite or steppe ground outside one past its edge; one river to a steppe, one meeting with the savanna's, none of it in the
savanna's valley beyond that; all falls inside; at least one big cave with a sinkhole and two caverns a steppe; no step over one block on open ground outside the gorge, the kopjes and the rocks; new land as fast as today.

## Not sure yet

- The steepest climb: 32 high inside a 750 block land means about 1 in 12 in places. Step 1 shows whether it walks well; a lower top (26) is the answer if not.
- How the hill's top sits so the river always runs down: tried on the page first, on all the steppes of the four seeds.
- A few steppes may have no room for two caverns beside the river; those keep the big cave.
