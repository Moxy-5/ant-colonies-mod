# The drylands' wind: the deadwood flats' step 4 (planned 2026-12-13; all five parts built, "Part 1, as built" to "Part 5, as built" below)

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
| The tumbleweed's loot list | **Would drop nothing.** Three of its items were not in our game (`tsamma_melon_seeds`, `devils_claw_pod`, `shepherds_tree_seedling`), and Minecraft throws a whole loot list away over one unknown item. Our copy leaves them out till those plants are built (all three are in since 2026-12-14) |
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
4. **Plants stand still in ordinary gusts, for now.** Not a rule (the user, 2026-12-13: "there shouldnt be a rule against it I just
   decided I didnt want it for now"): the breeze taken out on 2026-12-08 was left out for its drawing cost, and all grass swaying
   in the wind stays open. So part 5 bends plants and leaves by whatever wind it is given, a dust devil's today, and the gusts
   (`DrylandsWind`, the same on every screen) can be switched on for them later with nothing rebuilt.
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

**Part 3, the tumbleweeds.** One comes past about every 30 seconds in a wind, 5 at most near a player (**since made common**: "Tumbleweeds made common" below). They roll with the
gusts, hop steps, catch on boulders and dead trees, and crumble away once nobody is looking. Right-click opens one over a
second: 1 to 3 sticks and one find of the user's own list (in "Part 3, as built"). Hitting it breaks it for 1 or 2 sticks. Three in four gold, one in four silver.

**Part 4, the dust devils.** Clear days from 10:00 to 16:00 on the open pan: two or three a day near a player, 2 at most at
once, each 16 to 24 seconds. It builds up from the ground over 4 seconds as it goes, lifts and flings tumbleweeds, tosses
dropped items, tugs a player gently (no fall damage), and dies from the bottom up. Inside it, dust closes in over the
screen in 3.5 seconds and clears in 2.5.

**Part 5, the grass bends as one passes.** Our dry grass, clipped grass, lilies and flowers within 9 blocks, then still
again. Last on purpose: a dust devil lives on the open pan, which has about 5 tufts a chunk, so this shows only when one
strays to the rim.

**Then the flats' step 5, the check** (`docs/plans/deadwood-flats.md`).

## My picks, to say no to

- **Tree leaves sway when a dust devil passes, as on the page** (changed 2026-12-13, the user: "I just want to make sure they still will sway",
  of the corkwood, which they mean to remake). The flats have no living tree today, so it is built with the first drylands tree that has
  leaves, the corkwood (`corkwood_leaves` on `neon/studio`, a plain leaf block that shows all its sides; its card puts it on the Rocky
  Boulder Steppe): leaves only, the wood still; within 9 blocks of the devil, 48 at once, and still at no cost once it is gone.
  The thorns' leaves hide the sides where they touch and would show holes when bent: those wait.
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
  (`-PdustCost`). No particle types are signed up (found in part 2: Minecraft puts every picture in `textures/particle` on its
  particle sheet by itself). `BlowingDust` (part 2) and `DevilDust` (part 4) feed it. Ground is asked by block (the flats' soils, open to the sky), so the
  client needs no biome and `land flats` shows it too.
- `weather/TumbleweedEntity` (built), `weather/DustDevilEntity`: plain entities, `noSave`, sent out by `weather/DrylandsWeather` (a server tick, the bees'
  `HiveBees` pattern). The server decides a devil's path and age; funnel, dust and screen are the client's. The player's tug
  is added on their own side (a player moves himself); the server only forgives the fall.
- `client/DustScreen`: a layer under Minecraft's camera overlays, as the mud's (`SavannaMudClient`).
- Part 5: `LilySway` opened to any plant that can say how tall and how stiff it is (as built: its 48 at once stays for the flowers, the tufts counted apart).

**Tests by part** (6 servers, only these categories): 1 `ground`, `worldgen`, `legs`; 2 unit tests (the cap, the thinning, the
same wind on both sides); 3 `ground` (rolls with the wind, hops a step, opens on ticks 11 and 19, never saved, the ground round a player kept stocked) and a
build check that every item our loot lists name exists; 4 `ground` (4 seconds to full, never an ant or an animal moved, the screen's dust
past the edges at every window shape); 5 `land`.

## Part 1, as built (2026-12-13, `claude/drylands-wind`)

**The wind** (`worldgen/DrylandsWind`): from the east, wandering up to 35 degrees either way over minutes; a gust and its lull take about
14 seconds, as on the page; half as strong at night. Worked out from the world's clock alone, so every screen and the server have the same
wind with nothing sent. Nothing moves by it yet: parts 2 to 5 read it.

**The dust piles** (`block/ground/DustDriftBlock`, item "Dust Pile", Neon's four models; `worldgen/DustDrifts` the rule,
`DustDriftFeature` laying it): 1 to 4 layers of 2 pixels on the west side of boulders, fallen or standing dead trees and
one-block steps of the ground, deepest against what they lie behind and thinning to a ragged tongue over 3 blocks. A rock
or trunk always has its dust; a step has it only in stretches, so it does not read as a kerb. Only on the flats'
four bare grounds: not on gold turf, not in a dried pan. Walked through, dug by hand or shovel (a piece a layer), stacked
by hand up to 4, gone when its ground goes. An ant, an animal and the ground reader see open air there.

**Found on the way: a gap.** A boulder's rounded edge and a lying trunk fill only part of their block, so a pile in the next
block stopped up to half a block short of the stone. The dust is now drawn on into the rock's and the trunk's own block till it meets
them (`block/ground/DustFill` the rule, `client/DustAtFootModel`; looks only, drawn into the chunk once, nothing per frame).

**More boulders:** `BoulderFeature.MORE_ON_FLATS`, fading in over the flats' 40-block edge.

**At the seams:** a pile reaches over a chunk's edge, so each chunk lays its own columns and the 3 columns downwind of it;
whichever chunk is made first, the same dust comes out (tested in two orders).

**Counted on real new land** (seed 424242, 512 by 512 blocks round -4944, -5152): a boulder in 1 chunk of 7.3; dust on 4.3% of
the flats, a little over half of it along steps, a third behind boulders, the rest by dead trees; 89% of the ground open (Neon's
card: 85 to 92%). The first try had a boulder in 1 chunk of 4.8, as nine in ten find room on open ground (the plains: fewer).

**My picks:** the dust keeps off the gold grass and the dried pans; steps have it only in stretches; a standing dead tree has a little too;
piles do not grow, move or wear away.

**How to look:** `/antcolonies land flats 8` (a superflat world is fine) lays the flats with boulders and dust; `/antcolonies land boulder` and
`/antcolonies land leadwood trunk` lay one with its dust, on flats ground. In new land: seed `424242`, `/tp -4948 75 -5158`.
Offline: `python tools/land_shot.py` now draws boulders, dead trees and the dust at their feet; `DustDriftsTest` writes a scene for
`node tools/block_shot.js`.

**Tests:** `DrylandsWindTest`, `DustDriftsTest` (400 boulders as new land makes them); `dustLiesBehindTheRocksWhicheverChunkIsFirst`
(`ground`; it fails when a chunk leaves out its neighbour's share). Film `tools/film/dust_drifts_look.film` waits.

**Not checked:** the dust drawn into the rock's own block has been looked at offline only, not in the game itself (no films yet).

## Part 2, as built (2026-12-13, `claude/drylands-blowing-dust`)

Neon's page, number for number (option F: its speeds, sizes, colours, lives and how often each comes), in three pieces of code:

- `client/dust/DustBits`: every bit in the air as plain numbers, 2,000 at most, 60 of them kept for feet; how each moves and the card it is drawn as.
- `client/dust/BlowingDust`: what comes up where. **Streamers** wind along the ground, climb a block and pour off three. **Banners** come off the
  far edge of a boulder's top, a lying trunk, the lip of a step and any pile two layers deep. **Grains and crumbs** hop and stop
  against a wall; **grit** runs between them. **Feet:** each step of a player or of an animal at least 0.85 blocks wide
  (buffalo, lion, hippo and the like), bigger for a bigger one or a sprint.
- `client/dust/DustClouds`: each tick and each frame. One batch, far to near, hiding nothing behind it, after Minecraft's own particles.

**Where:** bare flats ground and the dried pans' clay, open to the sky; boughs and grass are looked through, a roof stops it.
Asked of the blocks round the player (`LevelDustGround`, each column read again every 2 to 4 seconds), so `/antcolonies land flats`
has it too. Over gold grass it settles within a block or two.

**How thick:** as on the page close by, then thinning: streamers full to 16 blocks and gone at 40, banners 14 and 28, grains 12 and 22
(too small to see farther). About 600 bits in a lull and 1,700 in the fullest gust. Streamers past 12 blocks are drawn with half as many ribbons, each a third bigger.

**When:** by the one wind, so a lull is nearly still; half as strong at night. None in the rain (what is in the air settles in seconds),
half on Minecraft's Particles setting Decreased, none on Minimal.

**My picks:** it blows over the dried pans too; nothing of it nearer than half a block to your eye (a ribbon would fill the screen); no
dust indoors or under any roof.

**What it costs:** the arithmetic alone, at the fullest gust: 0.17 ms a frame and 0.07 ms a tick (measured outside the game). What the
graphics card adds needs the game window: `./gradlew runClient -PdustCost` prints both every 600 frames, `[blowing dust]`.

**How to look:** `/antcolonies land flats 8`, then `/antcolonies land boulder`, and stand a minute: a gust and its lull take about 14 seconds. In new land: seed
`424242`, `/tp -4948 75 -5158`. Offline: `BlowingDustTest` blows dust over part 1's scene (or any in `DUST_SCENE`) and writes it at a lull and in a gust for
`node tools/block_shot.js`, which now draws see-through cards; held beside Neon's page at the same gust, it matches.

**Tests:** `BlowingDustTest` (as thick as the page at a lull and a gust, thinning out, the most, the step and the wall, the grass, the rain, feet);
`dustLiesBehindTheRocksWhicheverChunkIsFirst` (`ground`) now also reads that land as the dust does: boulders, a trunk lying and
standing, piles, a bough, a roof, a dried pan. Film `tools/film/blowing_dust_look.film` waits.

**Not checked:** it has not been drawn in the running game yet, only offline (no films, by your word).

## Part 3, as built (2026-12-13, `claude/drylands-tumbleweeds`)

**What you see.** Tumbleweeds all over the flats' bare ground, three in four gold and one in four silver (one about every 30 seconds until the same evening: "Tumbleweeds made common" below). It rolls with the gusts (0.8 blocks a second in a lull, 3.6 in a gust), bounces,
hops a step of the ground, and lies trembling against a boulder, a dead trunk or a wall for 3 to 10 seconds until a gust lifts it round the side.

**What you can do.** Right-click opens it over a second. Hitting it (an arrow or a snowball too) breaks it for 1 or 2 sticks and the find is lost. Flint and steel, a
fire charge, a burning arrow or a fire lights it: it rolls on burning for 4 seconds and is gone; nothing else catches. Water and rain put it out.

**What it gives (the user's own list, 2026-12-13): 1 to 3 sticks and always exactly one find.**

| Find | How many | Gold one | Silver one |
|---|---|---|---|
| Savanna seeds and pods (impala lily, sun daisy, lion's ear, camel thorn, the shepherd's tree's seedling) | 1 to 2 | 14% | 5.4% |
| String | 1 to 3 | 12% | 4.6% |
| Bones | 1 to 2 | 10% | 3.9% |
| Feathers | 1 to 3 | 10% | 3.9% |
| Arrows | 2 to 5 | 8% | 3.1% |
| Leather | 1 to 2 | 8% | 3.1% |
| **Iron ingots** | 1 to 2 | **10%** | 20% |
| Gold nuggets | 3 to 9 | 6% | 12% |
| Wind charges | 1 to 3 | 6% | 12% |
| Bottles o' enchanting | 1 to 2 | 4% | 8% |
| Emerald | 1 | 4% | 8% |
| Ender pearl | 1 | 3% | 6% |
| Name tag | 1 | 1.5% | 3% |
| Saddle | 1 | 1% | 2% |
| Enchanted book | 1 | 1% | 2% |
| **Diamond** | 1 | **1%** | 2% |
| Golden apple | 1 | 0.4% | 0.8% |
| **Netherite ingot** | 1 | **0.1%** | 0.2% |

The lists are `data/antcolonies/loot_table/gameplay/tumbleweed.json` and `tumbleweed_silver.json`, weights of 1000: change a number there, and the number in
`TumbleweedTests.theirFindsAreAsLikelyAsTheListSays`. The shepherd's tree's seedling joined the seeds and pods on 2026-12-14 (their share as it was); the tsamma melon's seeds and the devil's
claw's pod joined them the same day (`claude/red-thornveld-finds`), the share again as it was. Someone who does nothing but chase them opens very roughly 700 in an hour: about 9 diamonds, one netherite ingot and 130 iron ingots (before they were made common at most 120 came past: 1.5 diamonds).

**In code.** `weather/TumbleweedEntity`: a plain entity, not a mob, never saved, pushing nobody; its own motion by the page's numbers (gravity 12.5, speed 0.25 + 3.4 of the gust),
the wind from `DrylandsWind`, or one of its own (`blow`: the tests now, a dust devil's pull in part 4). `weather/DrylandsWeather`: a look once a second, one set off 54 to 62 blocks
upwind of a player off bare flats ground (Minecraft draws one to about 55), or from half as far on where that player is not looking. `client/TumbleweedRenderer`: rolled by the distance it went about its
middle, squashed as it lands; drawn by GeckoLib's own drawing, as its boxes are lace. Its straw, twigs and dust are part 2's bits (`BlowingDust.straw`, `puffs`).
`/antcolonies land tumbleweed [silver]` sends one from ten blocks east of you; `/summon antcolonies:tumbleweed ~ ~ ~ {silver:1b}`.

**My picks:** the chime and a few sparks at one of the six rarest finds; a creative player's blow gives no sticks, opening gives its find in creative too; one that is 90 seconds old,
or was held for 45, goes as soon as nobody looks its way, 3 minutes at most; water carries them slowly; Neon's red one (`tumbleweed_copper.png`) not taken, it is for the thornveld.

**Checked:** four tests (`TumbleweedTests`, `ground`): rolling, the step, the ramp, the boulder and the dead tree, none ever inside a block; opened on its ticks 11 and 19, broken, burnt; 40,000 draws of
each list, and every loot list of the mod is one the game could read; where and how many set off. **Not seen yet:** one drawn in the running game (film `tumbleweeds_look` waits for the user's word).

## Tumbleweeds made common (2026-12-13, `claude/tumbleweeds-common`)

The user, after the first look in a new world: "i didnt see any tumble weeds ... I want them common as like a main staple".

**Why there were none.** Not a drawing fault: the way they were sent. Each set off 54 to 62 blocks upwind of where the player stood and rolled down one lane for half a minute; whoever
had walked or flown on by then met none. Worked out beside the game (the same wind, the same speeds): standing still no tumbleweed was in view within 40 blocks for 77% of the time, walking 98%, flying 99%. The user was flying.

**Now.** All the flats' bare ground within 72 blocks of a player is kept stocked, one to about every 16 blocks, day and night, whichever way he goes (`DrylandsWeather.stock`: 48 spots round him tried
each second; one comes up where none is within 16 blocks and nobody would notice: behind his back, or 56 blocks off and more). About 50 round a player on the open pan, about 3 in view within 40 blocks,
standing, walking or flying; in view none for 1% of the time at most, 8% at a creative sprint. They still roll by the wind's gusts, so at night they are slower, and while it rains they barely move. Rules gone: the chance by the
gust, the most near one player, the lane, fewer at night, none in the rain.

**How common they are is one number:** `DrylandsWeather.APART` (16; 14 a quarter more, 20 a third fewer).

**What it costs:** about 0.02 ms a tumbleweed a tick, 1 ms for 50, measured in a test once warmed up. Their drawing (70 boxes each, about 12 in view) is not measured.

## Part 4, as built (2026-12-13, `claude/drylands-dust-devils-53c2af`)

**What you see.** On a clear day between 10:00 and 16:00 a dust devil rises on the flats' open pan about two or three times a day near you, 10 to 34 blocks
upwind and 5 to 24 to the side, so most go past a few blocks off; 2 near one player at most, each there for 16 to 24 seconds. It begins as a low eddy of brown dust, the
funnel grows out of it from the ground up in 4 seconds, 7 to 10 blocks high, and goes off with the wind at 1 to 2 blocks a second, weaving a little. At its end the foot thins
first, then the rest, in about 2 seconds. A low rush of wind swells as it comes near.

**What it does.** A tumbleweed is drawn in, lifted about a block (as on the page) and flung out, 5 to 7 blocks from where it was in the tests. Dropped items whirl round at up to about 3 blocks high for about 2 seconds, then are thrown out
and lie where they fall, about 8 blocks from where they were: it can scatter a dead player's things. An arrow, snowball or other thrown thing in flight is turned a little. A player is tugged round it, at most 1.7 blocks a second (a walk is 4.3: you can always walk out), jumps
about twice as high near its middle and takes no hurt from a fall inside it. **Nothing else is touched: no ant, no termite, no animal, no monster.** Nothing under a roof feels it (glass counts as one).

**Inside it** dust closes in over the screen in 3.5 seconds and clears in 2.5, by the page: a thin sunlit haze, Neon's ragged rim creeping inward, streaks of grit whipping across. The hotbar stays on top of it. Spectators get it too.

**In code.**
- `weather/DevilWind`: its life and its wind as plain numbers, used by the server and by each player's computer, so only its place, age and size are sent.
- `weather/DustDevilEntity`: a plain entity, never saved; its way, and what its wind does to tumbleweeds (`TumbleweedEntity.whirled`), items and thrown things. A player's fall is only forgiven here.
- `weather/DrylandsWeather`: `devilChance`, `sendDevil` beside the tumbleweeds'.
- `client/dust/DustDevil`: what is drawn, by the page's own code: 280 faces, each ring fading by itself, and up to about 370 bits of dust at the page's size (460 for the biggest), in `DustBits` and the one sorted
  batch of `DustClouds`, within the 2,000. With devils near, the bits they need are kept free for them, 1,000 at most. Neon's exported funnel model and its clips stay unused.
- `client/dust/DustDevils` (the tug, the light), `DustDevilSound`, `DustScreen` (the layer under Minecraft's camera overlays).
- `tools/dust_devil_sheath.py`: the funnel's picture as the page itself makes it, 16 by 16 dots like a block's; the pack's is another, finer one, made for the model.

**My picks, to say no to:**
- Sizes from 0.8 to 1.25 of the page's.
- It goes round boulders, dead trees and steps over a block high, keeps to the bare ground, and dies down early where no open ground is left ahead or when rain comes.
- The wind's sound (the one Minecraft plays when you glide), low, heard to 24 blocks. Not in the plan.
- A player flying in creative, riding, or in spectator is not tugged.
- A fall into it from high up is forgiven too.
- On Minecraft's Particles setting Minimal the dust goes but the funnel stays, as it pulls.
- Farther than 22 blocks off it has half as many bits, each a third bigger; side by side they look the same.
- Left out: on the page a devil brushing the dead leadwood tears bark off it.

**How to look:** by day on `/antcolonies land flats 8`, then `/antcolonies land devil`: one rises 14 blocks east of you and comes for you (any ground, any hour, not in rain). By themselves: `/time set 4000` on the
flats and wait up to 5 minutes. One to order: `/summon antcolonies:dust_devil ~ ~ ~ {size:1.2f,ticks:480,age:80,way:90f}` (`age` in ticks, 80 full; `way` as a player's facing). `/antcolonies land tumbleweed` first gives it something to fling.

**Checked offline beside Neon's page** at 1, 2, 3, 4.5, 12 seconds and dying, same camera and floor: the same height, width, colours and foot, 364 bits of dust on the page and 369 in ours; and the screen's dust at 30, 60 and
100%. `DustDevilTest` writes the scenes (`savanna/build/dust_devil_*.json`, for `node tools/block_shot.js`, which now keeps cards in the game's own order with `"ordered"`) and the screens (`dust_screen_*.png`).

**Tests:** `DustDevilTest` (4 seconds to full, the foot going first, two of the biggest in the fullest gust under the 2,000, the rim past the edges of 12 window shapes at every thickness, a player who can always walk out and never hangs in the
air); `DustDevilTests` (`ground`, 3: what it moves and that nothing alive is even pushed, round a boulder and never far over the grass, the hours, the count, two at most, never saved).

**What it costs:** two of the biggest at once: 0.06 ms a frame for both funnels, and 0.17 ms a tick to move a thousand bits (measured outside the game). What the graphics card adds was not measured: `./gradlew runClient -PdustCost` prints it.

**Not seen yet:** one drawn in the running game (film `tools/film/dust_devil_look.film` waits for the user's word). So not seen: its look against the game's own fog and light, how smoothly it goes between ticks, how the tug feels, and how loud the wind is.

## Part 5, as built (2026-12-13, `claude/drylands-grass-bends`)

Our grass (gold, green, lush, short, tall and clipped), the lilies and the woodland flowers bend round a dust devil as it passes, and a tumbleweed bows the tufts it rolls over. Then they stand still
again, part of the ground's one drawing, at no cost. Looks only, on each player's own computer. By the page's own numbers, as its "Sweep Tree & Grass" button shows them.

- **In a dust devil's wind** (`weather/DevilWind.bend`): within 3.4 blocks of it as it starts, 9 at its full height, round it and a little outward, whipping 3 times a second. A tuft goes up to 64 degrees over, a river lily
  about 26, an impala lily about 12 (inside Neon's own ranges for them). Straws tear loose close to its middle and whirl up, one a tick at most (the page's count, in grass this thick, would fill the air).
- **Under a tumbleweed:** the tufts it touches bow up to 34 degrees the way it rolls, and swing up behind it (my pick; the page's go round its tumbleweeds).
- **How a tuft bends:** its foot stays, its tip goes the furthest. Its faces are cut in two halfway up while it bends, so it bows; both halves of tall grass go as one.
- **`client/LilySway` is now for every plant that sways** (`block/SwayingPlant`: how tall, how wide, how stiff). What blows is a `client/PlantWind`; today that is a dust devil, and the land's gusts (`DrylandsWind`) can be one more
  later with nothing rebuilt (the user's "not for now").
- **Cheap by batching:** a plant that starts or stops bending has its piece of land drawn again, so the plants round a wind are looked for, 1.5 blocks ahead of it, and put back, only twice a second, all at once.
- 48 flowers at once as before; tufts counted apart, 500 at most (the plan's 48 would be a fifth of one devil's ring in thick grass; a tuft is 8 faces where a lily is hundreds).
- Only under the open sky, within 32 blocks of you, fading out from 26. In still air, rain or a roof's shelter nothing moves.
- **Left as they were:** players and animals do not bend the grass (not asked for; it can be switched on). Tree leaves wait for the corkwood, the first drylands tree with leaves.

**How often you will see it:** a dust devil lives on the bare pan, with about 5 clipped tufts a chunk, and turns back at the grass; its wind reaches 9 blocks past the edge. So in play the gold grass bends mostly along the flats' rim, and
under tumbleweeds. To see it properly:

**How to look:** on gold grass (or `/antcolonies land dry 5`), `/antcolonies land devil`: one rises 14 blocks east of you and comes through the grass. `/antcolonies land tumbleweed` for the other.

**Checked offline** on a field grown by new land's own rule, by the code the game runs: `references/deadwood_flats/grass_bends.png`. 224 tufts moving at once at most; every one upright again within 8 seconds of its end.

**Tests:** `GrassInWindTest` (round and outward, stronger nearer, nothing past its reach; laid and up again; a tumbleweed's way; the drawing time), `LilySpringTest` (two more: both flowers in a dust devil, a cut face the same face
till it bends), `ClosedWorldsTest` (below). Game tests: `ground` and the lilies, 26 of 26.

**What it costs:** 291 bent tufts, the thickest ring there is, 0.5 to 0.9 ms a frame (measured outside the game; only while a devil is in thick grass near you). Not measured: the land drawn again twice a second, and the graphics card.
`./gradlew runClient -PlilyCost` prints it ("[plant sway]").

**Not seen yet:** it in the running game (film `tools/film/grass_bends_look.film` waits for the user's word). What only the game can show: whether a tuft blinks for a moment as it starts or stops.

**Found with it and fixed (BUGS 658):** leaving a world kept it in memory till the game was closed (the dust devils' and tumbleweeds' lists, and the bees').

## Unsure, said plainly

- What the dust costs on your graphics card (see part 2's "What it costs").
- Whether 16 blocks of full thickness is enough out in 700 blocks of open pan: for your eye.
- At full, the page's screen dust hides nearly everything but the middle. That is approved and lasts seconds; it may feel long if a devil
  follows the same way you walk.
