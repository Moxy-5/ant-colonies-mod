# The highland: the rocky steppe's land sculpted again (planned 2026-12-17; step 1 built offline; nothing in the game yet)

The user: the rocky steppe's kopjes are great, "it was just how the land was made"; "maybe have full water falls we would
need to gradually raise it higher"; of the page, "that looks beautiful and I love your ideas those are perfect".

**Read with:** the artifact "Sculpt the highland" (`node tools/drylands/highland/build.js`; the rule is
`tools/drylands/highland/highland.js`), Neon's card `docs/handoff/rocky_steppe_river_groves.md` (on `neon/studio`,
`3cdb92ef`), `docs/plans/rocky-steppe.md` (the steppe as it is in the game).

## What the user picked

| Question | Pick |
|---|---|
| The kopjes and their spacing | Stay exactly as they are ("The kopjes are great"); one that would stand by the river moves aside |
| The land | Rises gradually, higher than Neon's 12 blocks, with full waterfalls; the climb spread out |
| The land in between | **Broken ledges**: gold grass benches with low granite ledges through them, rockier the higher you go |
| The extras | All four: rivers born at a kopje, a hollow behind one big waterfall, falls heard before they are seen, rainbows in the spray |
| Our own caves | **A few big ones, with small hollows in between**; their own ecosystem comes later |

Heights, falls, width and spread below are the page's settings the user looked at, my picks until the user says
otherwise: 32 up, falls of 10 with two cascades of 2 below each, the river 11 wide.

## What it is

The gold plain climbs almost unseen, about one block in 21, breaking into ledges and bare granite as it goes. On top
lies the kopjes' country. A clear turquoise river crosses it: long calm pools, then the whole river drops ten blocks off
a granite lip into a gorge, steps down two small cascades, runs out shallow, and comes to the next brink. Neon's five
trees stand along it, each in its place. Behind some falls and in the gorge walls are hollows, and a few times in a big
highland, a cave you can get lost in.

## Neon's card against this plan

Kept as Neon made it: the trees and their zones, the water's colour, the foam and spray, `wet_granite` and the river
bed, the basking rocks, no lichen on the ground, the oasis where the river ends on dry plains and the merge into the
savanna's river on wet land, few corkwoods, the river's line (Minecraft's own unmoved weirdness at zero).
Changed by the user's picks: the rise (12 to 32), the falls (2-block steps to whole falls), the climb (1 in 32 to 1 in 21).

## The rule for the land

1. **The rise.** How much steppe lies round a spot, a soft disc 576 blocks in radius. So each steppe is the top of its
   own hill, and the climb begins outside it, in the land before it. Measured on four seeds (2026-12-17): a typical big
   steppe stands 32 high, most 25 to 38, the largest 46; a small one about 15. The climb is 1 in 21 in the middle, 1 in 14
   for its steepest tenth, 1 in 10 at the very worst.
   *Replaces the page's first rule* (inland and dryness averaged), which the same check found wrong away from the page's
   own steppe: a typical steppe only 19 high, and the deadwood flats lifted into hills.
2. **The ledges.** On the way up, benches and granite ledges about 3 high, ragged, giving out every so often into an easy
   ramp, so nobody is ever shut out.
3. **The river.** It holds its level, drops whole at a ledge, and its gorge grows shallow till the next. Its level comes
   from the land at the nearest point of its own middle line, so every chunk works it out alone and no seam can show.
4. **The caves** are cut by the same kind of rule (below).

## How it goes into the game (checked in the files, 2026-12-17)

- **The rise** joins the land's height (`tools/flat_savannas/flat_offset.py`) as a density function of our own in Java,
  worked out on a wide 32-block grid, kept, and drawn smooth between, so its cost is small.
- **The ledges, gorges and caves** are cut block by block. Minecraft's `overworld/caves/noodle` is the one part of the
  land's shape that stands outside the blurring between points and is joined by "whichever is less", so it can cut, never
  add, at the size of one block. The mod already owns that file (`flat_caves.py`). So the land is raised smooth and cut down.
  Why it matters: kopjes, trees, herds and animals ask Minecraft for the ground before it is made, and they will all get
  the true answer, gorge and all. No second place that judges the ground.
- **The water** is set after, still: pools as whole water blocks, falls as falling water, none of it told to flow, so new
  land stays quiet.
- **`steppe_river`**, Neon's river biome, is chosen beside the steppe in `worldgen/SavannaRegion`.

## The caves

- **Where.** Doors in the gorge walls at the water's edge, so you find them by following the river.
- **Small hollows:** in the walls about every 60 blocks of gorge, 3 to 8 deep, daylight all the way in. Behind about one
  great fall in three, a hollow you reach by walking through the water.
- **Big caves:** one to about every big highland, two in the largest, never near each other. A door in the gorge or behind
  a fall; a passage down; a hall about 30 across and 14 high with a lake (and often a spring falling into it); a skylight letting the sunbeams we already have
  down into it; two or three side galleries; a second way out on top among the rocks; and a stream that leaves it by
  bursting out of the cliff into the gorge.
- **The room there is, said plainly:** a gorge is at most about 14 deep, so a hall cannot lie level with the river under a
  thick roof. The halls go **down**: the floor 10 to 15 under the river, the roof at least 8 thick (6 over the spring's alcove).
- **Kept for the ecosystem later:** each cave has four kinds of place, lit, dim, wet and dark, named in one rule
  (`CavePlace`), so plants and animals can be put in by place. Nothing living goes in now.
- Neon's caverns stay as the shallow ones under the steppe, clear of the gorges and the big caves.

## The steps (each one seen and tested before the next)

1. **The shape finished, offline (built 2026-12-17, "Step 1, as built" below; waiting for the user's look).** The new rise on the page; the river's small closed rings made into highland lakes;
   stray water and crowded falls cured; the springs at kopjes, the endings, the hollows and one big cave to walk into.
   Then measured on the four seeds: falls, gorges, kopjes moved, caves to a highland. *The user looks before any game code.*
2. **The climb (built 2026-12-17, "Step 2, as built").** The rise and the ledges in the game, the ground's look going rockier upward, the lichen off the ground.
3. **The river (built 2026-12-17, "Step 3, as built").** The gorge, the pools, the falls, the springs, lakes and endings, `steppe_river`; kopjes and caverns clear of it.
4. **The caves (built 2026-12-17, "Step 4, as built").** Hollows, the ones behind falls, the big caves.
5. **Neon's five trees (built 2026-12-17, "Step 5, as built")**, grown and placed by their zones, with the waterberry to eat.
6. **The falls alive (built 2026-12-17, "Step 6, as built").** Foam, spray, rainbows with the sun behind you, and the sound: a far rumble first, then the roar.
   Free-licence recordings, credited.
7. **The small plants**: quiver aloe, spear torch, ferns, reeds. **On hold (the user, 2026-12-17):** Neon's shapes from the river page were built as blocks and turned
   down before any game test ("pretty ugly"); taken out of the game, the user rebuilds them later. Do not remake them unasked. The code (blocks, growing, where they
   stand along the rivers, tests not run) is kept on the branch `claude/highland-small-plants`; only the looks need replacing.
8. **The check.** A new world walked, the time new land takes, the frames at a fall, animals at the gorge.

## Step 1, as built (2026-12-17, offline only)

`highland.js` (the land and rivers), `caves.js` (the caves), `real.js` (a real land's climate from its seed), `check.js`
(`node tools/drylands/highland/check.js [seed x z]`, the checks below), the page with three real highlands to pick from.

- **The river is traced as lines now**, each stretch with its own level. Every closed ring
  becomes **a highland lake** in the ring's roomiest place, up to 88 across with bays, deeper in the middle (the user,
  2026-12-17: "turn the river loops into lakes"; a ring is up to 1,400 blocks round, one or two a highland, so step 3
  must trace a line that far to know it for a ring; none on low dry land). It ends on the dry plain in an oasis
  about 35 across. On wet land its level steps down as the land sinks; how it meets the savanna's own river at 63 is
  step 3's. Where two arms lie side by side at different heights, rock stands between them.
- **The rise** keeps only the steppe's own disc: pressing it down again by the humidity made slopes of 1 in 5.
- **The water's edge is level with the water** (95 percent of it), so a player can wade out and animals can drink; a full
  block's step, as first made, cannot be climbed out of in Minecraft.
- **Springs:** 2 to 8 streams born at a kopje's foot on each piece of land, none on the one low land.
- **Measured on 13 pieces of highland, 1,280 blocks across, four seeds:** 1 to 4 big caves each; the halls 10 to 16 under
  the river; 52 to 88 small hollows; up to 7 behind falls. In every big cave a flood of steps from the river's side
  reaches the hall, the side rooms and the way out on top; no water without a floor and walls. On the page a walker went
  in from the river to the hall of all 8 big caves of the three lands. Every piece has at least one stream bursting
  from a cliff; 21 of the 25 caves have one, the others find no cliff for it.
- **For step 4:** the page picks big caves by the best spot in each 640 by 640 blocks, kept 380 apart, knowing the whole
  land at once. The game needs the same choice from a few chunks alone, so this part must change form there.
- **Not shown on the page:** rainbows, sounds, rock figs.

## Step 2, as built (2026-12-17, `claude/highland-sculpt`: the climb in the game)

- The land's own height recipe has the rise in it (`worldgen/Highland`, the page's rule held to it by `HighlandTest`): a steppe's
  middle stands about 15 to 40 over the plain, and the land round it climbs to it. The ledges, about 3 high, are cut block by
  block. Everything that asks for the ground gets the new one. The ground goes rockier upward; lichen is off the open ground.
- New land only. Measured against the saved land on three seeds: never lower anywhere, the steppe 4 to 31 higher, other lands up to
  26 higher where they lie beside a steppe. The way up can be walked everywhere, a block at a time (`HighlandTests`).
- Found on the way: the biomes of our structures were read at height 80, which is inside the highest steppe now, where
  Minecraft has its cave biomes; read at 128 since (`SavannaSpawn.SAMPLE_Y`).
- Not on an Amplified world.

## Step 3, as built (2026-12-17)

- **Where:** along the line Minecraft's own river would take, had the dry land not ended it (`worldgen/HighlandRivers`, the page's
  `Rivers` and `block`; change it there first, then `node tools/drylands/highland/golden.js`; `HighlandRiversTest` holds the two
  together). A river is traced whole from wherever it is first met, so every chunk finds the same one. Rings up to 1,600 blocks
  round hold a lake; under 200 blocks long there is none; a dry gap up to 80 is crossed.
- **What:** pools that hold their level, falls of 10 (and small ones of 2) in one drop, a gorge that grows shallow till the next fall. It runs
  into the savanna's river, or a forest's, where one begins within 80 blocks of its end; else it ends in a broad pool.
- **Cut by a digger of its own** (`worldgen/SteppeRiverCarver`) at the stage Minecraft digs caves, before any plant, tree or
  animal is laid. Holes and caves within 14 blocks under it are filled. The water is put as it would come to rest, so nothing
  has to flow when the land loads: a fall's lip is rock with water one deep over it, the fall is falling water.
- **Its biome, `antcolonies:steppe_river`** (Neon's water colours), only where the water stands over 62, put there with the water. No
  animal lives in it yet, and no monster spawns there.
- **Neon's two blocks:** wet granite (lips, spray, rocks in the stream) and the steppe riverbed.
- **Kept off it:** kopjes (28 blocks from their edge), caverns, pans, the lone baobabs. A kopje in the way moves aside, as the table
  above says: to the nearest free place up to 48 blocks off (the distance is my pick), as far from its group's others as the spacing the user picked asks; one with no
  room there is left out. (First built as "left out": that lost 68 kopjes on three seeds, and tore holes in their spacing. Now 8.)
- **Measured:** 0.5 to 0.75 ms a chunk to find, about 3 ms to cut one. On three seeds no still water beside air, also where
  chunks meet (`theHighlandsRiversHoldTheirWater`); and on real new worlds run two minutes on a server with no player, seeds 1 and
  20261106, the river lay still but for 3 blocks of water trickling at one bank.
- My pick: a narrow strip of green grass stands along parts of the bank, as the dry ground is not laid in the river's own biome.
- **The rivers born at a kopje** (`worldgen/KopjeSpring` the rule, `KopjeSpringPiece` lays it): a spring pool at the rock's foot and a
  stream one deep, always down, into the river's highest reach nearby; one spring a reach, at the kopje nearest it that stands.
  Worked out whole with its kopje, so every chunk lays its own part. 12 on three seeds, streams of 104 to 251 blocks, no open side.
- **What it costs:** planning a group of kopjes 69 ms on average, 520 at most (31 before the rivers; 221 before it was made lighter).
- **A bug that ate the memory, found by the tests and fixed before any commit:** where a river ran on over a dry gap, the spot
  where the search gave up was counted as a crossing a billion blocks off, and the river was laid all the way there
  (`HighlandRiversTest.aRiverEndsWhereItsLandDoes`).
- Foam, spray, rainbows and sound are step 6, the hollow behind a fall step 4.

## Step 4, as built (2026-12-17)

- **The rule** is `worldgen/HighlandCaves`, held to the page's `caves.js` block by block (`HighlandCavesTest`: 138 caves, 76,697 blocks, none
  different). `HighlandCaveStructure` is asked by every chunk near a river; `HighlandCavePiece` lays the cave. Change the page first.
- **How many:** 4, 3 and 2 big caves on three seeds (7040 by 7040 blocks each), 6 of the 9 with a stream that bursts out of the cliff into the
  gorge; hollows in the walls, some behind falls. About 0.1 to 0.3 ms a chunk of new land, the longest 109 ms.
- **Kept clear:** kopjes (6 blocks off their rock), pans, Neon's caverns, the lone baobabs. Minecraft's own caves opened into none looked at; its
  ores and a few dripstones are in the walls.
- **To find one:** `/antcolonies land cave` names the nearest big cave within 3000 blocks. Seed 1: its door at 844 66 1065, its hall at 888, 1037.
- **Found on the way and fixed:** at a river's mouth water stood beside air; the column beside the upper water counted as plain land, a block
  low. It is a bank now, the leak test looks at a mouth as well, and the spot (819, 64, 1055 on seed 1) was looked at again in a real world.
- **Left for later:** the four kinds of place (lit, dim, wet, dark) get their names with the ecosystem. No `.film`: the film world is flat and has
  no highland.
- Tests: `theHighlandsCavesHoldTogether` (`worldgen`): every big cave walkable from its door to its hall, rooms and way out, no leak.

## Step 5, as built (2026-12-17)

- **The shapes** are Neon's (`tree/river/RiverTreeShape`; change one on Neon's page `references/rocky_steppe/river_groves_pass2_studio.html` first,
  then `node tools/river_trees_golden.js`): river willow, waterberry, wild olive, river bushwillow, fever tree, each in two forms, an old one and a dead
  one. `RiverTreeShapeTest` holds 240 of them to the page block for block, and checks they are sound at every age. Shared with the steppe's trees:
  `tree/cube/CubeBrush`, and `tree/cube/RockRoots` (the fig's roots, now the waterberry's too).
- **Their places** (`worldgen/RiverGroves` the rule, `RiverGroveStructure`): waterberries by the falls, fever trees by broad water, willows over calm
  water leaning out over it, bushwillows on the banks, olives up on the rims. 9 blocks apart by the water, 14 on the rims. One in 7 is young. They keep off kopjes,
  pans, springs' streams and thin cave roofs.
- **Changed from our page:** it looked for broad water only 10 blocks out, where a tree on the bank never sees the river's middle, so no fever tree grew
  on three seeds. Now 18 out. And Neon's order of rank holds: where two are too near, a waterberry stands before a fever tree, and both before the rest.
- **Measured** round the biggest fall of three seeds (656 by 656 blocks each): 116, 167 and 103 trees; waterberries 5, 8 and 4, fever trees 1, 23 and 5. 2 to 3 ms a
  chunk of new land, the longest 869. A real new world (seed 1, -184, -7672) looked at from above: every kind there, no wood in the water.
- **The waterberry's berries:** a hand on a fruiting leaf block takes 1 to 3, ripe again in time (my picks); food 2, eaten fast (Neon's).
- **In the tree book** like the steppe's trees: they grow from seedlings, stand for good, fall when cut through. No termite food. No animal's home in them yet.
- `/antcolonies land river_willow|waterberry|wild_olive|river_bushwillow|fever_tree [form_a|form_b|ancient|dead|seedling|young] [number]`.
- Tests `RiverTreeTests` (`trees`), `theHighlandsRiversHaveTheirTrees` (`worldgen`). Film `river_trees_look` waits for the user's word.

## Step 6, as built (2026-12-17)

- **Finding the falls:** each player's own computer looks one chunk a tick over, round and round within 6 chunks, for the feet of falling water (`client/dust/LevelFalls`):
  a drop of 2 or more, in the drylands or the highland's river (the biome tag `living_falls`). A fall a player makes there comes alive too. Nothing runs on the server.
- **Foam and spray** (`client/dust/FallsAir` the rule, `client/FallParticle`, Neon's pictures) by the approved page's own numbers: about 4 puffs to a foot of a great fall, rising about 6
  blocks, 1 to a cascade's. Froth and rings drift on the pool as far as the page's foam lay. Whole within 26 blocks, gone at 72; 480 puffs and 160 of froth at most; by the
  Particles setting. Neon's dapples of light on the bed (`cascade_caustic`) left out (my pick: hidden under the froth).
- **The rainbow** (`client/dust/FallBow`): the real rule, a ring 42 degrees round the point straight opposite the sun, seen only where a fall of 5 or more has its mist in
  the open. So it needs the sun behind you, goes along as you walk, and is low at noon, seen looking down from the brink. None in rain. **Added (my pick):** a pale moonbow on
  clear nights round the full moon, as at the Victoria Falls.
- **The sound** (`tools/falls_sounds.py`, two CC0 recordings, credited beside the files): the rumble from 96 blocks, the roar from 50, and within 18 the rush all round both
  ears. Great falls thunder, cascades hardly. The volume is the Ambient slider. Chosen by their pictures: the user's ear has the last word.
- Tests: `FallsAirTest` (counts, the sound's evenness, the bow's angle and when it shows; 300 feet cost the bow 0.14 ms a tick), `aFallIsFoundFromItsWater` (`ground`). The drawing cost is not
  measured in the running game. Film `highland_falls_look` waits for the user's word.

## Step 6 rebuilt from Neon's page (2026-12-18, `claude/falls-rebuild`)

The user: the falls in the game look nothing like Neon's. Found: step 6 used Neon's pictures but a rule of our own highland page, about a tenth of Neon's foam, sliding in a
straight line and fading from its first tick. Rebuilt from Neon's page itself (`references/rocky_steppe/rocky_steppe_river_studio.html` in Neon's folder, `buildCascadeFX`;
not yet saved to git there, asked in `docs/HANDOFF.md`).

- **The rule** (`client/dust/FallsAir`, its `Part`s): at every foot of a cascade, up at once, the page's own numbers: 8 puffs of foam, 3 of mist, 5 drops, 3 patches of
  froth and 2 rings on the pool, one beat of froth at the lip; each lives as long as on the page. One number for a fall's size, `Foot.power` (1 at a drop of 2, about 2.2 at
  10, my pick: the page knows only drops of 2): half as many again of foam, mist, drops and froth, and all of it leaps further, rises higher and is bigger. `Foot.edge`
  (the page's `edgeFactor`): a wide fall is strongest in its middle. One cap, 1,500 of everything; the small parts are seen within 16 blocks, gone at 44.
- **The motion** (`client/FallParticle`, one particle for every part, the page's formulas with its seconds as 20 ticks): foam bursts up and out of the foot, the air
  slows it, it settles back onto the water swelling, whole for most of its life; mist rises behind it; drops hop out as little cubes, white and turquoise; froth and
  rings lie flat and drift down the pool; the lip's froth lies on the water just before the brink.
- **The light streaks** down the falling water: Neon's falling-water picture with only its light columns kept, slid down the open face of Minecraft's own water (0.9 a
  block of the fall's height, at the page's 1.45 blocks a second, faster on a great fall).
- **New pictures** Neon's exporter left out, painted by the page's formulas: `python tools/falls_pictures.py` (the two drops, the lip, the streaks).
- **Left out:** the dapples of light on the bed. Minecraft draws the water's top before particles, so anything drawn under it afterwards is hidden from above; they
  would have to be part of the bed's own blocks. The rainbow and the sounds are as they were.
- **Counted** (`FallsAirTest.theFootHoldsThePagesBank`): a cascade 4 wide holds about 114 pieces at once (was about 5), a great fall 10 wide about 421 (was about 40); the
  rule costs 0.09 ms a tick at 400 feet. The drawing cost in the running game is not measured; film `highland_falls_look` waits for the user's word.
- A fall is still counted from 2 blocks of falling water, which is a step of 3 in the land: a step of 2 has only one falling block and stays plain.

## What it meets (to check in its step)

- **Old worlds:** new land only, with a step where it meets land made before. A new world is best.
- **The deadwood flats** beside a steppe are lifted at that side (a tenth of them by 20 blocks or more). The dried pans
  need level ground: step 2 measures it, and the rise is held off the flats if pans get lost.
- **Animals at the edges:** routes round falls and ledges; nothing lays herds, burrows or nests in a gorge (step 3).
- **Water life:** crocodiles, hippos and fish take to rivers. My pick: none in the highland river at first, except as
  drinking water for the herds.
- **Caves and Minecraft's own:** `CaveRoof` keeps Minecraft's caves 12 blocks under a savanna's ground; ours open on purpose.
  Water Minecraft itself puts in caves under the raised land is not checked yet (step 2).
- **Monsters** spawn in the big caves' dark parts as in any cave (my pick); the hollows are lit.
- **No termites:** no mounds here, and the new trees' dead wood is not termite food until Termites 2.0.
- **Large Biomes** worlds, and other mods that change the same land files, are not checked.

## Tests

`worldgen` and `ground` for steps 2 to 4 (the same land whichever chunk is made first; the river never runs uphill; no
water without a floor and walls; a way up every ledge; roofs at least 8 thick; kopjes clear of the river), `trees` for
step 5. The land's rule in Java held to the page's by a build check, as the kopjes are: change the page first.

## The bigger steppes (2026-12-17, offline only; the look and the map agreed; the plan is `docs/plans/whole-steppes.md`)

The user: "i simply want it to be its own rocky biome with its own river", about 750 blocks across, rare; the look on "The rocky steppe's own look" ("that look amazing").
The map: `node tools/drylands/highland/map.js` (`references/rocky_steppe/steppe_map.html`, the artifact "Map of the bigger steppes"), the rule `steppes.js` beside it.

- **Why today's steppe came in scraps:** it is cut out of the dry land, which itself comes in patches mostly 500 to 700 wide; a whole 750 block land fits in a patch at
  1 or 2 places in 100. So no tuning of the climate numbers can give it. The steppe has to stand over the lands, at a place chosen for it.
- **The rule:** one place to a square of 2,048 blocks at most, where a whole round land fits in savanna, the drier the better, little of the savanna's river in it, the
  flats spared; its river runs on Minecraft's own river line, born by one edge, through it and on as itself till it meets the savanna's river (else a pool).
  The rise is smooth, whole 260 inside the edge, gone 430 outside, down to nothing at the savanna's river and the sea; no ledge outside the steppe.
- **Measured, four seeds, 12,800 blocks square each:** 21 steppes, 650 to 800 across, 3 to 9 percent of the savanna (today 4 to 10 in scraps); 20 of 21 rivers reach the
  savanna's, beyond the steppe 8 to 820 blocks (8 of the 20 under 110: there the savanna's river lies at the steppe's foot). On the user's map 86 percent of today's ledged land and 77
  percent of the steppe river are outside the steppe. The offline map agrees with the saved world's biomes at 98.8 percent of its spots.
- **To settle in the plan:** how the game names the biome at a chosen place (the world's weirdness is already our own function, `Drylands.RiversEnd`: a place's steppe could
  be told through it), the dryness inside a steppe, the kopjes and caverns by the new edge, the steepest climb (1 in 8 at the worst spot).
