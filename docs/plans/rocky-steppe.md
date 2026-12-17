# The rocky steppe (planned 2026-12-15, remade to Neon's v2, then to its finished set with the caves; nothing built yet)

**The land itself is being made again (the user, 2026-12-17): `docs/plans/highland.md`. The kopjes, plants and air below stay.**

The user, 2026-12-15: "Lets plan out adding the next biome to the game". This is the last of Neon's four dryland biomes,
the **rocky steppe** (number 3 on Neon's list). Granite country like the Serengeti's kopjes, Matobo, Samburu and Tsavo.
**Remade to Neon's v2 the same day** (the user: "I wasnt happy with the rocky steppe yet so I had neon make the kopjes
and remake the trees"): the kopjes are no longer parked, they are the heart of the land; the low half-block boulders of
v1 are out; the corkwood is remade and a second tree, the red-leaved rock fig, is added; and a third pass of extras
(lichen, the resurrection bush, the fireball lily after rain, rock art, rock gongs, grottos, the air).

**Neon's set is finished (the user, the evening of 2026-12-15):** since the remake Neon added pass 4, the **kopje caverns**
under the steppe (`3abc8dbe`), the **rock-berry shrub** and the caves' **seep-cress** (`62c7afdf`), and took the flat
ring off the fireball lily's bloom. The kopjes, trees, extras and grotto pages did not change.

**Read with:** Neon's card `docs/handoff/rocky_steppe_biome.md` (on `neon/studio`, read to `62c7afdf`),
our `docs/plans/red-thornveld.md` (how the last biome was made; this one reuses most of its parts). **Neon's approved
pages, saved in `references/rocky_steppe/`:** `neon_kopjes_v2_studio.html` (the six kopjes), `neon_trees_v2_studio.html`
(corkwood and rock fig), `neon_wonders_and_grotto_studio.html` (the extras and the grotto),
`neon_kopje_caverns_studio.html` (the caves), `neon_eco_plants_studio.html` (the berry shrub and the cress), and from v1 still
`neon_ground_and_boulders.html` (its ground only; its boulders are superseded) and `neon_plants.html`. The map
`references/drylands/rocky_steppe_map.png` (the steppe in purple, four seeds).

## No termites here (the user, 2026-12-14)

The same rule as the thornveld: no mounds, so no Matabele either, and nothing of the termites changes. The steppe
goes into `#antcolonies:drylands`, which `no_mounds_yet` already holds, so that takes no new line. The corkwood's and
the rock fig's dead wood and fallen branches **stay off the food list** until Termites 2.0 (noted for Astra below).

## What it is

Sun-warmed stony ground with granite just under the dust, broken by **kopjes**: islands of piled granite rising out
of the plain, from 7-block tors to 15-block hero kopjes with dens under overhangs, split clefts you can walk through,
terraces holding rainwater pools, and red-leaved rock figs perched on top with pale roots poured down the rock. Orange
aloe torches stand on sunny ledges, striped sansevieria fans in the shade, silvery grass in the gravel, coppery
corkwoods lean beside the rocks, and now and then a lone baobab stands on bare rock. After rain the land wakes: the
resurrection bushes turn green, the pools fill, scarlet fireball lilies burst open on the runoff at the kopjes' feet.
It is open, bright and hard underfoot, the stony opposite of the red thornveld's thickets.

**Real, and why it fits:** the Serengeti's kopjes (Moru, Gol, Simba) are exactly this: granite inselbergs standing in
the grass plain in loose groups, with rock figs in their clefts, gnamma pools on top, San and Maasai rock art in their
shelters and the Moru rock gong, a slab struck for centuries. Lions really do lie up on them.

## Neon's v2 against what we have (checked 2026-12-15)

| Part | State |
|---|---|
| `steppe_grit`, its 4 ragged edge pictures; `bedrock_pavement` (plain and lichen) | Ready, unchanged. Ours: the grit's soil ramps and tags, its place in `GroundEdgeModel`'s order; the pavement is stone, not soil |
| **The six kopjes** (`worldgen/rocky_steppe_kopjes.json`): tors `BALANCING_TOR` 8 tall, `SPLIT_CLEFT_TOR` 7, `TERRACE_OVERHANG` 8 (14 to 16 across); hero kopjes `CASTLE_KOPJE` 15, `SENTINEL_PROMONTORY` 14, `WHALEBACK_CROWN` 12 (24 to 26 across) | **Shapes as data** (lumps, carves, pools, soil pockets), but the block rule (when a cell is a slab, a stair or a wall) is written only in words in the JSON and in code on the page (`generateKopjeBlocks`). Ported from the page's code and matched block for block, as the shepherd's tree was. **Only Minecraft's own blocks:** packed mud skirt, dripstone block body, andesite crowns, tuff in the shade and the streaks, cobblestone accents, their slabs, stairs and walls, real water. No placement numbers: ours, "The kopjes' spacing" below |
| v1's four low boulders (`rocky_steppe_boulders.json`) | **Superseded** (Neon's card: no half-block boulders on the kopjes; the apron is Minecraft rubble and our cobbles). My pick: none of our half-block boulders in the steppe, so the rock reads as one kind |
| Aloe, sansevieria, silver Bushman grass | Ready; Neon fixed their composite models for our `CompositePartsTest`. Aloe in flower is heavy, checked in a crowd in step 3 |
| **Corkwood v2** (6.5 to 9.5 blocks, full-block trunk, 12 px collars, 8 px limbs on our `acacia_limb` loader; sapling, young, bottle-fork, leaning rock-clinger, ancient, dead snag) | Blocks ready. **The shape only on the page** (`addCorkwood`); `corkwood_specs.json` gives sizes only. Ported and matched cube for cube |
| **Red-leaved rock fig** (*Ficus ingens*; cliff-hugger and ancient; emerald leaves, copper new flush, hanging drapes, pale cliff roots; `rock_fig_fruit`) | Blocks ready, on our `acacia_limb` loader. **The shape only on the page** (`addRockFig`), and its cliff roots are **placed by hand** for each scene there: in the game they need a rule that follows the real rock face (step 4) |
| Pass 3: `granite_lichen` (3 tones, clings like glow lichen), `resurrection_bush` (dry, waking, alive), `kopje_rain_lily` (and its bulb), `kopje_rock_art` (4 pictures), `kopje_rock_gong` (3 pitches), grotto kit (`rock_fig_cave_root`, `grotto_fern`, `grotto_moss`, `kopje_salt_vein` and its salt), 5 particles | Models, pictures and a spec (`data/antcolonies/rocky_steppe/wonders_and_ambience_spec.json`); **no behaviour and no sounds**: all ours. The grotto's own shape is only words (6 to 12 blocks deep, 1 to 2 skylights, a seep pool) |
| Pass 4, the caves: `travertine_rimstone` (and slab), `wet_travertine`, `kopje_salt_pillar`, `kopje_salt_crust`, `cave_seep_curtain`, `seep_cress` | Models, pictures, a spec of three chambers (`data/antcolonies/rocky_steppe/kopje_caverns_spec.json`). **The chambers' shapes are only words and the page's scenes**: ours to make, step 7 |
| `kopje_berry_shrub` (leafy, flowering, fruiting) and its `kopje_berry` | Ready; behaviour ours. A row of `block/plant/WoodlandPlant`, as our other berry bushes (step 3) |
| Candelabra euphorbia | Dropped by Neon (read like cactus) |
| Drylands impala lily, rare baobab | Already in the game |

## Where it goes (measured on the four map seeds, offline)

**The rule: deep inland in the gold plains** (Minecraft's continentalness over 0.40, after the thornveld has taken its
hot side). Deep inland is where Minecraft's land stands higher, so the steppe sits on gently rising ground, as
Neon's design and real granite country do. Every rule tried: `node tools/drylands/steppe.js <folder of dumps>`.

| Rule | Share of the drylands | Typical stretch across | Gold plain left | Middle walk from gold plain |
|---|---|---|---|---|
| **Inland past 0.40 (my pick)** | **13%** (12, 17, 11, 11 by seed) | **500** | **48%**, 675 across | 450 blocks |
| Inland past 0.45 | 10% | 460 | 50% | 540 |
| Inland past 0.40, cooler than 0.25 (never touches the thornveld) | 10% | 490 | 51% | 540 |
| The cool side, cooler than 0.10 (the thornveld's mirror) | 14% | 440 | 47% | 420; but a third of its border is land outside the savannas |
| Rugged ground (low erosion) | **impossible**: across every savanna the erosion is 0.20 to 0.37, one band | | | |

Inland past 0.40 lands on Neon's target almost exactly (10 to 12% of the drylands, the gold plains about half). Its
border is 43% gold plain, 20% open woodland, 14% flats and 10% thornveld, so you walk into it from every other dry
land. Its patches lie in the middle of each savanna rather than at its edge. The price: as with the thornveld, **a
small savanna may have none.** `/locate biome` finds it.

## What must change, seen from both sides

1. **One sum for "blocks inside a land".** `Drylands` already has `intoFlats` and `intoThornveld` on one shared
   `blocks(...)` helper. The steppe's number (`intoSteppe`) uses the same helper on the continentalness, so there is
   still only one rule.
2. **The fade is a real 40-block fade** (Neon's standard): the gold turf thins first, then pavements peek through,
   then the kopjes. **No kopje in the fade's outer half**, so none stands cut off at the land's edge.
3. **Everything that reads `#antcolonies:drylands` gets checked** (the grass fields, the boulders, the tree lands,
   two biome modifiers). The steppe must thin the gold grass by its own number and lay none of the plains' boulders.
4. **A kopje is a structure, not a feature.** A feature may write only into the 3 by 3 chunks round its own (BUGS 656).
   A hero kopje is 26 across, and a fig on top spreads its crown beyond that. As a structure (like the lone giant
   trees, `GiantTreeStructure`) Minecraft spaces them evenly, never lets two overlap, and `/locate` finds them.
   The spacing has its own section below.
5. **Kopjes leave ways round.** To animals a kopje is a wall: groups keep open lanes between rocks, and a kopje's root
   goes 2 to 3 blocks into the ground (Neon's rule) so none floats on a slope.
6. **Dark rock grows monsters.** Minecraft spawns zombies and skeletons on any dark solid block, day or night. The dens
   under overhangs and the grottos are dark. Measured in step 2 and step 6 (light under each overhang); my pick if
   they spawn: the deep floor cells get a bottom slab (Minecraft spawns nothing on one) rather than a new rule.
7. **Shade is read from the blocks.** Sansevieria grows only in rock shade, aloes and lichen only in sun. "Shade" is
   one small rule (the north side of a rock, or under an overhang or a crown) and every placer asks it.
8. **Caves and ravines already open on this very land (BUGS 660).** Minecraft's own holes break the surface on savannas
   far inland, about one to 75 by 75 blocks on the gold plains, and the steppe *is* the far inland. Left alone, a kopje
   would stand over a hole and the ground would be pocked (the user, 2026-11-07: "no dips, ravines or caves"). So its
   fix comes first, in step 1. Neon's sinkholes are another thing: made on purpose, few, each with a chamber under it.
9. **The pools are one rule.** Every gnamma pool, on a kopje's terrace or worn into a ground pavement (my addition,
   so grazers that cannot climb have water too), is laid wet or dry; rain fills a dry one with real water and after
   some dry days it dries again. Rain is weather, not season, so reading it does not break the one-season-source
   rule.

## The kopjes' spacing (the user's pick, 2026-12-15: far apart)

The user: "I want them to feel spread out but always at least 1 or 2 in view ... you tell me what feels natural".
Then, after walking the page: "lets do far apart", "what you showed in the simulation for far apart is perfect". **So build
exactly the page's `far apart` layout; change none of its numbers unasked.**
**The page to walk through it:** `references/rocky_steppe/kopje_walk.html` (the artifact "Walk among the kopjes",
made by `node tools/drylands/kopje_walk.js`), Neon's kopjes on a steppe 500 across, at a player's eye height.

**The rule (`far apart` in `tools/drylands/kopje_layout.js`, shared by the page and the measuring):**
- **One group in every 176 by 176 blocks**, at random inside its square but never nearer than 112 to the next group
  (Minecraft's structure grid, spacing 11 chunks, separation 6). No square is left empty.
- **Six groups in ten have a hero kopje** (11 to 15 tall), with 0, 1 or 2 tors round it, mostly 1, 27 to 42 blocks
  off. The others are tors alone, 1 or 2 of them.
- **The tors trail off along one line, the land's grain**, the same for a whole steppe and bent a little a group. Real
  granite breaks along its joints, so real kopjes run in lines; it also hides the grid.
- **No two alike side by side:** each of Neon's six shapes is turned four ways, mirrored, and roughened by its own seed.
- None within 28 blocks of the land's edge.

**Measured** on the steppes of four real maps, 2,500 places a layout (`node tools/drylands/kopje_spacing.js <folder of
dumps>`). In view: half of it clear of the rocks before it and 3 degrees tall or more, so a hero kopje to about 250
blocks and a tor to about 130, at the user's render distance of 16 chunks. Ahead: in what the screen shows, any way you
look.

| Layout | One a square of | One ahead | Two ahead | Two places, turning round | Nearest rock, middle (most) | On a steppe 500 across |
|---|---|---|---|---|---|---|
| **Far apart (the user's pick)** | **176** | **68%** | **28%** | **88%** | **55 (105)** | **4 heroes, 8 tors** |
| A little wider | 144 | 86% | 55% | 99% | 40 (75) | 7, 15 |
| My pick | 128 | 92% | 69% | 100% | 36 (68) | 9, 19 |
| A hero in every group (the plan's first guess) | 128 | 95% | 75% | 100% | 34 (67) | 12, 18 |
| A little closer | 112 | 95% | 74% | 100% | 31 (57) | 10, 20 |
| Close together | 96 | 97% | 80% | 100% | 25 (50) | 11, 26 |

So turning round there is always one in view well inside the land (70 times in 100 at its very edge), and one look in
three straight ahead is open plain. Tried and dropped: a hero in every group at this spacing (79% ahead); the user wants
it as shown. **With about 4 heroes to a steppe, whatever is dealt out a hero at a time is rare** (a grotto in 2 is 2,
art in 4 is 1, caverns in 3 is 1): those shares are looked at again in steps 5 and 7, so a steppe is not left without.
**Not in these numbers:** real land is not
flat as the page is, and a place where the ground will not take a kopje stays empty; counted again in new land in step 2.

## The steps (each one small, seen and tested before the next)

**Step 1, the land and its ground.** First BUGS 660: no cave or ravine of Minecraft's opens on our savannas (the holes
counted before and after on the bug's own flight). Then the biome with Neon's sky (`#64A8F2`), haze (`#EAE0CE`) and dusty olive leaves,
in `#minecraft:is_savanna` and `#antcolonies:drylands` (no mounds). Steppe grit, flat granite pavements (some with
lichen), pebble grit at the margins, the gold turf thinning to pockets, the 40-block fade, cobbles in the fade.
`/antcolonies land steppe 8` lays it round you.
*Look for: does it read as stony ground from far off, is the tan warm, is the fade soft.*

**Step 2, the kopjes.** First Neon's six kopjes are built from the page's own code and compared block for block with
the page. Then the structure ("The kopjes' spacing"), the apron of Minecraft rubble and cobbles, the gnamma pools (wet or dry,
filling with rain), the ground pavements' pools, the soil pockets on the terraces (where figs and aloes will go).
`/antcolonies land kopje <shape>` puts one in front of you.
*Look for: they read as granite in the real Minecraft textures (the page painted look-alikes); you can climb and walk
through them; walking between them feels open.*

**Step 3, the plants and the rock's skin.** Aloes in clumps on sunny ledges and lips, one in a clump in flower;
sansevieria only in shade and in the clefts; silver Bushman grass in gravel pockets; impala lilies on sunny grit;
granite lichen in patches on sunny tops and east and south faces; resurrection bushes in cracks; fireball lily bulbs
on the runoff at a kopje's foot; the rock-berry shrub round the kopjes' feet (a round of leaf, flower and fruit, berries
to pick; hares hide in it, impala eat it). **After rain** (the desert bloom): the bushes wake (dry, waking, alive in about 20 s)
and stay green 1 to 2 days, the lilies bud and bloom 1 to 2 days (nectar flowers for the bees and the moth). A water
bucket wakes a bush too.
*Look for: orange torches against the grey, the dark fans in the shade, the land after rain.*

**Step 4, the trees.** Neon's export checked against the page first. **Corkwood** ported in its stages and matched
cube for cube (`tree/cube/`): on soil beside kopje aprons, leaning off the rock; it stays and grows from a seedling
(`Forest.Tree.stays`, as the shepherd's tree); cut, it falls; a dead snag drops its fallen branches. **Rock fig**
ported the same way, perched on the terraces' soil pockets; **its cliff roots follow the real rock** (my rule: from
the trunk's foot out to the terrace's edge, then down the face, keeping against stone, to the ground or a ledge);
a player's seedling grows on soil or on kopje stone (real: figs root in rock cracks); its fruit an item. **Baobab**
rare on wide bare rock. No umbrella or camel thorns (`TreeLands`), so eagles, bees and tree holes live in the baobabs
and the figs.
*Look for: the copper peel; the fig's red flush and its roots poured down the rock.*

**Step 5, the shelters: grottos, rock art, gongs.** A grotto in about one hero kopje in 2 (some become the caves' doors in step 7): a vaulted chamber 6 to 12
deep with 1 or 2 skylight cracks and a seep pool, rimmed with moss and ferns, a fig's cave roots hanging through the
roof, a salt crust on its walls. Rock art (eland, elephant, giraffe, spiral) on dry sheltered walls in one hero kopje
in 4; a rock gong on a sunny terrace in one in 3, rung by a click in three pitches. The grotto's shape is only words
on Neon's card, so I make it with the kopje's own lumps and carves and show it on a page first.
*Look for: the sunbeam in the grotto; finding a painting; the gong's ring across the rocks.*

**Step 6, the air and the sounds.** The thornveld's (`client/dust/GroveAir`, which asks the blocks): the wind, the
crowns rustling, crickets at dusk, dust off the grit; and Neon's: the midday heat shimmer over hero kopjes, ripples
and dusk midges over the pools, sunbeam motes and drips in the grottos. The gong's ring: a real free-licence rock gong
recording if one can be found, else made from Neon's pitches and partials. **The thermals** (Neon: a gentle lift over
hero kopjes at midday, for eagles and for a player with an elytra) **wait for the user's word**: lifting a player is a
change to how the game plays, not a look.

**Step 7, the caverns (Neon's pass 4; my pick: last, once the land above is right).** The biome `antcolonies:kopje_caverns`
under the steppe, 8 to 40 blocks down, with its turquoise water and cool haze, and in it Neon's three chambers joined by
short dim passages: the sinkhole dome (10 to 16 wide, open to the sky by a hole 4 to 7 across, roots and seep curtains
hanging into the light, a mossy island in a ring of water), the stepped rimstone pools, the salt gallery with its
tusk-worn pillars. **Our own structure, under about one hero group in 3** (one or two to a typical steppe; looked at again when its turn comes), with Minecraft's
own caves kept from breaking into it. You come in by a kopje's grotto or down a sinkhole. The sinkhole is the only hole in
the steppe's ground, rimmed with rock so it shows; land animals' routes keep off it. The dim passages and salt galleries
have monsters at night and by day, as any Minecraft cave; the sunlit domes do not. The chambers' shapes go on a page
first. Planned in full when its turn comes.
*Look for: the light falling into the dome; the steps of blue pools; finding the way in by yourself.*

**Step 8, the check:** what really stands on new land, how fast new land is made and drawn, that no mound is inside,
monsters in the dens and grottos, which animals live there and where they drink, and a Large Biomes map.

**Tests by step** (6 servers, never a full run unless the user asks): 1 `ground`, `worldgen`, `mound`; 2 `ground`,
`land`, `worldgen`; 3 `land`, `bees`; 4 `trees`; 5 `ground`; 6 the build's own checks; 7 `ground`, `worldgen`; 8 a soak. Films wait for the
user's word.

## Step 1, as built (2026-12-15, `claude/rocky-steppe-land`; the user: "Yes, start step 1")

- **No holes (BUGS 660, fixed).** Minecraft's two cave diggers may no longer dig in the first 12 blocks under any savanna
  or its rivers (`worldgen/CaveRoof`; the three files in `data/minecraft/worldgen/configured_carver/`, written by
  `tools/flat_savannas/flat_caves.py`). The caves stay, under a roof. Counted with `python -I tools/land_holes.py <world>`
  on the bug's own flight, the 75,680 savanna columns both worlds have: 7 holes before and none after, beside a natural notch in a hillside that both have (2 of
  the tool's entries). A flight of 308,896 savanna columns over a steppe: 9 entries, the biggest five looked at, all
  river banks, slopes down to the water or flat ground under a fig's leaves, none a cave. New land only.
- **The land.** Biome `antcolonies:rocky_steppe` where this plan put it (`Drylands.STEPPE_INLAND`, `intoSteppe`;
  `SavannaRegion.addLand`): 13.1% of the dry land on the four map seeds, its depth number and its biome agreeing at every one of its 18,878
  cells. Neon's sky and haze. In every tag the thornveld is in, so no mounds.
- **The ground** (`DryGround.steppe`, one noise): steppe grit, flat granite in it (`BedrockPavementBlock`, rock all the way down
  through the soil), small stones along the granite's edges, turf pockets. Deep in: gravel 49%, granite 31% (lichen on
  two blocks in five), small stones 10%, turf 10%. The turf thins over 40 blocks, the first granite about 16 blocks in.
  Gold grass on the turf alone, short and thin; loose stones on 3 of 100 gravel blocks; none of the plains' boulders, no trees.
- **What the plan left unsure: deep inland does NOT stand higher.** Steppe, gold plain and flats all lie at 70 to 71 on
  real land (the savannas' shaping flattens the rise). The steppe is stony, not rising; the kopjes must give it its
  height. Raising it would mean changing the savannas' land shaping: not done, the user's call if wanted.
- **Bare till step 3:** the silver grass, aloes and the rest are later steps, so deep steppe is open ground now. The gold
  plain's raisin bushes, burrows, spiders, herds and pans are here too.
- Tests: `theGoldFadesIntoTheRockySteppeByTheOneRule`, `noCaveOpensInTheSavannasGround` (`ground`), the share and depth in
  `theDrySavannaIsTheBiggerHalfAndItsRiversEnd` (`worldgen`), `RockySteppeTest` (its map:
  `references/drylands/steppe_map.png`). The land fingerprints changed by the biome's name alone, no block moved. New land's rule costs less than the gold
  plain's own (0.05 against 0.5 ms a chunk). Film `rocky_steppe_look` waits for the user's word.

## Step 2, as built (2026-12-15, `claude/rocky-steppe-kopjes`; the user: "Yes, start step 2")

- **Neon's shapes, block for block.** `worldgen/kopje/KopjeShape` is the page's own code in Java, its 30 sample kopjes equal in every block, way
  round and rock (`KopjeShapeTest`; change a shape on Neon's page first, then `node tools/kopje_golden.js`). In Minecraft's own stone: dripstone block, andesite, tuff,
  packed mud, cobblestone. Dripstone and packed mud have no slabs or stairs, so those pieces are andesite (tried beside granite, which stood out as red patches).
- **A way up (mine, not on the page).** Neon's ledges lie 1.5 to 3.5 blocks over each other and a player jumps one, so nothing could be climbed. `Kopje.wayUp` lays the fewest
  fallen blocks that make a ledge reachable: a hero 1 to 25, a tor 0 to 7. One gets to the top of every whaleback and of 39 sentinels in 40, to the castle's terraces
  (6 blocks up at the least) and to its keep in about one in four; a balancing tor's boulder has no stair, so it goes on balancing.
- **In new land** (`Kopjes` the rule, `KopjeStructure`, `KopjePiece`, `KopjePlacer`): the user's "far apart" exactly (a group to every 176 by 176 blocks, six in ten with a hero, tors trailing along one line for the whole world).
  Each foot at the lowest ground round it, its rock 3 blocks down into the soil. On three map seeds, 180 places: 329 kopjes planned, 138 of them past the land's edge or within 28 blocks of it (the page's rule), **186 of
  the other 191 stand** (4 beside a pan, 1 on uneven ground), the nearest two 20.6 apart. So well inside the land it is the page's spacing; the land's ragged edge is emptier. 12 ms a place to plan. Wallows and burrows look at the real ground and
  keep out of the rock themselves; herds and prides are not laid where one stands.
- **On a real world** (seed 20261106, a flight from 2500, -2860): 7 kopjes in the steppe flown over, the first at 2840, 72, -2920; the land made as fast as flown.
- **The ground round a foot:** flat granite with lichen, then small stones, then turf (the page's bands), one to three low heaps of rubble.
- **Rain pools** (`block/ground/RockPoolBlock`, the one rule; `RockPools` the ground's): real water one block deep on a bed of its own; rain fills a whole pool at once, some
  two and a half days without rain dry it; half are full in new land. On the kopjes' terraces, and small ones worn in the flat granite, about one to every 48 by 48 blocks.
- **The dens:** the sky's light is 9 or more on every floor under rock, so no monster spawns or stays there by day.
- **Soil pockets** (steppe grit) lie on the terraces where Neon has them, for step 3's aloes and step 4's figs.
- `/antcolonies land kopje [shape] [number]`; `land steppe <chunks>` stands them too. Tests: `KopjeTests` (`ground`), `KopjeShapeTest`, `KopjeTest`. Pictures of real land without the game: `tools/land_shot.py` with `BLOCK_SHOT_ASSETS` set to Minecraft's own
  unpacked assets. Films `kopjes_look`, `rocky_steppe_look` wait for the user's word. Tests: `ground`, `land` and `worldgen` (6 servers, 375 tests): 8 failed, every one already on the bug list with the same message, in code the step does not touch (BUGS 539, 559, 574, 605, 621, 650, 666).

## Step 3, as built (2026-12-15, `claude/rocky-steppe-plants`; started by the timer the user asked for)

- **Neon's models, taken file by file** from `62c7afdf`, unchanged. The aloe and the sansevieria are two more rows of the one-block plants' table
  (`block/flats/FlatsPlant`); the rest is `block/steppe/` and `registry/SteppeFloraBlocks`. The rock-berry shrub is one block as Neon drew it, so it is no row of `WoodlandPlant` (those are bushes of many blocks).
- **Where they stand** (`worldgen/SteppeFloraFeature`, after the grass; shares my picks), sun and shade by one rule read from the blocks (`RockShade`: no sky over it, or rock two blocks tall within two blocks to the south):
  aloes in clumps of 2 to 4 on sunny lips and in the gravel pockets, at most one of a clump in flower; sansevieria in the shade against rock; silver grass in the pockets and in drifts on the open gravel; berry shrubs in thickets within two blocks of the rock;
  sleeping fireball lilies 3 to 7 blocks out, where the rain runs; dry resurrection bushes in the cracks of the rock and of the flat granite; an impala lily in about one chunk in six;
  lichen on sunny tops and on faces that look east and south, one colour a patch.
- **After rain** (`RainPlantBlock`, one rule for both): rain on a sleeping plant wakes it (each is looked at about once a minute, so the land greens over a minute or two, not all at once); the bush is alive 8 to 12 seconds
  later, the lily buds and opens in 2 to 4 minutes; awake 1 to 2 days, longer while it rains. A bucket of water wakes one too. Under a roof of rock no rain falls, so nothing wakes.
- **Bees and animals:** the aloe, the shrub and the fireball lily in flower are bee food; the moth drinks at the lily. Tortoises and warthogs go to ripe berries as to melons and eat them; an impala grazes at them but leaves them on (it takes no plant it grazes); a
  hare lies up in a shrub that stands on gravel. The player picks 3 berries. Nothing of it is termite food.
- **Aloes flower all year for now:** real ones do in the dry months. Once there are seasons, `Seasons.now` says when a rosette may bud (noted on its row).
- **Measured on real land** (seed 20261106, from 2500, -2860, 882 chunks of steppe): 0.55 ms a chunk; the 105 by 215 blocks round the castle at 2840, -2920 and the sentinel south of it hold 46 aloes, 20 sansevieria, 119 lichens, 158 shrubs, 68 lilies. **An aloe field was counted, not filmed:** 138 faces for one in flower, 78 for a rosette, so those 46 aloes are
  5,000 faces or so, half of what the 158 shrubs are (66 each). The frame cost waits for the film.
- Tests: `SteppeFloraTests` (`land`). Film `steppe_flora_look` waits for the user's word. `land,bees,ground` on 6 servers: 388 of 397 passed the first time; one failure was the step's own (a test that the steppe grows only the gold plain's plants, updated), the rest are tests on the bug list and one new flake (BUGS 672), in code the step does not touch.

## Step 4, as built (2026-12-16, `claude/rocky-steppe-trees`; the user: "Great job go to step 4")

- **Both trees are Neon's pages' code in Java** (`tree/steppe/SteppeTreeShape`), equal cube for cube (`SteppeTreeShapeTest` against `steppe_trees_page.json.gz`). Change a shape on the page first, then `node tools/steppe_trees_golden.js`. Their blocks and files come from
  `python tools/drylands_game.py` (`steppe_trees()`); `registry/SteppeTreeBlocks`. The list of trees made of cubes that the tree book keeps is now one place, `tree/cube/CubeKind.all()` (shepherd's tree, corkwood, rock fig).
- **The corkwood:** one to three at a hero kopje, none to two at a tor, on a patch of gravel 2.5 to 6.5 blocks off the rock. A leaning one leans away from the rock. One in 8 is an old one, one in 8 stands dead and silver with its branches round it, one in 4 is still growing up.
- **The rock fig** stands on the ledges of about a quarter of the tors (a small one) and six in ten heroes (some have two), by a drop, in a pocket of grit.
  **Its roots** (`tree/steppe/FigRoots`) follow the rock that is there: out over the ledge, down the face pressed to the stone, 2 to 9 blocks, ending on ground or a ledge, or where the stone draws back. On level ground it has none. A kopje's trees are worked out from its numbers alone (`worldgen/kopje/KopjeTrees`), so every chunk agrees.
- **A fig never shuts a way up** (found while checking: 20 of the test's 360 kopjes had a trunk across the only path). A place is taken only if a player still climbs as high and reaches at least 85% of the spots; hardly any fig was lost by it.
- **Growing and falling:** from a seedling in about 27 days (a fig's on soil or on kopje stone), then it stays as it is for good, as the shepherd's tree. Cut through, it falls; one on a ledge with no room to lie comes down in pieces, nothing left hanging. Fig leaves drop rock figs to eat.
- **The baobabs** (`worldgen/SteppeBaobabs`, structure `steppe_baobab`): alone on wide flat granite at least 40 blocks inside the land, 28 or more off any kopje; one to about 350 by 350 blocks. No umbrella or camel thorns.
- **Not as the plan's line says:** eagles, bees and tree holes live in the baobabs only. A fig's trunk is one block thick, too thin for a hole or a nest.
- Nothing of either tree is termite food.
- `/antcolonies land corkwood [form_a|form_b|ancient|dead|seedling|young] [number]`, `land rock_fig [cliff_hugger|ancient_fig|seedling|young] [number]` (stand 4 blocks from a ledge's edge, looking at the drop); `land kopje` and `land steppe` stand their trees too.
- **Measured:** 186 kopjes as far apart as before (the nearest two 20.6), with 254 corkwoods and 82 figs; new land from 2500, -2860 (seed 20261106) flown over with no stall. Finding a baobab's place takes 76 ms on average and 808 at most: the slowest part, to look at again in step 8.
- Tests: `SteppeTreeTests` (`trees`), `KopjeTreesTest`, `SteppeTreeShapeTest`, `KopjeTests` (`ground`). `trees,ground,worldgen` on 6 servers: 136 of 138 passed; one was a fault in a new test, one a step 1 test that did not know rain pools; both mended and pass. Film `steppe_trees_look` waits for the user's word; the pictures looked at were drawn without the game.

## Step 5, as built (2026-12-16, `claude/rocky-steppe-shelters`; the user: "Lets go to adding step 5 of the rocke steppe")

- **The grotto** (`worldgen/kopje/Grotto`, numbers only like the rest of a kopje): about one hero kopje in 2 (a castle or whaleback nearly always fits one when picked; a sentinel's thin foot fits one in three). A long low vault, 7 to 14 blocks deep, carved from the kopje's own rock as an egg of rough stone opening at the foot of its face; floor of trodden packed mud, a seep pool sunk a block in it (water on tuff), one skylight shaft up through the roof onto the pool, a second where the floor is still dim. **Every floor cell has daylight 8 or more**, so no monster stays in one by day (worked out with Minecraft's own sky-light rule, every rock cell taken as stopping light; a cell still too dark becomes a step of rock). Its shape was drawn without the game first (`GrottoTest` writes scenes, `tools/block_shot.js` draws them), not put on a page for the user: my pick, as the card only describes it.
- **In it** (`worldgen/kopje/KopjeThings`): seep moss round the pool, maidenhair ferns in its light near the water, salt crust on the shaded walls, and, under a fig standing within 2 of its floor, 1 to 3 of the fig's pale cave roots hanging from the roof (down into the pool when over it). Figs choose a ledge over a grotto first (real: figs root where water seeps).
- **The paintings** (eland most, elephant, giraffe, spiral; Neon's pictures): a third of kopjes of any size (my pick, as the San painted any dry shelter; the balancing tor has no wall for one), a frieze of 1 to 3 panels at a standing person's height on a dry wall of whole rock, sheltered and lit (daylight 9 to 13). They drop nothing.
- **The rock gong** (Neon's slab on two stones): a quarter of kopjes of any size (my pick), on a level terrace a player can reach, at the highest such spot. Struck (a click, a hit or an arrow) it rings low, mid or high, heard 48 blocks off, with rings of sound spreading flat from it (`client/RingParticle`); a sculk sensor hears it. The three notes are made by `tools/rock_gong_sound.py` from Neon's pitches and partials (step 6 may find a real recording).
- **The blocks** (`block/kopje/`, `registry/KopjeBlocks`; Neon's models and pictures taken whole from `neon/studio`): `kopje_rock_art`, `kopje_rock_gong` (a pickaxe takes it), `rock_fig_cave_root` (top, mid, tip worked out from its neighbours; climbable; falls with what it hangs from), `grotto_fern`, `grotto_moss`, `kopje_salt_vein` (on any side, each side a lump of `kopje_mineral_salt`, an item for later). All in the creative tab.
- **Putting it in** (`KopjePlacer`): the chamber cleared (a kopje's foot is the lowest land round it, so the land may rise into it), the floor and pool laid, the land in front of its mouth cut down a block a step for 4 blocks (read under any overhang of the kopje's own rock).
- **Found on the way:** the grotto first stopped the climb up 6 of 40 sentinels (no fallen block was let lie on any column over the grotto, its roof's top too). Now only the chamber itself is kept clear, and a skylight never cuts through a fallen block of the way up. And in the game test a fig's crown over a skylight left a grotto floor at daylight 1 (light dims a step a block below anything that dims it): no tree's wood, leaves or roots now stand over a skylight.
- `/antcolonies land grotto|rock_art|gong [number]`: the first kopje from that number with one (a grotto's mouth turned toward you as far as the numbers allow); `land kopje` says what shelters its kopje has.
- **Measured:** 25 to 35 ms to work out a hero kopje (the grotto about 7 of it; its way up already took about 14).
- Tests: `GrottoTest` (offline), `KopjeTests` (`ground`): `aGrottoIsLitWithItsPoolHeldAndItsMouthOpen`, `paintingsHangOnRockAndAGongRings`, and the old whole-kopje test told about grottos. Film `grotto_look` (`tools/film/grotto_look.film`) waits for the user's word.

## Step 6, as built (2026-12-16, `claude/rocky-steppe-air`; the user: "sounds good go to step 6")

- **The kopjes' air** (`client/dust/SteppeAir` the rule, numbers only and counted offline by `SteppeAirTest`; `LevelSteppe` reads the blocks; `KopjeAir` makes the particles, ticked with the thornveld's air): it asks the blocks, never the biome, on each player's own computer, as thick as wanted near and gone by 28 blocks, by the Particles setting, and only once the steppe's own ground (its grit, flat granite or a rock pool) has been met in the last 5 seconds. Neon's four particles (`kopje_heat_shimmer`, `kopje_pool_ripple`, `kopje_pool_midge`, `kopje_sunbeam_mote`, taken whole from `neon/studio`; `client/KopjeAirParticle`, the ripple a `client/RingParticle` like the gong's):
  - **heat shimmer** rising off a kopje's rock in full sun, Neon's window 10:00 to 15:00, never in rain or under a crown (my pick: off any kopje's sunlit rock, not only a hero's crown, as real rock shimmers wherever the sun bakes it; at most 60 wisps at once);
  - **ripples** on every rock pool and a grotto's seep pool at any hour, more in a gust (at most 24);
  - **midges** in swarms of 6 to 11 dancing over the pools at dusk, Neon's 17:30 to 20:30 (at most 60 midges);
  - **specks** shining in a grotto's sunbeam by day: **held, then built a new way the same day (below, "The grotto's sunbeams, as built").** At first: The rule and Neon's particle are built and counted offline, but the game test showed a skylight cannot be told from the blocks: the first try took the mouth's sunlit floor for one (its specks would have floated up the kopje's face outside), the second found parts of a grotto's floor open to the sky that are neither skylight nor mouth (where its vault broke out through the rock). Two fails on that idea, so it stopped there (the two-fails rule); a new way waits for the user's yes (the report of 2026-12-16);
  - **drips** (Minecraft's own dripping water: it hangs, falls and splashes) off the underside of any kopje rock over open air where it is dim under it (daylight 10 or less: a grotto's roof, a den's), and off brighter overhangs for 2 minutes after rain.
- **The sounds** (`GroveVoices`, now hearing the steppe as well as the thornveld; its sound pieces made shareable): the wind in the open round both ears while the steppe is near (my pick: 0.8 of the air beside trees, `GroveAir.Wind.open`), the nearest crown (corkwood, rock fig, baobab) rustling from its place, crickets at dusk from the grit and the rock's cracks, and cicadas in the steppe's trees through the heat as in the mopanes (my pick, a detail added: real cicadas sing in corkwoods too).
- **Dust off the grit** (`LevelDustGround.gritty`): the blowing dust now gets up off the steppe's grit too, but off one block in 3 only, in patches (my pick: real gravel plains have lost their fine soil to the wind, so far less blows off them than off a pan). The shared rule for the flats' ground (`GroundBlocks.onFlats`, which the tumbleweeds and dust devils use) is not changed.
- **The gong's ring:** no free-licence recording of a real rock gong was found (searched 2026-12-16: only metal gongs, a tam-tam and a pickaxe on granite), so it keeps the ring made from Neon's pitches and partials in step 5.
- **The thermals** wait for the user's word, as planned.
- **Found by the game test on the way:** a rain pool lying on a grotto's roof hid the roof under it, a roof with grit or a tree's wood on top was never looked under, and salt crust hanging under a roof was taken for its floor; the reader now looks under any solid top that holds a kopje's rock, and a walk-through thing hanging under a roof is no floor.
- **Measured:** the air's rule 19 microseconds a tick on made-up land thick with every kind (`SteppeAirTest`); the blocks are read 16 columns a tick for the air and 12 every 5 ticks for the voices.
- Tests: `SteppeAirTest` (offline: each thing only at its hours, in its place, nothing past 28 blocks, with Minimal or off the steppe); `KopjeTests`' `aGrottoIsLitWithItsPoolHeldAndItsMouthOpen` (`ground`) now also reads each grotto with the air's own reader: its pool, a roof over every floor cell that is not open to the sky, sunlit rock on top (castle 30: 63 roofed cells, 10 dim enough to drip when dry; whaleback 1: 68 and 12; sentinel 44: 26 and 6). Film `steppe_air_look` (`tools/film/steppe_air_look.film`) waits for the user's word.

## The grotto's sunbeams, as built (2026-12-16, `claude/rocky-steppe-air`; the user: "that sounds perfect start take your time", then "make sure it doesnt clip through any blocks" and "make it so the beam just never curves it goes straight down with the block")

- **The new starting idea:** not "find the skylight" (two fails, above) but "the sun falls on a floor beside a kopje's shade": a column open to the sky whose floor has at least 3 of its 4 sides in roofed shade (air with a kopje's rock over it), the beam standing from that floor up as high as shade still stands beside it, so from where the light comes out of the rock into the shade (`LevelSteppe.beam`, `SHADED_SIDES`). The grotto test's three grottos: 2, 2 and 1 beams, every one on a grotto's floor under a skylight. With 2 sides (the first number tried) four beams stood out on the open turf beside the sentinel promontory's overhanging nose and two on the castle's ledges, where a shaft of light in full day would look wrong.
- **The look** (`client/dust/Sunbeam` the numbers, `client/SunbeamParticle` the drawing): Neon's two crossed see-through ribbons of gold light and its rising specks (its grotto page's part 5, the numbers taken from it: colours, clearness, 8 specks to a 5.35-block beam, their rise and sway), but **straight down its own block column and as wide as it** (the user's ask; half width 0.49): that column is open air from its floor to where the light comes in, so the beam and its specks never show inside a block. The ribbons fade out to their sides and ends (the picture `kopje_sunbeam`, made by `tools/sunbeam_texture.py`), drawn 1.5 times as clear as Neon's flat ones to give as much light (my pick). Strong while the sun stands high (full to 40 degrees from overhead, gone at 65: about 7:30 to 16:45), warm in colour as it gets low (Neon's dusk colour), none at night or in rain (my picks). Drawn last of the particles and without hiding what lies behind it, full bright, fading in and out over 1.5 s.
- **Tried and dropped the same day:** leaning with the sun (east in the morning, west in the afternoon, up to 20 degrees, its foot within a block of the lit floor) and Neon's taper, trimmed at the walls by the air measured round each beam: it worked (4,000 made-up grottos and the real ones checked), but the user wanted it straight; the straight beam needs no measuring or trimming at all.
- **The air keeps them** (`SteppeAir`): a list of the beams found (32 at most), a found beam's 8 neighbours looked at at once (a wider opening lights together), 2 looked at again each tick and dropped when shut or past 32 blocks; `KopjeAir` keeps one beam particle up for each. Neon's `kopje_sunbeam_mote` particle is no longer let go on its own; its picture is the beam's specks.
- Tests: `SunbeamTest` (offline: specks inside the column on dry ground and on a pool's surface, strength and warmth by the hour, and the picture `references/rocky_steppe/sunbeam_check.png`, Neon's beam beside ours at 8:00, 10:00, noon, 14:00 and 16:30); `SteppeAirTest`'s `theSunbeamsAreFoundTogetherAndDroppedWhenShut`; the grotto test now looks up every beam's ribbons (every eighth of a block) and the corners of its specks over a minute among the real blocks: none in a block. Film `steppe_air_look` waits for the user's word.

## The cave sunbeams, as built (2026-12-16, `claude/rocky-steppe-air`; the user: "those are the ones I want")

- Replace the ribbon beams above: found uncommitted in the main folder (author not known) and taken in on the user's word. `client/dust/CaveSunbeams` (the finding and the drawing), `CaveBeamVolume` (one opening from neighbouring skylight columns, the shaft carved clear of blocks), `LevelCaveWorld` (the blocks), `Sunbeam` (the colours and strengths by the hour, moon and weather). They lean with the sun up to 0.30 and widen below the roof, unlike the straight beams above: the user's choice. Kopje grottos and every Overworld cave skylight. Tests: `SunbeamTest`, the grotto test carving each skylight at 4 times of day.

## Step 7, as built (2026-12-16, `claude/kopje-caverns`, Neon's `neon/kopje-caverns`; the user: "Yes, merge them")

- Built by Neon, not to the plan above: no biome of its own; their own sites (`KopjeCavernStructure`, 10 chunks apart, 24 blocks inside the steppe, level, off pans and water, 18 blocks clear of kopjes), each opening by granite-rimmed sinkholes cleared to the sky with a ramp in; three layouts, the grotto deep sanctuary near a kopje. Lit by the cave sunbeams (above). `/antcolonies land cavern`; tests `KopjeCavernTests` (`ground`). Not checked yet: how many a typical steppe gets in a real world, monsters in the dim parts, animals keeping off the sinkholes (step 8).

## Real details added (my picks; say no to any)

- **Pools on the ground too** (step 2): Neon's gnammas sit on kopje terraces; real ones also wear into flat ground
  pavements, and those are the only water grazers there can reach. Wet or dry by the one pool rule.
- **The kopjes in groups, their tors in lines** (step 2): real kopjes stand in loose groups in open grass, and granite
  breaks along its joints, so the tors trail off the hero kopje along one line the whole steppe shares.
- **Aloes flower in the dry season** in real life, when little else does, and sunbirds come to them. Today the shared
  season source always answers "rains", so a flowering rule tied to the dry season would mean aloes never flower. So:
  one in a clump flowers now, and it asks the season source so that it moves to the dry months once seasons come.
- **The corkwood** (*Commiphora*): papery bark peeling off a green under-bark that photosynthesises, bare most of the
  year (in leaf while the season source says "rains").
- **The rock fig's red flush** (*Ficus ingens*): its new leaves come out copper-red, then turn green; Neon painted both.
  Once seasons come, the flush follows them; till then the tree shows both, as on the page.

## Unsure, said plainly

- *(Answered in step 1: no, it is flat.)* **Does deep inland really stand higher in our savannas?** `tools/flat_savannas/` squeezes the peaks, so the rise
  may be gentle or nothing. Measured in step 1. If it is flat, the steppe is still stony; it just does not climb.
- **How heavy an aloe field is to draw.** Measured in step 3 with a field of them.
- *(Answered in step 2: as grey granite, warm brown in places.)* **How the kopjes look in Minecraft's real textures.** Neon's page painted look-alikes of dripstone, andesite and
  tuff. The first look in the game is in step 2.
- **Whether the grottos spawn monsters**, and how many dark cells they have. (The dens: no, measured in step 2.)
- The map dumps date from 2026-12-14 (before the thornveld was built). The thornveld was cut out by its built rule,
  so the numbers should hold, but step 1 checks them on a real map.

## For the code (where each part goes)

- `worldgen/Drylands`: `ROCKY_STEPPE`, `STEPPE_INLAND`, `intoSteppe` on the shared `blocks(...)`; the biome is picked
  in `worldgen/SavannaRegion` beside the thornveld (its climate points split by continentalness), its JSON and tags
  beside it; `tools/drylands/steppe.js` reads the same number.
- `registry/GroundBlocks` (`steppe_grit`, `bedrock_pavement`), `client/GroundEdgeModel` (the steppe's fringes),
  `worldgen/DryGround` (the steppe's ground by `intoSteppe`).
- `worldgen/kopje/`: the six shapes read from Neon's JSON, the block rule ported from the page (`generateKopjeBlocks`,
  matched by a build check as the shepherd's tree is), the structure and its spacing (`kopje_layout.js` the rule), the pools (one rule, wet or dry
  by rain), the grotto.
- `block/plant/` (aloe, sansevieria, silver grass, resurrection bush, fireball lily rows), `granite_lichen` (as glow
  lichen), one shade rule shared by the placers.
- `tree/corkwood/` and `tree/rockfig/` on `tree/cube/`, `TreeKind`, `TreeLands`; the fig's root rule.
- `block/kopje/` (rock art, gong, salt vein, cave root), the particles in `client/dust/`.

## For Termites 2.0 (Astra's; nothing of it built here)

Real Macrotermes do build in rocky country, but in pockets of deeper soil between the rocks, and their mounds are
smaller there. Steppe grit is soil (diggable), and pavements and kopjes are not. The corkwood's and the rock fig's
dead wood and fallen branches are real termite food. All of this waits for Termites 2.0.

## Later, offered only

The kopjes' animals (rock hyrax, klipspringer, rock agama, leopard; lions lying up on the rocks, as real Serengeti
lions do); a salt lick where animals come to the salt pillars; the user's Time Vault (one huge kopje in the steppe's middle,
a locked door, a way to the past: `docs/ideas/CREATIVE-MINECRAFT-IDEAS.md` on `neon/studio`, parked by the user till the
core is done; nothing here stands in its way); a corkwood stick that roots when planted (real: people plant
corkwood cuttings as live fences); the corkwood's resin.
