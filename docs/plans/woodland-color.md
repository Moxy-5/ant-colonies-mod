# More colour for the woodland: Neon's ten plants into the game (planned 2026-12-07; steps 1 to 3 built)

The user (2026-12-07): "in preparation of adding the bees it's time to add a lot more color to the woodland ... the only
interactions with these new plants will be the impala and bees when I add them ... plan this out in a way it won't take
5 hours". Neon made and the user approved two plant packs on `neon/studio` the same day; this page puts them in the game.

## What Neon handed over (both cards approved by the user, on `neon/studio`, not merged)

- **Four flowers** (`docs/handoff/woodland_flowers.md`, commit `ddafdb64`): `sodom_apple` (purple stars, yellow poison
  apples), `lions_ear` (tall orange spires), `sun_daisy` (low pink-coral daisies), `african_lily` (blue globes, likes
  shade). Five forms each (one leans away from a wall), stages, `nectar` 0 to 3, a young and a sprout look. **Their data
  files have the lilies' own layout** (`outlines`, `perches`, `guards`, `facing` per form): `LilyShape` reads them as they
  are. Items: `sodom_apple`, `sodom_apple_seeds`, `lions_ear_seeds`, `sun_daisy_seeds`, `african_lily_rhizome`.
- **Four bushes** (`docs/handoff/woodland_plants.md`, commit `73aeeb91`): `woodland_bush` (plain green, cream flowers),
  `natal_plum` (white flowers, red plums), `kei_apple` (yellow fruit, some fallen under it), `popcorn_cassia` (yellow and
  black flower candles). Three forms each, about 2 blocks tall and 3 wide, the raisin bush's craft. **Their data files are
  not in the raisin bush's layout** (per-stage `outlines` and a `guards` list, as the lilies have, plus `flower_perches`,
  `fruit_perches`, `hides`, `climbs`), so the new code reads Neon's layout; the raisin bush and its reader stay as they are.
- **Two odd ones** (same card): `blue_nile_lotus` (floats on still water in pans, opens by day, shuts at dusk) and
  `horned_melon` (a low vine 2 blocks wide with orange spiky melons). Neon gave them no `_guard` block state; Claude adds
  one (the guards are invisible).
- 15 items in all (fruit, seeds, two rhizomes), each with its icon and item model.

## What is in, what is out (the user's scope)

- **In:** the ten plants in the game (their stages, growing from a sprout, seeds to plant, fruit to pick, the flowers'
  sway and wall-leaning forms, nectar filling each morning on open flowers), new land growing them in the woodland, the
  `/antcolonies bush` command for each.
- **Kept ready, unused:** the perches (flower, fruit, pad) are read from the files so the bees and the impala can use them
  later; nothing visits them yet.
- **Out for now:** hares hiding in the bushes, insects hiding and climbing in them, termites eating burned ones, warthogs
  and tortoises at fallen fruit, slowing thorns (Neon's card suggests all of these; the user: only the impala and the bees,
  later). The raisin bush keeps everything it does today.

## Why it took hours before, and what this plan does instead

From the notes (my reading, not timed): each plant went through its own looks pages and picks, a film matched to the
page, its own classes and tests, and Neon's exports twice stopped the whole mod loading, found late (BUGS 531, 562).

1. **The looks are done.** The user approved them in Neon's studio: no look pages, no picks, no offline stage.
2. **Neon's files are checked before any code** (step 1), so a fault in an export costs minutes, not an evening.
3. **Two families, one class each, a table of species.** The flowers are one block class on the lilies' base
   (`GrownLilyBlock`, `LilyShape`, `LilyRoom`, `LilySway`); the bushes one class with the raisin bush's picking and fire.
   A plant is a row in a table (its stages and how long each lasts, its fruit, its seed, soft or stiff). The two lilies'
   own classes are not touched.
4. **Only Neon's files are taken** (`git checkout neon/studio -- <paths>`), not the whole studio branch (elephant, locust,
   bees and the rest wait for their own sessions; taken whole, those files merge clean later).
5. **Tests that loop over species:** one data check for every plant's files, a few game tests run for each species.
   Each step runs only `land`; the full run (every 3 steps) runs in the background while the user plays.
6. **One film, at the end** (step 3, a walk through new woodland), cameras checked against the scene first.
7. **One session, steps one after another:** parallel sessions would fight over the same registry, item and language
   files and over the PC's test servers.

## The steps

**Step 1, take and check (small).** Take both packs' files from `neon/studio` (models, block states, textures, data,
items, the two `tools/*.js` generators, the cards). Run Neon's `node tools/woodland_flowers.js verify` and
`node tools/woodland_plants.js verify` here; add the four flowers to `LilyModelsTest`'s list and write the bushes' check
(every block state names a model that exists, every model's textures exist, every form's outlines and guards in range,
the flowers' `facing` on the leaning form). Nothing registered yet, so nothing changes in play. Any fault: a note in
`docs/HANDOFF.md` for Neon, or a fix here if it is a file slip.

**Step 2, the eight in the game (the big one).**
- Flowers: one class (`block/lily/WildflowerBlock`, my pick of name) on `GrownLilyBlock`, its stages from its row, the
  shared young block for young and sprout, nectar refilled each morning on open stages (the river lily's rule moved into
  the shared base, its behaviour unchanged). Sway: each flower takes one of the two feels already approved in the game,
  the river lily's soft one (lion's ear, sun daisy, African lily) or the impala lily's stiff one (sodom apple); Neon's
  per-plant numbers not used (fewer tuning numbers; my pick). `LilySway` asks the block for its feel instead of naming the
  two lilies. Seeds and the rhizome plant a sprout; sprout to young to grown on random ticks, the wall-leaning form taken
  by a wall (`LilyRoom`). Sodom apples picked in fruit: eaten, a short poison (they are poisonous; my pick).
- Bushes: one class (`block/bush/ThicketBushBlock`, my pick), guards and outlines read from Neon's layout, the raisin
  bush's round, picking (natal plum, kei apple), seeds and fire (burned, sprouting again) shared with it where the code
  allows without changing the raisin bush. Woodland bush and popcorn cassia have no fruit.
- `/antcolonies bush <plant> <stage> [form] [facing]` for all eight, `sprout` and `young` among the stages as for the
  lilies.
- Tests (`land`): each species planted, grown a round, broken for its seed, picked; a flower against a wall takes its
  leaning form; a cow walks round a bush (the raisin test, run for every bush).

**Step 3, new land grows them (then the full run).**
- **Flowers:** drifts of 2 to 5 of one kind, never an even sprinkle (Neon's card): sodom apple and sun daisy in open
  sunny grass, lion's ear in open grass and round mounds' feet, African lily in shade under big tree crowns and near
  pans. **The two lilies join the same placing** (river lily by water, impala lily on open dry ground), which is the
  lilies' own step 3 done at the same time (`docs/plans/lilies-and-moth.md`).
- **Bushes:** thicket clumps of 3 to 6 touching bushes (woodland bush about half, natal plum a fifth, kei apple and
  popcorn cassia about a sixth each) with open grass between, more in a ring 14 to 20 out from mounds and at big trees'
  crown edges (the raisin bush's spot finder), never on water, mud or a mound.
- All marked woodland (in `TreeLands` or their own placing, as `docs/plans/dry-savanna.md` asks) so the dry savanna
  step leaves them in the woodland band.
- **Checks from the game side:** the bushes are walls to routes (their guards), so clumps keep off river banks, pans'
  rings, mounds' foraging holes and the warthogs' burrows, and a gap of at least 3 blocks is left in every clump line
  (animals and the player get through); the flowers are walk-through. Measured as the raisin bush was: new land's speed,
  frame time in thick woodland, and how many flowers stand within 16 blocks (each one there is drawn live by `LilySway`,
  not baked: if dozens stand near, the breeze goes to the nearest few and the rest stand still until brushed).
- **Balance notes for later:** how many open flowers a hive's foragers can reach, and how many fruiting bushes an impala
  herd's range holds (today about 32 raisin bushes), written down for the bees and impala steps.
- One film, a walk through new woodland at ground height and from above. Then the full run, in the background.

**Step 4, the lotus and the melon (small, each its own code).**
- Lotus: placed from its rhizome on still water (as a lily pad is), pad, bud and open stages, open from sunrise to dusk
  by the day clock (shut at night), guards on the water round it; new land puts 2 to 5 on pans.
- Melon: a flat vine with guards round it, sprout to ripe, 2 to 3 melons picked (it goes back to vine), slices from a
  melon; new land puts 1 or 2 in sunny open grass near pans.
- Tests (`land`) as in step 2.
- **No breeze (the user, 2026-12-08: "thats what shaders are for and its just unnecessary gpu load"):** `LilySway`'s
  breeze is taken out, and with it the plants kept live round the camera (every swaying plant within 16 blocks drawn
  each frame and left out of its chunk's mesh). A plant stays in its chunk's mesh, still and free, and goes live only
  while a body pushes it and it springs back, then back into the mesh once settled (my pick: the push and the pollen puff
  stay, as they cost nothing until something walks through; say so in the report so the user can drop them too). The
  reeds' push (`PlantPushClient`) has no breeze and is untouched. Measured after: the frame over the thick field
  (`tools/film/woodland_field.film`, 0.74 ms with the breeze) and how often chunk sections are rebuilt as a herd walks
  through flowers.

**Step 2, as built (2026-12-07, `claude/woodland-color`).**
- **One table, not eight classes:** `block/plant/WoodlandPlant` is a row a plant: its stages and their days, its open
  stages (nectar), its fruit stages and counts, its seedy stages (three seeds broken), its fruit and seed items, its
  sprout and young days, its sway feel and its petal colour. Everything else is shared code: `WoodlandFlowerBlock` (the
  four flowers) and `WoodlandBushBlock` (the four bushes) on the lilies' base `GrownLilyBlock`, their stage a property
  made from the row (`StageProperty`). Names differ from the plan's guesses (`WildflowerBlock`, `ThicketBushBlock`).
- **The lilies' base asks questions instead of naming the two lilies:** its sprout and young blocks and their days, its
  seed, whether the young rest in the dry season, whether it leans from walls, whether it sways and which feel, what a
  brush shakes off (`GrownLilyBlock`). `LilyYoungBlock` serves all ten plants; the bushes' young take three forms
  (`WoodlandBushYoungBlock`). The two lilies answer as before: their days, dry-season rule and wall-leaning are
  unchanged (their tests run).
- **Bushes read through the lilies' shape reader** (`LilyShape`: Neon's bush data has the lilies' layout, not the raisin
  bush's), three forms, any turn, no sway nor wall-leaning; every block of a bush a wall to routes and walked into slowly
  (the raisin bush's rule shared, `RaisinBushBlock.slow`); the raisin bush itself untouched.
- **The rounds (my picks, about 9 to 12 days, as the lilies'):** sodom apple leafy 4, buds 1, flowering 3, fruiting 3;
  lion's ear leafy 4, buds 1, early 2, full 3, seed 2; sun daisy leafy 3, buds 1, flowering 4, seed 2; African lily leafy
  4, buds 1, flowering 4, pods 2; woodland bush leafy 6, flowers 3; natal plum and kei apple leafy 3, flowers 2, green 2,
  ripe 2, ripe_half 1; popcorn cassia leafy 4, buds 1, flowering 3, pods 2; a burned bush sprouts again in about 8. A
  flower's sprout is young in about 2 to 3 days and grown in 3 to 4 more; a bush's in 3 and 6. No leafy plant flowers in
  the dry season (the shared `Seasons`, always the rains today), nor does a burned bush sprout.
- **Nectar** as the river lily's: full as a flower opens, kept while it stays open, filled again each morning, none once
  it closes (bushes keep none yet: nothing drinks; the bees step adds it if wanted).
- **Fruit (my picks):** a fruiting sodom apple gives 3 sodom apples (1 food, 5 s of poison), a ripe natal plum 4 plums
  (eaten fast, as raisin berries), a ripe kei apple 4 kei apples (3 food), a half-eaten one 2; picked, the plant is
  leafy again. `ripe_half` waits for the impala's bites (no bites counted yet).
- **Fire:** a flower, grown or young, burns to its sprout of the same form and turn (as the river lily); a bush is
  top-killed (`burned`, its guards kept, its fruit gone) and sprouts again as a young bush of its form
  (`block/plant/WoodlandPlants.fireBeside`).
- **Seeds:** eight items (`sodom_apple_seeds`, `lions_ear_seeds`, `sun_daisy_seeds`, `african_lily_rhizome`,
  `woodland_bush_seeds`, `natal_plum_seeds`, `kei_apple_seeds`, `popcorn_cassia_seeds`, `WoodlandSeedItem`) plant a
  sprout on grass or dirt; broken plants drop their seed (three in seed or pods) and a bush a stick or two.
- **Sway:** `client/LilySway` wraps every plant on the lilies' base that sways (found by its block, not by name); the
  sodom apple takes the impala lily's stiff feel, the other three flowers the river lily's soft one; a brush puffs pollen
  and dust of the flower's own colour.
- **Command:** `/antcolonies bush <plant> <stage> [form] [facing]`, stages `sprout`, `young` and the plant's own.
- **Tests:** `WoodlandPlantTests` (`land`, 6): every form standing in its guards, broken whole; every round's days and
  nectar, the dry season; picking and the poison; a seed to a grown plant; fire; the command's every stage.
- **Not done here (on purpose):** the lilies' and these plants' placing in new land (step 3), the lotus and melon
  (step 4); the impala's bites and the bees' sips.

**Step 3, as built (2026-12-07, `claude/woodland-color`).**
- **One feature a chunk** (`worldgen/WoodlandPlantFeature`, signed up in every savanna, `woodland_plants`, laid after
  the raisin bushes, trees and mounds): nothing in a chunk where new land digs a spider's or warthog's burrow or lays a
  dry wallow (all three laid after the plants and needing their ground clear). Every plant whole in its chunk (its root
  a block in from the chunk's sides), at a grown stage of its round picked by the days each stage lasts (a drift shows
  several), now and then young (12 %) or a sprout (6 %).
- **Woodland** is one question, `TreeLands.woodland` (today the savanna's dry land, `MudSites.dryLand`: everything but
  the floodplain); the dry savanna step changes only that line, so its fade leaves these plants in the woodland band.
- **Thickets (my picks):** one woodland chunk in 3 has an open thicket of 3 to 6 bushes within 6 of its middle, each
  within 4.3 of another (crowns touching or a block apart), mixed half woodland bush, a fifth natal plum, kei apple and
  popcorn cassia a sixth each; a termite mound's ring (14 to 20 out, the raisin bush's) crossing the chunk has 2 to 4
  half the time, a big tree's crown edge 1 to 3 four times in 10. Every bush on level plain soil (its 9 columns at one
  height on grass, coarse dirt or dirt), 3 free blocks from water, mud, sand and any bush of another clump (the raisin
  bush's included, found by their roots so young ones count); like every plant here, never within 14 of a mound place
  nor 5 of a big tree's foot (the raisin bush's kept area). So a herd or the player always gets past a clump and round a pan's ring.
- **Flower drifts:** 2 to 5 of one kind each within 2.9 of another, never a sprinkle; an open drift in 8 woodland
  chunks in 10 (sun daisy 40 %, sodom apple and lion's ear 30 % each); lion's ear in a mound's ring half the time; the
  African lily under a big tree's crown (6 in 10) and on damp ground 2 to 8 from water (4 in 10 of chunks with water).
  Flowers keep a block from water, mud and sand; each asks `LilyRoom.chooseNew`, so one by a wall leans away from it.
- **The lilies' own step 3 with it** (`docs/plans/lilies-and-moth.md`): a river lily patch of 4 to 12 in one savanna
  chunk in 4 with water near (any savanna, the floodplain too), on grass within the corm's reach of still or slow water
  (`RiverLilyBlock.WATER_REACH`), each within 2.3 of another, the one-sided form leaning over the water, nectar full when
  in flower; impala lilies alone or in twos in one open-savanna chunk in 5, on level ground (sand too) at least 8 from
  water.
- **`/antcolonies bush woodland field <chunks>`** lays the feature's rule over the chunks round you, every column
  taken as woodland (flat test land: no river lilies without water, no mound or tree groups without mounds or trees).
- **Test** `newLandLaysThicketsDriftsAndLiliesByTheirRules` (`land`): three passes over nine chunks of a test field
  with a water channel, sand and mud: every plant whole, bushes on level grass with no wet within 4, flowers none within
  1, river lilies by water, impala lilies none within 8, clumps 6 apart, everything laid found, some of every kind.
- **Measured** (the film `tools/film/woodland_field.film`, `-PlilyCost`; the flight `tools/flight.sh 8675309 150`):
  - **New land's speed:** the same flight with and without the plants (150 s east at 10.9 blocks a second, view 12):
    the land in view made 84 % on average with them, 85 % without; the server's tick 3.7 ms on average (worst 126)
    with them, 3.2 (worst 100) without; no stalls either way. One run each, so a gap this small may be chance.
  - **What new land laid on that flight:** 783 savanna chunks, 202 thickets (624 bushes, about one bush a woodland
    chunk), 586 flower drifts (1,984 flowers, about 3 a woodland chunk), 23 river lily patches (140 lilies), 157 impala
    lilies; the raisin bushes beside them unchanged (678 without, 671 with).
  - **Frames:** the film's flat land, 25 by 25 chunks laid by the command (2,634 plants, every column woodland, so
    denser than new land): the middle frame 0.74 ms with the plants, 0.77 without. The swaying flowers: 6 to 12 drawn
    live round the camera, 1 to 4 in sight, 0.06 to 0.16 ms a frame (at most 48 live, `LilySway`); none crowded.
  - **Looks** (the film's pictures, ground height and from above): dark green thickets with open grass between them,
    flowers in small coloured drifts, never a sprinkle.
- **Balance notes for later (from the flight's counts):**
  - **Bees:** a flower is open 4 to 6 days of its 10 to 12 (young ones not), so about a third of the flowers are open
    on any day: a hive in the woodland has about 40 flowers within 32 blocks, about 14 open, and 3 bushes in flower;
    within 64 blocks about 160 and 55. The bees' step picks its foraging reach against these.
  - **Impala:** a herd's range (48 blocks round home, about 28 chunks) holds about 28 thicket bushes, of them about 10
    natal plums and kei apples, 2 or 3 ripe at a time; with the raisin bushes' about 5 ripe, about 8 ripe fruit bushes
    a herd can reach. The impala's step 4 (browsing) takes its bites against this.
- **Found after it (2026-12-08, BUGS 607, the user's pictures):** every plant here and both lilies drawn with flat paper-like
  leaves and black tops in the game (two settings Neon's tools put on the wrong level of the model files; the viewer
  showed neither). Fixed in the three tools, the files written again, the build check `CompositePartsTest`, the close
  film `tools/film/plants_cutout.film`. Step 4's lotus and melon come out of the same fixed exporter.
- **No full run** for this step (the user, 2026-12-07: "the full run is unnecessary"); its own test and the `worldgen`
  tests were run.

Rough sizes (a guess, not measured): step 1 under an hour, step 2 the longest, steps 3 and 4 shorter. Each step is
committed and pushed when its `land` run passes, and `C:\Ant Mod` moved to it, so the user can test any step at once.

## How to test (for each step's report)

Creative world, `/antcolonies bush <plant> <stage>`; the seeds from the creative tab; F3 for the facing. Step 3: a new
world, then walk the woodland. Step 4: a pan.
