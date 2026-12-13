# The drylands' wind: the deadwood flats' step 4 (planned 2026-12-13, nothing built)

The user, 2026-12-13: Neon's wind pack is approved and pushed, "let's plan wiring them into Deadwood Flats Step 4".

**Read with:** Neon's card `docs/handoff/drylands_wind_effects.md` (on `neon/studio`, `d3f818d4`) and our
`docs/plans/deadwood-flats.md` (steps 1 to 3 built). **The approved look:** Neon's two studio pages, saved here because
they were in no branch and they hold the exact motion: `references/deadwood_flats/neon_wind_effects.html` (dust devil,
tumbleweed, screen dust) and `neon_dust_drifts.html` (the blowing dust, option F), pictures `wind_dust_devil.png`,
`wind_dust_drifts.png`.

## What it is

One wind over the flats, in gusts and lulls. It piles dust behind the boulders, sends streamers of dust along the ground,
rolls tumbleweeds you can open for loot, and at midday spins up dust devils you can walk into.

## Neon's pack, checked

| Part | State |
|---|---|
| The two models, seven clips, six particle lists, 25 pictures | Good: they pass our build's own model checks (a trial in my copy, taken out again) |
| The tumbleweed's loot list | **Would drop nothing.** Three of its items are not in our game (`tsamma_melon_seeds`, `devils_claw_pod`, `shepherds_tree_seedling`), and Minecraft throws a whole loot list away over one unknown item. Our copy leaves the three out till those plants are built |
| The dust devil's funnel model | Close to the approved page, not the same: the page fades each ring by itself and twists the funnel, which a model's clip cannot. **The game draws the page's own funnel** (280 faces, worked out as the page does); the model and its clips stay unused |
| "Feed it into `LilySway`" | That code bends only lilies and woodland flowers. Grass and leaves have never swayed: new work, part 5 |
| The still dust piles (`dust_drift`) | Models ready in the flats pack; the red ones not taken |

## What must change, seen from both sides

1. **The dust cannot simply be spread wider.** The page shows a patch 28 blocks across with 360 to 950 bits of dust. The
   flats are 700 across: the same thickness out to 40 blocks would be about 4,000, and 6,000 in a full gust. So: the page's
   full thickness within 16 blocks of you, thinning to streamers only at 40 (the grains are too small to see past 20
   anyway). About 1,300 bits, never over 2,000; Minecraft's own Particles setting halves them (Decreased) or stops them
   (Minimal). Nothing while it rains; weaker at night.
2. **Minecraft's own particles would spoil the look.** It drops any particle over 32 blocks away, so most dust devils (18 to
   52 blocks off) would have no dust, and each puff cuts a hole in the one behind it. So all our dust is drawn by one drawer
   of ours, sorted far to near as the page does.
3. **Dust piles need a wind that keeps its side.** The card's wind turns slowly all the way round; piles lie on one side of a
   rock for good. So one steady wind from the east, as over the real Kalahari, wandering 35 degrees either way.
4. **Plants stand still in ordinary gusts** (the user, 2026-12-08: no breeze). The page sways the grass with every gust; that
   part is not taken. Only a passing dust devil bends anything.
5. **The wind never moves an ant, a termite or an animal.** Their legs are planned step by step; a shove would slide their
   feet and lose them their way. It moves tumbleweeds, dropped items, arrows and players.

## The parts (each one small, seen and tested before the next)

**Part 1, the wind and the still dust.** The wind itself (one formula of the game's clock, so the server and every player
get the same wind with nothing sent). Dust piles on the sheltered side of boulders, fallen trunks and one-block steps, deep
by the rock and thinning over 3 blocks; walked through. More boulders than on the plains: one chunk in about 7 where the
plains have one in 13.
*Look for:* do the piles sit right against the rocks, all on the same side; are the flats still open.

**Part 2, the blowing dust.** Streamers that climb steps, banners off the tops of boulders, trunks and piles, skipping
grains, and puffs behind the feet of a player or a big animal. It blows wherever the flats' bare ground lies open to the sky.
*Look for:* is it lively in a gust and calm in a lull; does it slow your game (the log prints what it costs).

**Part 3, the tumbleweeds.** One comes past about every 30 seconds in a wind, 5 at most near a player. They roll with the
gusts, hop steps, catch on boulders and dead trees, and crumble away once nobody is looking. Right-click opens one over a
second: 2 to 4 sticks and a find or two. Hitting it breaks it for 1 or 2 sticks. Three in four gold, one in four silver.
*Balance:* a player who opens every one for an hour gets about 360 sticks, 16 gold nuggets, 6 raw copper and 4 honeycombs.

**Part 4, the dust devils.** Clear days from 10:00 to 16:00 on the open pan: two or three a day near a player, 2 at most at
once, each 16 to 24 seconds. It builds up from the ground over 4 seconds as it goes, lifts and flings tumbleweeds, tosses
dropped items, tugs a player gently (no fall damage), and dies from the bottom up. Inside it, dust closes in over the
screen in 3.5 seconds and clears in 2.5.

**Part 5, the grass bends as one passes.** Our dry grass, clipped grass, lilies and flowers within 9 blocks, then still
again. Last on purpose: a dust devil lives on the open pan, which has about 5 tufts a chunk, so this shows only when one
strays to the rim.

**Then the flats' step 5, the check** (`docs/plans/deadwood-flats.md`).

## My picks, to say no to

- **Tree leaves do not sway,** though the page shows it: no living tree stands on the flats, a thorn's leaves hide the sides
  where they touch (bent, they would show holes), and one tree is 7,000 to 9,500 faces. Worth doing when dust devils reach
  land with trees; till then a devil passing one tears loose leaves off it.
- Only the deadwood flats for now. The gold plains and Neon's red thornveld can have their own colours later.
- A burning tumbleweed burns out by itself and sets nothing alight: a fire rolling into the gold grass would take the plains.
- Tumbleweeds and dust devils come for a player in spectator too, since you look around that way.
- Neither is saved with the world, so none can pile up.

## For the code (where each part goes)

- **Files:** the pack's 36 under `savanna/src/main/resources` taken one by one from `d3f818d4`, `dust_drift`'s from `bccaa17b`; never a merge
  of `neon/studio`. The loot list's type becomes `minecraft:gift` (its own asks for a killer's damage).
- `worldgen/DrylandsWind` (no Minecraft client code in it): `way(time)`, `gust(time)` by the pages' formula, on
  `level.getGameTime()`. `MEAN` is what the piles lie by.
- `block/ground/DustDriftBlock` (`layers` 1 to 4, no collision, replaceable, broken by hand, falls off when its ground goes);
  `worldgen/DustDriftFeature`, file name after `dry_ground_boulders`. A pile reaches 3 blocks, so over a chunk's
  edge: each chunk lays its own columns by looking up the wind and the lee of its own rocks across the edge, and
  `DryGroundFeature` (which clears small plants off ground it bares) must leave a pile be. Test it at the seams, on
  `NewLandView` (the crash of BUGS 656 was of this kind). `BoulderFeature.ONE_IN` by `Drylands.intoFlats`. `/antcolonies land flats` lays both.
- Ant and termite routes and the ground reader must not see a pile as ground: a check in part 1.
- `client/dust/DustClouds`: every bit as plain numbers, one sorted batch with depth writing off, the cap, the cost line
  (`-PdustCost`); the six particle types signed up only to have their pictures on Minecraft's particle sheet. `GroundDust`
  (part 2) and `DevilDust` (part 4) feed it. Ground is asked by block (the flats' soils, open to the sky), so the
  client needs no biome and `land flats` shows it too.
- `entity/TumbleweedEntity`, `entity/DustDevilEntity`: plain entities, `noSave`, sent out by `worldgen/DrylandsWeather` (a server tick, the bees'
  `HiveBees` pattern). The server decides a devil's path and age; funnel, dust and screen are the client's. The player's tug
  is added on their own side (a player moves himself); the server only forgives the fall.
- `client/DustScreen`: a layer under Minecraft's camera overlays, as the mud's (`SavannaMudClient`).
- Part 5: `LilySway` opened to any plant that can say how tall and how stiff it is. Its 48 at once stays; nearest first.

**Tests by part** (6 servers, only these categories): 1 `ground`, `worldgen`, `legs`; 2 unit tests (the cap, the thinning, the
same wind on both sides); 3 `ground` (rolls with the wind, hops a step, opens on ticks 11 and 19, never saved, never over 5) and a
build check that every item our loot lists name exists; 4 `ground` (4 seconds to full, never an ant or an animal moved, the screen's dust
past the edges at every window shape); 5 `land`.

## Unsure, said plainly

- What the dust costs a frame. The count is planned, the time is not known: it needs the game window, so your own look at part
  2 with the cost line, or a film if you say so.
- Whether 16 blocks of full thickness is enough out in 700 blocks of open pan: the first thing to judge in part 2.
- At full, the page's screen dust hides nearly everything. That is approved and lasts seconds; it may feel long if a devil
  follows the same way you walk.
