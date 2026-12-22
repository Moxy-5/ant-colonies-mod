# The deadwood flats (planned 2026-12-13; step 1, the land and its edge, and step 2, the dead trees, built the same day)

**Changed since (the user, 2026-12-13, "could we remove umbrella thorns and camel thorns from the dead wood and boulder flats"; branch `claude/lone-thorns`):**
no thorn of any kind stands on the flats, so wherever this page says dead camel thorn, there is none now. The groves are
leadwoods only, in the same places and as many as before (151 groves and 264 trees alone on the map seeds, 1,009 trees, 140
a km2: 388 whole, 281 lying, the rest broken; the nearest two feet 6 blocks apart). The rule that a dead acacia on the
flats never rots went with them (`Forest.Tree.onFlats`). **What it costs:** the flats hold no wood for termites; the
colonies round the rim live on the gold grass and on the fallen log by each mound.

The user, 2026-12-13: "lets plan out adding the deadwood flats lookover neons notes and tell me how we should go about
this". The second of Neon's four dryland biomes.

**Read with:** Neon's card `docs/handoff/deadwood_flats_biome.md` and four-biome plan `docs/plans/drylands-four-biomes.md`
(both on `neon/studio`), our `docs/plans/dry-savanna.md` (how the dry savanna, its ground, grass and boulders were made).
**Pictures:** `references/deadwood_flats/` (Neon's two approved studio pages, saved here because they are the only record
of the dead trees' shapes; `intro_from_above.png`, `deep_flats.png` taken from them) and
`references/drylands/deadwood_flats_map.png` (where the flats would lie, below).

## What it is

Wide bare buff ground, pale cracked clay, white dead trees, sunken boulders, buffalo bones. Gold grass breaks up into
islands and stops over 40 blocks; past that almost nothing grows. The stark opposite of the gold plains round it.

**The real place** (Savuti, Botswana; two web searches 2026-12-13, not checked against papers): a river channel dried up,
camel thorns grew in its bed, the water came back in 1957 and drowned them, and it dried again. The dead trees still
standing there trace the old river.

## Neon's pack against what we have

| Neon's card | State |
|---|---|
| `savanna_stone`, its slab, cobbles, the three boulders | In the game since `claude/woodland-grass-and-boulders`, with our own `savanna_boulder` block in place of `savanna_stone_shell` (which cannot make the approved shapes; **not taken**) |
| Four grounds, three dried-pan grounds, eight ragged edges | Pictures and models ready. Missing: soil ramps (the colonies' carved slopes), the soil tags, the edges wired into `GroundEdgeModel` |
| Dead trees (sentinel, broken stag, fallen trunk) | **Only drawn in the studio page.** The pack holds the bark pictures and one whole block; no limb model, no list of shapes |
| Stumps, bark curls, skull, rib cage, scattered bones, dust drift, clipped grass | Models ready (a skeleton is about 600 faces: fine while rare) |
| 40-block fade | A rule in the page (`neon_intro_and_trees.html`): taken as it is |
| Dust devils | Words only, ours to make |

The pack's newest page scatters single squares of dust over the hardpan and reads as a checkerboard; the first page's
soft patches are the ones to copy (my pick).

## Where it goes (measured on the four map seeds, offline)

**The rule: the driest heart of the dry savanna,** humidity under -0.32 (the dry savanna is under 0.02), kept off the
savanna's own outer edges and its coast.

| Humidity under | Share of the dry savanna | Typical flat across | Walk from gold grass, middle value |
|---|---|---|---|
| -0.28 | 18.6% | 697 | 269 |
| **-0.32 (my pick)** | **14.0%** (Neon asks 12 to 15) | **698** | **365** |
| -0.35 | 11.1% | 656 | 507 |

At -0.32: about 30 flats over 150 blocks across on a 16,384-block map, 63% of their ground more than 48 blocks inside, and
92% of their border on gold grass (the rest coast and the savanna's edge).

**Tried and worse:** by flatness (the mod's own flattening has squeezed that noise to almost nothing, and the flats come
out over 1,000 blocks apart); along the old rivers only (strips, 4% of them deep enough to feel open); a noise of our own
(Minecraft's biome table cannot read one).

**A gift from the rivers we ended:** 56 of the 60 flats over 300 blocks across are crossed by the line of a river that
`Drylands.RiversEnd` took away. `Drylands.rawWeirdness` still knows where it ran. So the dead trees stand thickest along it
(my addition), as at Savuti, and a player can follow a dead river.

**Forty blocks, measured in blocks.** The humidity changes 5 times faster in some places than others, so a band cut from
humidity alone would be 20 blocks wide here and 110 there. The rule instead works out the distance to the border
(humidity left over, divided by how steeply it changes), with Neon's wobble on top. It holds in a Large Biomes world too.

## What must change, seen from both sides

1. **Leadwood is not termite food (the user's call, asked 2026-12-13).** Neon's card calls the fallen trunks "termite
   jackpots", and our own dry-savanna plan did too. Real leadwood is termite and borer resistant; that is why a dead one
   stands about 80 years. My pick: termites leave leadwood alone, and **dead camel thorns stand among them** (the trees
   that really drowned at Savuti; already in the game, and already termite food). The jackpot stays, in the right tree.
2. **Few dead trees in the open, groves along the old rivers.** Neon's scene has three standing trees in about 2½ chunks.
   Over a whole flat that is over a thousand trees, no longer open, and heavy to draw (an acacia's limbs are stored block
   by block). My pick: groves of 3 to 7 along the old river lines, lone ones far apart between. Counts set by measuring.
3. **No termite mounds in the deep flats.** Today's rule would put about 40 on a typical flat, on ground with about 5 to 15
   tufts a chunk where the plains have 125: they would starve. Real mounds want ground that drains. My pick: the mounds'
   chance fades to nothing over the same 40 blocks, so colonies ring the flats and raid the wood at the rim.
   **Astra owns the mounds' future** (Termites 2.0): one line in `MoundPlaces.holds`, told to Astra in the handoff.
4. **Most pans dry, a few wet.** The dry savanna's water is its pans, about one to 192 by 192 blocks, so about 10 on a
   typical flat, each bringing buffalo, warthogs and impala. My pick: the same places, but three in four are Neon's dried
   pans (tracks, bones) and one keeps its water, so the living gather at two or three pools in the middle of nothing.
5. **Nothing green by accident.** 18 things are laid in "every savanna" and would land here: living acacias and baobabs,
   seedlings after rain, raisin bushes, lilies, woodland flowers, umbrella thorn branches, warthog families, spiders.
   Each is sorted once in step 1.

## The steps (each one small, seen and tested before the next)

**Step 1, the land and its edge.**
- The biome `antcolonies:deadwood_flats` (Neon's sky and haze), in the savanna tags; `/locate biome` finds it.
- The one number "how many blocks inside the flats" in `Drylands`; everything below reads it and nothing else.
- Neon's four grounds and their ragged edges; the gold grass thinning over the 40 blocks; clipped tufts as a look of our
  own grass block, not a new plant; living trees, bushes and flowers kept off; mounds fading out.
- `/antcolonies land flats <chunks>` lays it round you, so you need no new world to look.
- Looks for: is it open enough, is the fade right, does the buff sit well beside the gold.

**Step 2, the dead trees.** Leadwood sentinels, broken stags and fallen trunks, the page's shapes matched cube for cube and
then varied (lean, height, broken limbs), drawn by the acacias' limb code; stumps and bark curls at their feet; dead camel
thorns among them; groves along the old rivers. A leadwood never falls by itself; cut at the foot, it falls as our trees
do (my pick, if the tree book takes a tree that never ages; checked first). The shepherd's tree uses the same code since 2026-12-14 (`tree/cube`).

**Step 3, dried pans and bones.** Three pans in four dried, with baked hoof and paw prints; whole buffalo skeletons (rib
cage, hips, skull) by some of them, loose bones rarely elsewhere; the one-in-four wet pan kept for the herds.

**Step 4, the dust.** Drifts on the sheltered side of boulders and fallen trunks (soft: walked through, so no animal's or
ant's route has to know them, my pick); more boulders than on the plains; the midday dust devils, drawn on the player's
side only, nothing for the server to work out. **Planned in five parts since Neon's wind pack (2026-12-13; all built the same day: the wind, the still dust, more boulders, the blowing dust, the tumbleweeds, the dust devils and the grass bending): `docs/plans/drylands-wind.md`**,
which replaces this paragraph (the dust devils now push things, so the server has a part; tumbleweeds are new).

**Step 5, the check.** New land's speed against the plains (`tools/flight.sh`), a count of what really stands on real new
land (trees, bones, pans, tufts a chunk), animals at the wet pans, colonies at the rim fed, the matching test categories.
Films wait for the user's word.

**Tests by step** (6 servers, never a full run unasked): 1 `ground`, `worldgen`, `mound`, the four map seeds; 2 `trees`,
`termitefood`; 3 `land`, `ground`; 4 `ground`.

## Step 1, as built (2026-12-13, `claude/deadwood-flats-land`; the user: "Yes, start step 1")

Agreed with the user first: termites leave leadwood alone, dead camel thorns are their food there; dead trees in groves
along the old rivers; no mounds deep inside; three pans in four dried.

**The land.** `antcolonies:deadwood_flats`, Neon's sky and haze, cut out of the dry savanna in `SavannaRegion.addLands`
(humidity under -0.32, 0.04 inside the savanna's temperature edges, continentalness from -0.08). Measured on the four map seeds: 14.1% of the dry savanna (by seed 16, 16, 14 and 10), 58% of it 40 blocks or more inside, the depth number and the biome agreeing at every spot; the dry savanna with it is still 59% of a savanna, and in 6,000 kept spots of three worlds the land itself did not move, only the name of 155.
A new biome tag, `#antcolonies:drylands` (the dry savanna and the flats), is what "our gold grass land" asks for.

**One number.** `Drylands.intoFlats`: blocks inside the border, by how far the climate is past its number over how steep
it is (looked at 24 blocks each way). `Drylands.Corners` reads it and the dryness at a chunk's corners. Ground, grass and
mounds ask it; nothing has a fade of its own.

**The ground** (`DryGround.kind`, Neon's page's thresholds): turf in islands that break up, then dust, then hardpan,
cracked hardpan and pebble grit. By blocks inside: 2: 87% turf, 12: 85%, 22: 29%, 32: none (Neon's page, measured the same
way: 100, 97, 33, 0; ours starts lower because the dry savanna has its own bare openings). **Two changes of mine:** the
patches' noise is turned off the block rows (they lined up in squares), and a slow noise (44 blocks) makes one stretch
mostly clean pan, another cracked, another dusty, since Neon's small patches repeated over 700 blocks read as camouflage.
Four new soils (`dust_earth`, `hardpan_flat`, `hardpan_cracked`, `pebble_grit`) with ramps, dug by colonies; five ragged edge
paints in `GroundEdgeModel` (3 bits a side now).

**The grass.** The fields thin out over the same 40 blocks, tall grass first; past them 2 blocks in 100 carry a clipped
tuft, about 5 a chunk where the plains have 125 (`DryGrassBlock.Growth.CLIPPED`: dead, no grazer's food, 2 pieces to
termites, stands on the pan; eaten there it grows back clipped).

**Kept off:** living trees (`TreeLands.mayStand`), raisin bushes, lilies, woodland flowers, fallen branches, dry wallows,
spider burrows, warthog families, impala herds (till 2026-12-22: now a few, by its wet pans), and hares, tortoises, honey badgers, pythons and hawk moths spawning by
themselves (my pick; a hunter or a herd may still walk across). Insects stay: they ask for a plant to sit by. Mounds'
chance fades to nothing over the 40 blocks (`MoundPlaces.holds`). One pan site in four has water (`PanSites.wet`); the
others are plain pan till step 3 (built, below). No new player starts on the flats. Boulders lie there as in the dry savanna.

**To look:** `/antcolonies land flats 8` (5 to 16): bare pan in the middle, the fade, then 2 chunks of gold plain round it.

**Checked:** full build; game tests `ground`, `worldgen`, `mound` and `termitefood`. Three of their checks changed: the kept land fingerprints (new biome names only), the flats' plant list, and the crocodile nest test, which walked wholly other rivers because one river cell more or less reshuffled its list; it now walks the same rivers whatever is added and checks the rule itself (no two nest sites within 150 blocks). Found on the way and fixed: a clipped tuft eaten on the pan grew back as a full green one.
Film scene `tools/film/deadwood_flats_look.film` waits for the user's word. The offline picture of the edge:
`references/drylands/flats_edge_map.png`.

## Step 2, as built (2026-12-13, `claude/deadwood-flats-trees`; the user: "Yes, start step 2")

**The shapes** (`tree/leadwood/LeadwoodShape`): Neon's page's three trees, its own builder run to a file by `node
tools/leadwood_golden.js` and matched cube for cube on 14 trees (`LeadwoodShapeTest`). The game's own are grown from them by
a tree's seed: mirrored, turned, 0.86 to 1.16 times the size, taller or shorter, a small lean and sway, and three boughs in
ten snapped off somewhere along. Whole sentinels 5.3 to 10.8 blocks high, broken stags 3.3 to 6.8, fallen trunks 2 at most.
Change a shape on the page first, then run the tool.

**The blocks** (`registry/LeadwoodBlocks`): `leadwood_limb`, the trees' wood, in quarter-block cubes drawn by the acacias'
limb model (`block/CubeWoodBlock` is what the two share); Neon's `leadwood_dead_wood` (a whole block to build with),
`leadwood_dead_stump` and `leadwood_bark_curls`. The bark is drawn twice as fine as Neon's picture so it lies on small
cubes as on the page.

**They stand for good** (`Forest.Tree.stays`). In the tree book a leadwood is a dead tree whose clock stands still: no
storm, rot or day changes it. The same for **any dead camel thorn whose foot is on the flats**: no rain, no rot out there.
A fallen trunk of new land goes into no book at all: it is scenery.

**Cutting one** (`tree/leadwood/LeadwoodChop`). The wood is read cube by cube from the ground up. Cut through the trunk
anywhere under about three fifths of its height and the tree creaks, falls toward its heavier side and lies whole beside a
broken stump, where it stays till it is taken. Cut off higher, only what hung there comes down. Known and left: a tree
whose crown was sawn off first still lies down with its crown (the acacias do the same).

**Termites:** leadwood is in none of their food lists, and is not in Minecraft's logs tag; dead camel thorn trunks are food
as anywhere (32 pieces a block). On the flats the dead trees hold no eagle, no tree hole and no bees.

**Where** (`worldgen/DeadGroves` which trees, `DeadGroveStructure` where; `structure_set/dead_groves.json`): a place about
every 96 blocks. Near the line of an old river (Minecraft's own weirdness near zero, where our rivers no longer run) it is
a grove of 3 to 7 strung along the bank; elsewhere, two times in three, a tree alone. First lying and broken trees from 12
blocks inside the flats, whole ones from 26; none by a pan or on a mound's place, none within 90 blocks between two groves'
middles. Each tree is the giant trees' own piece, so herds, bushes and boulders keep off it with no new code. Planned on the
map seeds, 780 places in 7.2 km2 of flats: 149 groves (10 of them came to
fewer than 3 trees for want of room) and 265 trees alone; 991 trees, 138 a km2: 750 leadwoods (308 whole, 210 lying, the
rest broken) and 241 dead camel thorns (73 down). 119 of the 414 places lie within 14 blocks of an old river's line. The
nearest two feet stand 6.4 blocks apart. Planning a place takes 29 ms (579 at most).

**My picks, to say no to:** a thick piece of a leadwood drops one block of wood, a thin one sticks; leadwood wood burns 60
seconds in a furnace, four times a common log (the real wood smoulders for days); fire does not take it; old stumps by three leadwoods in ten;
a dead camel thorn in a little over a quarter of the places, at most two a grove.

**To look** (the groves are gone since the dead forest, below): `/antcolonies land flats 8`, or
`/antcolonies land leadwood sentinel|stag|trunk`; a seed after either gives the same one again.

**Light to draw:** counted offline over 200 trees of each form, a whole leadwood draws about 510 faces (765 at most), a stag 180,
a lying trunk 165; a grown acacia draws 7,000 to 9,500. A grove of seven costs less than half an acacia. Not measured in the running game: that needs a film.

**Checked:** `LeadwoodShapeTest` (the page's 14 trees cube for cube; 1,200 grown ones sound, no twins; the faces);
`DeadTreeTests` (2,000 days change neither a leadwood nor a dead camel thorn on the flats; the chop, the fall and the bough;
ten groves with room for each tree); `deadGrovesStandAlongTheOldRivers`; the categories `trees`, `termitefood`, `worldgen`
and the eagle nest tests: 120 of 121, the one left the eagles' old wall (BUGS 539). Film scene `tools/film/dead_trees_look.film` waits for the user's word.

## Step 3, as built (2026-12-13, `claude/deadwood-flats-pans`; the user: "lets continue putting the deadwood flats into the game")

**The dried pan** (`worldgen/DriedPan`). Of the places a pan may lie on the flats, one in four keeps its water
(`PanSites.wet`, step 1) and the rest are dried (`PanSites.dry`): a shallow bowl of pale cracked clay, 10 to 22 across, one
round bowl or two run together, the wet pans' own shape. The old shore lies flush with the land, so from far off a pan is a pale
disc on the buff; the floor is a block down, two in the middle of those 16 across and more; where the land steps up its
side steps down with it, clay to its foot. A broken ring of cracked hardpan lies round it. Nothing grows or lies in it but
its bones.

**The prints:** one to three trails of hoofprints run down to the middle, where the last water stood, and mill about there.
The prints point the way each animal went. In half the pans with a carcass a lion's prints lead away from it.

**The bones** (`registry/BoneBlocks`, `worldgen/BonesFeature`): 55 pans in 100 hold a whole buffalo, its rib cage two blocks
long with the skull ahead of it; in one of three of those the skull was dragged off and lies with its jaw beside it. Of the
others two in three hold a lone skull. Loose bones elsewhere on the flats, in one chunk of 20: mostly a heap, sometimes a
skull, rarely ribs half sunk in the ground. Animals and colonies walk round a skull and a rib cage, over loose bones.

**Same from any side.** A pan is worked out whole from the seed and its place, and each chunk lays its own share, so it comes
out the same whichever chunk is made first and no chunk writes into another.

**Counted.** On the map seeds, 3.8 km2 of flats: 107 pan places, 30 wet, 58 dried (one to 257 by 257 blocks), 37 of them
with a whole skeleton, 19 too near the edge; 38 ms a pan. In a real new world (seed 424242, land round four flats): 5 dried
pans, each read back from the saved files block for block: nothing on their clay but bones, two with whole skeletons.
That look found two faults, both fixed: plain dirt showed at the foot of a side where the land stepped up, and the game
could crash beside a wet pan (BUGS 656, older than this step and in every savanna).

**Changed from Neon's card, my picks, to say no to:**
- 10 to 22 across, where the card said 6 to 10: too small to see from any distance, or to tell from a patch of pan.
- The middle of a pan lies 26 blocks or more inside the flats, as the whole dead trees do.
- The wet pans on the flats have the flats' own ground round them, not the savanna's coarse dirt.
- A skull drops itself; a rib cage and loose bones break into Minecraft bones unless taken with Silk Touch.
- Two faults of Neon's models mended in our copy (`python tools/drylands_game.py bones`): the rib cage's arches did not touch and
  a shoulder blade ran through them; the prints were on the sides of the block too, now on top only.

**To look:** `/antcolonies land flats 8`, then `/antcolonies land pan` (one 16 blocks in front of you; a number after it gives
the same one again). In a new world `/locate biome antcolonies:deadwood_flats`.

**Checked:** `DriedPanTest` (600 pans: never deeper than planned, no skeleton in the deep middle, a map of them in
`references/drylands/dried_pans_map.png`); `aDriedPanIsDugAsItIsPlannedWithItsBones`, `driedPansLieOnTheDeadwoodFlats`,
`turfIsAskedOnlyOfLandThatIsMade`; the categories `ground`, `land`, `worldgen`, `trees`, `mud`: 390 of 402, the last 12 being five spawn tests that step 1 had
left behind (they still wanted the hare, the tortoise, the python, the badger and the moth on the flats; corrected, they pass)
and seven known ones (BUGS 539, 574, 621, 644 and two that passed alone). `python tools/land_shot.py` draws or counts the land of any saved world with no
game running. Film scene `tools/film/dried_pans_look.film` waits for the user's word.

**Seen and left:** one of the five real pans lies over one of Minecraft's own small caves, its mouth at the pan's edge.

## Fuller flats (2026-12-13, `claude/flats-fuller`; the user's four asks after the first look)

The user: more dead trees out on the open pan and stronger groves along the vanished rivers; the dried pans "a regular
landmark (2-3x more visible)"; "better buffalo bone storytelling outside pans"; and "tuck clipped grass around cover
instead of random yellow confetti".

**First measured:** `python tools/flats_map.py <world> <out.png>` counts and draws what stands on a saved world's flats. Before
and after are the same flat of seed 1, flown over the same way (`FLIGHT_FROM=2250,-4480 tools/flight.sh 1 130`):
`references/drylands/flats_fuller_before.png`, `flats_fuller_after.png`.

| On the same flat (0.54 km2) | Before | After |
|---|---|---|
| Dead trees, whole, broken or down | 69 (one to 88 by 88 blocks) | 299 (one to 42 by 42) |
| From anywhere to the nearest dead tree | 49 blocks (middle value), 192 at most | 29 blocks, 110 at most |
| Dried pans | 12 (one to 212 by 212) | 61 (one to 94 by 94), 49 of them saucers |
| Whole buffalo skeletons | 9, all in pans | 33, of them 24 out on the flats |
| Ribs half sunk / skulls | 7 / 39 | 28 / 115 |
| Chunks with any bones | 1 in 17 | 1 in 9 |
| Clipped tufts by a rock, trunk or stump / at a step / in the open | 3% / 8% / 89% | 68% / 20% / 12% |
| Stumps / loose bark | 25 / 137 | 197 / 1,002 (most at the feet of trees) |

The boulders are as before (379 and 378), and as many tufts stand (10,234 and 9,647): they moved. A close look at one spot,
before over after: `references/drylands/flats_fuller_closeup.png`. (Black wood, grey rock, green tufts, cream pans, red ribs,
pink skulls and bones.) A first try had 7 open places in 10 filled and bones in one shaded chunk of 4: 46 skeletons on this
flat, and the groves drowned among the trees round them, so both were cut back.

**The dead trees** (`worldgen/DeadGroves`, `DeadGroveStructure`). One place to 64 by 64 blocks (it was 96 by 96). A place within 44
blocks of an old river's line is moved onto the line and is a grove of 7 to 10 (it was 3 to 7), its trees along both banks,
5 to 14 blocks off, the old bed left open between them; a grove runs 40 blocks either way, so the next one begins where it
ends and the river can be followed from tree to tree. Any other place is the open pan: 45 in 100 hold something, half of those
one tree, the others two or three, the first standing, most of the rest down. **No two trees can meet, whatever their places
planned:** a tree that reaches r blocks stands 2r + 1 blocks nearer its own place's middle than any other's.
A fallen trunk stays one straight beam on the highest ground under it and may hang over a step a block down (six tenths
of it held); before, every block under it had to be level, and most places turned it away.

**Old wood** (`worldgen/OldWoodFeature`): a lone stump in one chunk of 16, loose bark curls in one of 14, besides those at the trees' feet.

**Saucers** (`worldgen/DriedPan.saucer`): small dried pans, 8 to 14 across and one block deep, one to each square of 96 blocks, never
within two chunks of a pan's place, wet or dry. One or two animals' prints; a lone skull in 18 of 100; no whole skeleton (no
room). The water stays as rare as it was.

**Bones** (`worldgen/BonesFeature`), now after the boulders: a chunk with bare ground within 2 blocks of a boulder or dead wood has
bones one time in 6, any other one time in 18. Of 20 by a rock or a tree: 3 whole buffalo, 4 ribs half sunk with the skull
by them, 5 skulls, 8 loose heaps; in the open 1, 2, 5 and 12.

**The last grass** (`worldgen/GrassFields.tucked`, `Cover`): clipped tufts stand in clumps within 2 blocks of a boulder, a trunk, a stump, and
in stretches under the ground's steps; in the open one block in 400 (it was one in 50). A chunk looks 2 blocks past its edge and
gives a neighbour made before it the tufts its own rocks shelter, so the grass is the same whichever chunk is made first.

**My picks, to say no to:** every number above; the grass at the steps only in stretches (along all of them it would draw the
land's contour lines); stumps count as shelter for the grass, not as shade for the bones.

**Said plainly:** a saucer is clear from above and from near by; from far off at a player's height it is a thin pale line.

**To look:** a new world, `/locate biome antcolonies:deadwood_flats`; or `/antcolonies land flats 8` on open grass, which now lays
all of it (a made-up river winds through from west to east). (The groves are gone since the dead forest, below.)

**Checked:** the build and the game tests of `ground`, the groves, the pans and the leadwoods. Film scene `tools/film/flats_fuller_look.film` (now `dead_forest_look.film`) waits for the user's word. The seven older scenes that lay
the flats use `/antcolonies land flats 8 open` (the ground, boulders and dust alone), as their cameras were cleared against that.

## The dead forest (planned 2026-12-14; steps 1 and 2 of 3 built the same day, "As built" below)

**The user's range (2026-12-14): "1-3 is perfect":** 1 to 3 trees in every chunk, with the old giants and the slim poles. What follows is the plan as
it was written, with Claude's pick of 1 to 6; its sums for bones, grass and cost are for that.

The user: "I want there to be more dead trees in the dead wood flats I honestly want it to be a forest of dead trees its probably
not the most realistic but it will look really cool and make it so its not so barren".

**To try out:** `references/dead_forest_look.html` (the artifact "The Dead Forest"; made by `node tools/dead_forest_look.js`, which also
counts; `--shots <folder> "min=1&max=6&size=5"` takes pictures). Since the user's ask of the same day ("make a model viewer of a chunk of
forest and give me a slider on the exact range of trees") it is a model viewer: Neon's ground and bark, the game's own leadwoods, a patch
of 3, 5 or 9 chunks to turn and zoom, its thinnest and thickest chunk side by side, or stood in; **one slider with two handles, the fewest
and the most trees in a chunk (0 to 12)**, the two new sizes on or off. The range is the user's to pick. A picture:
`references/deadwood_flats/dead_forest_preview.png`. (The first page, four fixed thicknesses with the pans and the old river: git `b37ebac7`.)

| Trees in a chunk | Trees a chunk, middling | One tree to about | Blocks of wood a chunk | From a player's eye |
|---|---|---|---|---|
| Today | 0.14 | 42 by 42 | 5 | single trees on the horizon |
| 0 to 2 | 1.0 | 16 by 16 | 51 | a thin line of trees far off, bare round you |
| **1 to 6 (my pick)** | **3.5** | **9 by 9** | **135** | trees on every side, rows behind rows into the haze |
| 4 to 8 | 6.0 | 6.5 by 6.5 | 208 | a wall; the pans and the old river hard to see |
| 12 | 12 | 4.6 by 4.6 | 406 | the slider's end |

**What I think: yes.** The gold grass plains are already the open land, so a grey wood beside them is a stronger contrast than one open
land beside another. It is also nearer the real thing than the user thinks: Deadvlei in Namibia is a white clay pan full of dead camel
thorns some 600 years old, too dry to rot, and at Savuti the trees drowned where they stood (from what I know, not looked up). Only the
thickness is ours.

**A new starting idea, not a bigger number.** This is the second time more trees were asked for. Both tries so far took the trees for
landmarks on an open pan: places on a grid, each with a few trees. A forest is the other way round: trees everywhere, and the open
places are what is laid out. So:

1. **Every chunk has a number of trees, from the range's fewest to its most.** Which number: one slow noise over the chunks (about two
   chunks across) ranked, so that every number of the range comes up alike often, in thick stands and thin places. Near the flats' edge it
   falls to none over the same 40 blocks as the ground; a tree that would stand on a pan, a saucer or the bed of an old river is left out.
   So the forest has rooms: the dried pans are its clearings and the vanished river a winding lane to walk down.
2. **Every chunk plants its own trees** from its own seed, by the page's rule (`lists`): the first keeps 3 blocks from the chunk's edge, the
   others 1; each goes to the first of 40 throws that is clear of the chunk's trees before it and of the first tree of each chunk beside it.
   So the number is exact, whichever chunk is made first, and no two trunks stand nearer than about 2 blocks (counted). This replaces
   `DeadGroves` and `DeadGroveStructure` (groves, lone trees, river banks, "nearer its own middle than any other's"), and the two sieves of
   this plan's first writing: a yes to the range is a yes to two numbers in one place.
3. **Five sizes in place of three,** or it looks planted. Of 100 trees on the page (1 to 6 in a chunk) 40 are whole, 19 broken stags, 11 lying trunks, and
   the rest are **two new ones for the user to judge: an old giant** (7; about 13 high, its trunk nearly two blocks thick) **and a slim pole** (22;
   about 6 high, a young tree that died among the others). Built of limbs by Neon's own rule: the giant is the whole tree grown bigger.

**What else must change with it** (each of these counts "near dead wood", and would multiply by itself):
- *Bones* lie in one chunk of 6 that has a rock or a tree, one in 18 without (counted on real land: one in 9). With a tree in every chunk it
  would be one in 6, and more of them whole skeletons. Kept at about one in 9.
- *Clipped grass* grows round every trunk: some 25 times the trunks. Only round some, so the ground stays bare between.
- *Dust piles* behind every trunk, and *dust blowing off* them (2,000 bits at most, so the near trees would use it all up): fewer a trunk.
- *Tumbleweeds* would meet a trunk about every 25 to 30 blocks (worked out from the gaps, not watched), where today they roll on. They get round
  trunks already; whether they still look good is seen in the game. The river bed and the pans stay their runs.
- *Dust devils* need bare level ground 3 blocks round to rise: still plenty, but seen from nearer by.
- *Broken boughs* on the ground (new, my pick): short pieces of the trees' own wood, so the floor of the wood is not bare.
- Nothing of the termites': leadwood stays no food, the mounds keep their places and the trees keep off them.

**The cost, from both sides:**
- *To draw:* about 1,200 faces a chunk by the leadwoods' own count (9 a block of wood), about what a chunk of the gold grass has (146 tufts of 8). Baked into the land, nothing a frame.
- *To make:* planned today's way (the ground guessed from the world's shape, 29 ms a place) over fifty trees to 64 by 64 blocks would make new land
  crawl. So each chunk plants its own trees on the ground already made, as the boulders are: cheap.
- *To keep:* a flat would hold about 5,000 trees, and the tree book is written whole at every save. So a forest tree stays out of the
  book: its foot block keeps its seed, and it goes in when an axe first touches it. It falls as now.
- *Not known till measured:* the memory of about 135 blocks of cube wood in every chunk (each keeps its own cubes; a grown acacia has 277, but
  stands alone). If it is too much, thinner stands, not a new rule.

**The steps:**
1. **The forest itself:** the number of trees a chunk, the two new sizes, planting by chunk, the axe; the groves' old code out. `/antcolonies land flats 8` lays it.
   Tests `trees`, `ground`, `worldgen`.
2. **Its floor:** bones, grass, dust, boughs brought back into measure, tumbleweeds and dust devils watched among the trunks. Tests `ground`, `land`.
3. **The check** (the flats' step 5 with it): counted with `tools/flats_map.py`, new land's speed (`tools/flight.sh`), memory, big animals finding their way
   through. Films wait for the user's word.

**Given up, said plainly:** the wide empty view. Boulders and pans stop being what you see from far off. And trees alone do not bring life:
nothing eats leadwood. Offered for later, not in these steps: vultures and eagles on the dead tops.

### As built, step 1: the forest itself (2026-12-14, `claude/dead-forest`; the user: "1-3 is perfect")

**The rule** (`worldgen/DeadForest`, the page's own, change it there first): every chunk of the flats has 1, 2 or 3 trees, a third of the chunks each,
thick stands and thin places by one slow noise. A chunk works out its neighbours' first trees itself, so it does not matter which is made
first. The forest begins 12 to 40 blocks inside the flats, broken and lying trees first, the whole ones from 26 on. No tree within 5.5
blocks of an old river's line, on a pan, a saucer, a boulder or near a mound's place.

**Five sizes** (`tree/leadwood/LeadwoodShape.Form`): the sentinel, the stag and the lying trunk as before, the **old giant** (about 13 high, 17 at most, its
trunk near two blocks thick) and the **slim pole**. Twenty of the page's trees are checked cube for cube (`tools/leadwood_golden.js`).

**Planted by each chunk** (`worldgen/DeadForestFeature`) on the ground that is there, after the boulders: the groves and their structure are gone. **A forest tree
is in no tree book** till something touches it: the lowest block of its trunk keeps its seed. The first blow of an axe or a blast within
its reach (12 blocks) puts it in the book, and from then on it falls as every other leadwood does. A lying trunk is plain wood, never in the book.

**Two trees may touch.** Their boughs can share a block (each its own quarter cubes in it). What falls, breaks off or is cleared now leaves the other
tree's cubes there (`tree/cube/CubeChop.leaveOthers`). The tests found the last hole in this: a falling giant took a block of its neighbour's
bough with it (`tree/TreeFall.letGo`).

**Counted on real new land** (seed 424242 round -5200, -5152; `tools/flats_map.py`; `references/deadwood_flats/dead_forest_map.png`):

| On 218 chunks of flats | |
|---|---|
| Chunks with 1, 2, 3 trees | 84, 74, 50 (10 with none: the flats' edge and pans) |
| Trees | 382 (one to 12 by 12 blocks): 176 sentinels, 82 stags, 23 old giants, 66 poles, 35 lying |
| Blocks of wood a chunk | 75 (about 650 faces; a chunk of gold grass has about 1,200) |
| Clipped tufts a chunk | 15 (without the forest 3.5): step 2 |

Drawn from the saved land: `references/deadwood_flats/dead_forest_real_land.png`, `dead_forest_real_land_eye.png` (a player's height).

**Bones** were to wait for step 2, but with a tree in nearly every chunk they lay in one chunk of 4, so `BonesFeature.SHADED_ONE_IN` went from 6 to
13 at once: one chunk in 10 now (it was one in 9 before the forest).

**What it costs** (the same 60 s flight over the same land, without the forest and with it): the same share of the land in view made (66%), no stall in either, 4.2 ms a server
tick against 4.0; a saved chunk 6.2 KB against 4.9; in memory 16,882 blocks of cube wood over some 220 chunks, about 2.2 MB of 506 (by Java's own
count). Not measured: frames, which need the running game.

**To look:** a new world's flats (`/locate biome antcolonies:deadwood_flats`), or `/antcolonies land flats 8` on open grass; one tree:
`/antcolonies land leadwood sentinel|stag|trunk|giant|pole [seed]`. `land grove` is gone. Land already made keeps its groves.

**Checked:** the build; the game tests of `trees`, `ground` and `worldgen` (one known flake, BUGS 657). Films
`dead_forest_look` and `dead_trees_look` wait for the user's word.

**Left for step 2:** the clipped grass, the dust piles and the blowing dust among so many trunks; tumbleweeds and dust devils watched; short broken boughs on the ground.

### As built, step 2: its floor (2026-12-14, `claude/dead-forest-floor`; the user: "Start step 2")

**Grass or dust or neither at a trunk** (`worldgen/DeadForest.dusty`, `grassy`): one slow noise, places about 11 blocks across, says what has gathered round the
dead wood there: dust where it is low, the last grass where it is high, bare ground in the half between. One number for both, so they never lie on
the same spot. Rocks and steps keep theirs as before. To know wood from rock, `DustDrifts.Stops` has `WOOD` and `Cover` tells the two apart.

**Broken boughs** (`leadwood_broken_bough`): tapering, forked sticks in the trees' own bark, four shapes, 0 to 2 within 2 to 4.5 blocks of a tree
(`DeadForestFeature.strew`). Everything walks over them; 1 to 3 sticks, whole with silk touch. Made by `tools/drylands_game.py leadwood`.

**Neon's hollow silver logs** (`silver_hollow_log`, `block/HollowLogBlock`; Neon's card `docs/handoff/deadwood_flats_flora_and_logs.md` on `neon/studio`, the user's yes of
this morning): five blocks long in three looks, in one chunk in 4 that has five level bare blocks with nothing standing beside them (`OldWoodFeature.LOG_ONE_IN`, my pick).
Open from end to end: an insect fits through. Put down by hand, each next block goes on with the log behind it. **Unlike Neon's card** they are no
termite food and no Matabele shelter (nothing of the termites' before Termites 2.0), and the forest's own lying trunks stay beside them.

**A falling tree crushes what lies under it:** bark curls, boughs, stumps and hollow logs counted as ground, so a trunk could come to rest on top of them
(`TreePlacer.isTreeOwn`; since step 1's bark curls, or longer).

**Counted on the same real land** (`tools/flats_map.py`, which now counts these too; the map `dead_forest_map.png` drawn again):

| | Step 1 | Now |
|---|---|---|
| Trees with both grass and dust within 3 blocks | 99% | 23% |
| with dust only, grass only, neither | 1%, 0%, 0% | 33%, 30%, 14% |
| Clipped tufts a chunk | 15 | 7.5 |
| Blocks with dust a chunk | 33 | 16 |
| Broken boughs, bark curls a chunk | 0, 1.5 | 1.4, 1.5 |
| Hollow logs | none | one to 35 by 35 blocks |

**The wind among the trees, measured: no rule changed.** On the same ground with and without the forest (45 s, some 20 tumbleweeds): trunks hold them 31 to 42% of the
time, and they come on at 0.9 to 1.1 blocks a second in place of 1.7; every one got through. A dust devil found a place to rise 200 times out of 200 and
travelled as far as on open ground. The blowing dust was not measured: by its rule only low wood gives any off, so a standing tree adds next to nothing
(a hollow log now counts as low wood).

**What it costs:** the same 60 s flight: 63% of the land in view made against 66% before, no stall, 4.0 ms a server tick against 4.2. (One flight of three read 54%, 3.6 ms a tick, no stall,
on the same code but for two numbers: taken for the PC being busy.)

Drawn from the saved land: `dead_forest_floor.png`, `dead_forest_floor_eye.png`, `dead_forest_floor_eye_2.png`.

**Checked:** the build; the game tests of `ground`, `trees` and `worldgen` (one known flake, BUGS 547), `ground` and `trees` again with the mopane groves merged in. New:
`theWindGetsThroughTheDeadForest`; the whole logs in `bonesLieByTheLastShade`; a tree falling over four hollow logs. Films `dead_forest_look` and `dust_drifts_look`
(its trunk moved to where dust lies) wait for the user's word.

**Offered, not taken:** the rest of Neon's pack for the flats: the starfish flower, the salt plants and the balloon milkweed, the desert rose, the salt lick, the mud plates.

## The flats' plants and pan finds (built 2026-12-14, `claude/flats-flora`; the user: "lets add neons new plants and things to the dead wood flats")

Neon's pack (`docs/handoff/deadwood_flats_flora_and_logs.md`, taken file by file from `neon/studio` `bae1fe17`), into the game as it was made.

- **The three plants** (`block/flats/FlatsPlant` the table, `FlatsPlantBlock` the one block; `registry/FlatsFloraBlocks`): the carrion starfish flower, the crimson alkali samphire, the balloon milkweed. Each is one block from sprout to its grown round, as Neon's block state files have it (`stage`, `form`, `facing`). Random ticks move it on (days my picks, rounds of about 10 to 13 days). A young one growing up takes one of its shapes: beside a rock, a trunk, a hollow log or a bone the one that hugs a wall, looking away from it. Walked through, bending when brushed and in a dust devil's wind (`SwayingPlant`). A grown samphire gives a sprig when picked (it is young again) and the sprig plants a new one; a burst milkweed gives 2 silk and a seed (leafy again), 4 silk make a string; the milkweed in flower is bee food (`Blooming`), the starfish flower is not (it smells of carrion). No termite food.
- **The pan finds:** the salt lick (`SaltLickBlock`: fresh, licked, worn; gives 3, 2 or 1 pan salt), the curled mud plates (`MudCrustBlock`, walked over), the desert rose (`DesertRoseBlock`: bud, cluster, giant; gives 1, 2 or 4 crystals, with Silk Touch the rose itself at its size).
- **New land** (`worldgen/FlatsFloraFeature`, after the pans, boulders, trees, bones, old wood and dust; its own chunk only; only on bare ground with nothing on it): samphire in a broken ring along a dried pan's side (the outermost clay and two blocks of ground round it, runs with gaps, its colour in patches), never out on the open flats; mud plates on 7 in 100 of a pan's clay; a salt lick on about 1 in 45 of the clay 3 blocks in from the side (one or two in a big pan, mostly none in a saucer); a desert rose in 1 chunk of 6 that has a pan's side or piled dust (Neon's shares of sizes); a starfish flower or two in 1 chunk of 4, only against something that stands; one or two milkweeds in 1 chunk of 5 on grit or cracked ground away from the pans. `/antcolonies land flats <chunks>` lays them too.
- **Balance:** the flats stay bare. A chunk away from a pan gets a plant about every third chunk (one find to about 28 by 28 blocks); the colour is at the pans, where the ring makes each one a place to walk to.
- **Left out on purpose:** herds coming to lick the salt (no herd lives on the flats; the lick stays as laid), fly clouds at a starfish flower in bloom, the milkweed's drifting silk bits, the logs as termite food or ant shelter (nothing of the termites changes before Termites 2.0). The samphire's colours turn by its round today; with seasons they should turn with the dry season.
- **Found in Neon's files:** the cobbles on log look `c` pointed at a rock picture (`bushveld_tuff.png`) that had never been taken from `neon/studio` (BUGS 665: the pink and black squares the user saw); 32 models built of parts had no `"ambientocclusion": false` (the build's `CompositePartsTest` caught it; set here, asked of Neon in `docs/HANDOFF.md`); a sprout and a young plant have models for shape 0 only, so they keep shape 0 and take their shape as they grow up.
- **Tests** (`ground`): `theFlatsPlantsGoWhereTheyBelong`.

## For the code (where each part goes)

- `SavannaRegion.addLands`: one more cut of the dry savanna's slice by humidity, and its temperature edges 0.04 inside the
  warm band; coast slice left out. Ten biome tags (`DrylandsTest` holds them), `land_check` fingerprints regenerated (only
  biome names may move), `ANTCOLONIES_TESTS` `worldgen`.
- `Drylands.flats(sampler, x, z)`: signed blocks from the border, `(H - h) / slope` with a floor on the slope, read at a
  chunk's corners and slid between them, as the dryness is. `BigSavanna` gate as everywhere.
- `DryGround.Kind` gains dust, hardpan, cracked, grit by Neon's thresholds; `GrassFields.plant` thins by the number and
  runs in both biomes (its feature is gated on `dry_savanna` today).
- `GroundEdgeModel` packs each side's rank in 2 bits (3 grounds at most): turf, ochre, stony, dust, hardpan need 3 (20 bits
  for the sides, 12 for the corners, still one int).
- Every new ground in `minecraft:dirt` with a `SoilRamps` entry; the two track blocks carve into the pan clay's ramp.
- `TreeLands.mayStand` and `TreeLands.woodland` refuse the flats (the second still calls the whole dry savanna woodland:
  left as it is, its own step in the dry-savanna plan).
- `PanSites`: a `wet` beside `site`; `ImpalaHerds`, `WarthogFamilyFeature` and the buffalo's and lions' pans ask `wet`.
- Built in its own copy: `C:\Ant Mod` holds Astra's unsaved termite worker files.

## Unsure, said plainly

- What a grove costs to draw: its faces counted in step 2 (above), the frame time not yet.
- Whether the buff ground looks right in the game's light: seen in step 1.
- About 40 mounds a flat is a sum from their spacing, not a count (the pans are counted, step 3).
- Small pockets (2 to 3% of the flats' ground) are too small for the fade and will read as dusty clearings.

## Later, offered only

Vultures on the dead trees; eagles perching on broken stags; elephants coming to the wet pans. Kopjes stay parked (the
user's and Neon's decision).
