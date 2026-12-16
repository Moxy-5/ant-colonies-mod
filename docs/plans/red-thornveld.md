# The red thornveld (planned 2026-12-14; steps 1 to 4 of 6 built 2026-12-14)

The user, 2026-12-14: "lets plan out adding the next biome to the game look to neons handoff which one do you think would
be better". Two of Neon's four dryland biomes are left: the **red thornveld** (4) and the **rocky boulder steppe** (3).
**Claude's pick: the red thornveld first,** the steppe after it.

**Read with:** Neon's card `docs/handoff/red_thornveld_biome.md` and four-biome plan `docs/plans/drylands-four-biomes.md`
(both on `neon/studio`), our `docs/plans/dry-savanna.md` and `docs/plans/deadwood-flats.md` (how the last biome was made;
this one reuses its parts). **Pictures:** `references/red_thornveld/both_lands_and_map.png` (start here). Neon's six
approved studio pages, three a biome, lay in no branch, and some shapes exist only there; they are saved in
`references/red_thornveld/` and `references/rocky_steppe/`.

## No termites here for now (the user, 2026-12-14)

"I dont want to touch anything with the termites and that means termites dont spawn in these new biomes until termites 2.0 is
finished." So, for the thornveld and the rocky steppe after it:
- **No mounds in them,** one line in `MoundPlaces.holds`; with no mound near, no Matabele ants either.
- **Nothing else of the termites changes:** no new food, no numbers, no behaviour. Leaf litter, twigs, the pink grass and every
  mopane block stay off their food list.
- **The gold plains and the deadwood flats' rim keep the mounds they have** (how Claude reads the words; ask before changing).
  A plains colony by the border may still walk in for the gold grass it already eats.
- What was found out about their food here is kept below under "For Termites 2.0", for Astra.

## Why the thornveld first

| | Red thornveld | Rocky steppe |
|---|---|---|
| Beside what we have | Red earth, copper and green trees, thickets: like nothing in the game yet | Pale tan ground and boulders, near the look of the deadwood flats just built |
| What it gives the animals | Shade, cover and browse. The gold plains and the flats gave nearly all theirs up | Little cover, little food |
| What it can give the termites later | Leaf litter and twigs, where plains colonies have dry grass and one fallen log | Thin soil on bare rock: the poorest mound ground of the four |
| Size (Neon's target) | 25 to 30% of the drylands | 10 to 12% |
| Ready to build | Ground and small plants yes; mopane fully listed; **thorn bushes must be made again from the page** (below) | Plants yes; the corkwood's shape is **only** in the page, as the leadwoods' was |
| Waits for something | No | It is the kopjes' future home, parked till the rock animals |

## What it is

Red bushveld: winding red trails 4 to 8 blocks wide between thorn thickets, small groves of mopane in green, gold and
copper with a carpet of fallen leaves, pockets of gold grass, a lone camel thorn over the scrub. The closed, warm opposite
of the open gold plains.

## Neon's pack against what we have

Checked 2026-12-14: every model, picture and block state of the pack is there and legal. Beside the approved pages:

| Part | State |
|---|---|
| Red earth, ochre earth, gold turf and their ragged edges | In the game already. The gold plains even have small patches of "thorn country" (`DryGround.thorn`), the thornveld's beginning |
| Pebbly red earth, red dust, dust tracks, red dust piles | Ready. Missing: colony slopes (ramps) and the soil tags, as for every new soil |
| Mopane | Ready: five forms, each block listed, whole blocks and leaves like Minecraft's own trees (cheap to draw) |
| Mopane litter, twigs, fallen branch | Ready |
| **Black thorn and sickle bush** | **Not the bushes the user approved.** The page's have many small leaf clusters on many stems, about 3 blocks wide. The files are one leaf ball of four flat pictures, 1.8 wide, its pixels stretched (`references/red_thornveld/bushes_page_and_files.png`). We make them again from the page's own code, as the eagle's nest was |
| Tsamma melon, devil's claw | Ready, close to the page |
| Outlines, invisible guards, perches for the bushes | Not in the pack; ours to make, as for the woodland bushes |
| Red burrow spoil | Not taken: the warthogs' burrows have their own |

Also seen: the plants page still shows an older mopane with carved limbs. The approved one is the cosy one with whole
blocks and hanging corners ("Variant 3"), in `neon_mopane.html`.

### Neon's extras (approved by the user 2026-12-14, `docs/handoff/red_thornveld_extras.md`, `0f266808`)

Pictures: `references/red_thornveld/extras.png`; Neon's two pages beside it. Every file was checked and the plants drawn beside the
page: **this time the files are the plants on the page.**

| Part | What it is | State |
|---|---|---|
| Flame lily | Red and gold flower on a vine, standing, on a wall or up a thorn bush; a tuber to plant | Ready. 278 to 320 faces in flower, half a raisin bush. 22 of its 72 block states are unnamed (sprout and young, on a wall or climbing): ours to fill in |
| Matchstick mistletoe | Hangs under mopane and camel thorn boughs or sits on the bark; orange flowers, red berries | Ready. 186 to 294 faces. 9 of 24 states unnamed, the same small job |
| Rose plume grass | Pink grass, short and tall, fading to silver in the dry season | Ready. 8 faces, as cheap as the gold grass |
| Kalahari truffle | A crack in the red earth, then a lump; three foods: raw, roasted, sliced | Ready. The recipes are ours to write |
| Clay-rubbed mopane bark | The bottom two trunk blocks rubbed red, beside a dust hollow | Ready. Elephants and warthogs do this; we have the warthogs |
| Falling leaves | Copper, gold and green leaves rocking down, more in a gust | Pictures ready. Best as plain Minecraft particles, as its cherry leaves are: at most 48, hard edges |
| Sun specks in the shade, steam off the clay after rain | | Pictures ready. See-through, so drawn in our dust's own batch (`client/dust/DustClouds`), which must learn to draw a picture |
| Red dust on the trails, copper tumbleweeds caught in the thorns | | Ready; both are the flats' own code with another colour |
| Sounds: cicadas, a nightjar, leaves crunching and rustling | | **No sound files.** The page makes them up as it plays. Ours to make from the page's own numbers, or Minecraft's own sounds where one fits |

**The flame lily was waiting for seasons** (the user, 2026-12-02, the favourite of the rain flowers). Neon's is approved now, so it goes
in now. It asks the shared season source as the raisin bush does: today that always answers "rains", so it flowers; once
seasons come it dies back to its tuber in the dry months.

## Where it goes (measured on the four map seeds, offline)

**The rule: the hot side of the dry savanna,** temperature over 0.30, humidity over -0.24, so it never touches the
deadwood flats: gold grass always lies between. Picture: `references/drylands/red_thornveld_map.png`. Every rule tried:
`node tools/drylands/thornveld.js <folder of dumps>`.

| Rule | Share of the drylands | Typical stretch across | Gold plain left | Middle walk from gold grass to red |
|---|---|---|---|---|
| Today | | | 86%, 1,300 across | |
| **Hot side, off the flats (my pick)** | **25%** (by seed 27, 20, 27, 27) | **820** | **61%, 949 across** | **670 blocks** |
| Deep inland, off the flats | 22% | 590 | 64%, 868 | 260 |
| Next to the woodland | 36% | 610, a thin ring | 50%, 757 | |
| One side of the vanished rivers | 43% | 483 | 43%, 478 | |

The hot side gives a few big red countries and leaves the gold plains big; deep inland gives scraps in every savanna. The
price, said plainly: **some savannas will have no thornveld at all,** and the walk to one can be long. `/locate biome` finds
it. The real Kalahari lies toward the desert too. Its border: 34% gold plain, 32% open woodland, 23% other land.
The steppe can take its 10% later and leave the plains about half of the drylands, as Neon's plan wants.

## What must change, seen from both sides

1. **The fade must be a real fade.** On Neon's intro page the turf goes from 93% to 15% between 10 and 14 blocks in: a line.
   Ours thins evenly over the same 40 blocks (my pick).
2. **How red?** Neon's two pages differ: the panorama is 46% red, 34% ochre, 20% grass; the intro's deep end 81% red and 2%
   grass. My pick: the panorama's. The grass feeds the grazers and gives the red something to glow against.
3. **Thickets must leave ways through.** To animals (and the ants later) a bush is a wall. Thickets of 2 to 5 with 4 clear blocks
   between, none on a trail.
4. **The fading needs a second measured border.** `Drylands.intoFlats` is the flats' own number. It becomes one shared
   sum, "blocks inside a land", that both lands give their own limits: one rule, no copy.

## The steps (each one small, seen and tested before the next)

**Step 1, the land and its ground.** The biome with Neon's sky and haze, in the savanna tags, no mounds in it. Red, ochre and
pebbly ground in the panorama's mix, the gold plains' trails running on through it, gold grass only in its turf pockets, **pink
plume grass along the sunny trail rims**, the 40-block fade, raisin bushes at the edge, the dust hollows with their tracks.
`/antcolonies land thornveld 8` lays it round you.
*Look for: is the red right in the game's light, is the fade soft, can you read the trails.*

**Step 2, the mopane.** Groves of 3 to 7 in mixed coats, low browsed ones between, here and there a dead one; each turned,
mirrored and a little taller or shorter, so no two look copied. Leaf litter under them, thick at the middle, and twigs.
**Mistletoe in some of the trees; trunks beside a dust hollow rubbed red.** It stays for good and grows from a seedling as the
shepherd's tree does; cut through, it falls with what hangs on it (my pick, checked first: the falling code is made for our cube
trees, and this one is whole blocks).
*Look for: groves from far off, the shade and leaf carpet underneath.*

**Step 3, the thorns.** Black thorn in three shapes and sickle bush, made from the page and shown to you beside it before
they go in. Thickets with clear lanes. White flowers on a third of the black thorns after rain, pink lanterns and pods on
the sickle bush, **the flame lily climbing some of them**; bees and moths visit all these, as they do the woodland's. Walking into a black
thorn slows you, no hurt (my pick, our own older plan's wait-a-bit thorn). Hares and crickets hide in them.
*Look for: walking a trail between thickets feels closed in, never stuck.*

**Step 4, the small finds and the big trees.** Tsamma melons (picked, eaten, seeds; tortoises and warthogs eat them) and devil's
claw, both also into the tumbleweed's loot, which has waited for them. **Truffles,** rare, under cracked red earth near mopane and melons,
more after rain, with their three foods; the honey badger, who digs for his food already, can dig them up later. Neon's new
silver-stemmed impala lily, which changes that lily everywhere. Lone camel thorns, about one to 100 by 100 blocks, and a rare baobab,
so eagles, bees and tree holes have a home here.

**Step 5, the air and the sounds.** Falling leaves, sun specks, steam after rain, red dust on the trails, copper tumbleweeds caught in
the thorns, leaves crunching underfoot, cicadas at midday, crickets at dusk. All of it only drawn or heard on your own side, gone by 28
blocks, and kept to Minecraft's Particles setting.
*Look for: stand under a grove in the late afternoon, then in a gust.*

**Step 6, the check,** the deadwood flats' own last step with it, as both need the same tools: what really stands on new land, how fast
new land is made and drawn, that no mound stands in the thornveld, which animals live there and where they drink.

**Tests by step** (6 servers, never a full run unasked): 1 `ground`, `worldgen`, `mound`; 2 `trees`; 3 `land`, `bees`;
4 `trees`, `land`, `bees`; 5 the build's own checks; 6 a soak. Films wait for your word.

## Step 1, as built (2026-12-14, `claude/red-thornveld-land`; the user: "Yes, start step 1")

**The land.** `antcolonies:red_thornveld`, the hot side of the dry savanna (`Drylands.THORNS_HOT` 0.30, `THORNS_FROM` -0.24), Neon's
sky and haze, the gold plain's other weather, animals, water pans, burrows and raisin bushes. Nothing else of the world moved: the
land fingerprints changed in the biome's name only. **One number,** `Drylands.intoThornveld` (blocks inside it), is what ground and
grass fade by, over the same 40 blocks as the flats'.

**The ground** (`DryGround.thornveld`): one slow noise lays turf in its highest fifth, worn ochre under it, red earth in the lowest
half (46, 33 and 21 percent deep in, Neon's 46, 34 and 20), so red and gold never meet without ochre between. A block changes over
from the plain's rule to this one at its own depth in the fade, so no line shows. Pebbly red among the red (more on the trails).
- **The trails** are the gold plain's own, running on in and widening to 4 to 7 blocks (side ones 3), bare red.
- **Dust hollows** (`DryGround.hollow`, Neon's): round bowls of fine red dust with tracks, a rim of kicked-up dust round them
  (`red_dust_drift`), beside the trails, about one to 75 by 75 blocks. Looks only so far.
- **Where a pan lies** its trodden ring is red earth, not Minecraft's brown dirt.

**The grass** (`GrassFields.thornveld`): gold grass only on the pockets of turf, tall only in their hearts; **pink rose plume grass**
(`rose_plume_grass`, `tall_rose_plume_grass`) in drifts along the trails' rims, on bare earth too, in Neon's three colours by patches
(mostly fresh pink). It stays as laid (it turns with the seasons once there are any), bends in the wind's devils, burns, hides hares,
grows tall by bone meal and comes away to shears. It is no termite food. About 25 gold and 17 pink tufts a chunk (the gold plain 146).

**Not there, on purpose:** termite mounds and so Matabele (the tag `antcolonies:no_mounds_yet`, read by the mounds' own structure file;
the termites' code is untouched); boulders (my pick: deep soft earth; the rocky steppe is the land for rock); the lone and shepherd's
trees, the woodland's bushes; a new player's first spawn.

`/antcolonies land thornveld <5 to 16>` lays it round you on grass, 2 chunks of gold plain round it.

**Checked:** full build (`RedThornveldTest`: the border, the fade, the shares, nothing on a trail; it draws
`references/drylands/thornveld_map.png`); game tests `ground`, `worldgen`, `TermiteNewLandTests`: all pass but two listed flakes
(BUGS 440, 657). Real new land (seed 1, 256 by 256 blocks round -1600, 1216): counted and drawn with `tools/land_shot.py`
(`references/drylands/thornveld_in_3d.png`, top picture): 50 percent red, 33 ochre, 18 turf; the mounds nearest to six spots in the
thornveld all stand outside it. The rules cost 1.3 ms a chunk (the plain's 0.5). **Not checked:** the running game's own light and haze,
the frame rate; the film `tools/film/red_thornveld_look.film` waits for the user's word.

## Step 2, as built (2026-12-14, `claude/red-thornveld-mopane`; the user: "Sounds perfect go to step 2")

**The trees** (`tree/mopane/MopaneShape`): Neon's approved "cozy draped bushveld" mopane block for block (`MopaneShapeTest` holds them to the
page; change a shape on the page first, then `node tools/mopane_golden.js`): the low browsed scrub (1 in 5), the bushveld one (half), the
tall cathedral one, in olive, ochre and copper. Each is turned, mirrored, its ragged corners its own and one in three without its top layer:
1,163 different crowns in 2,000. One in 11 of the tall ones is a bare grey snag. **Changed from the page (my pick):** a dead one has one
more trunk block, as one of its boughs met the trunk at a corner only and hung in the air with no leaves round it.

**The groves** (`worldgen/MopaneGroves`, `MopaneGroveStructure`): a place to every 48 by 48 blocks, nine in ten held, 3 to 7 trees 5 to 9 blocks
from each other, so crowns touch and you walk under them; low ones between; one in 14 still growing up. They stand off the trails and the
dust hollows, so a trail winds past a grove or through it in the shade. **Where a hollow lies within 12 blocks, the first tree stands beside
it, its bark rubbed red two blocks up.** At the land's edge only low ones, from 14 blocks in, the tall ones from 26. None on a pan or a
mound's place. Counted over four worlds: 92 in 100 groves have 3 trees or more, 4.4 each; the nearest two feet 5.0 blocks apart.

**The floor:** a carpet of fallen leaves, thick to 3 blocks round a trunk and thinning out to 6 (`mopane_leaf_litter`), with twigs (`thornveld_twigs`);
round a dead one its branches and bleached sticks. **Mistletoe** on one tree in five, hanging under the leaves or on the trunk, in leaf,
orange flower and red berry in turn (about 10 days a round); it drops when its branch goes; bees visit its flowers.

**It lives as the shepherd's tree does:** grown from a seedling in about a month (27 days in the test; seedlings come from its leaves, 5 in 100), and
past its young look only an axe ends it. A bough cut off comes down with its leaves; cut through, the tree creaks, falls and lies for
good in its own leaves (real: its heartwood lies for decades). Fire chars the bark and browns the leaves, and they green again. Wood
makes planks. Nothing of it is termite food.

**Commands:** `/antcolonies land thornveld 8` now lays its groves too; `/antcolonies land mopane [scrub|bushveld|cathedral|dead|rubbed|seedling|young|grove] [number]`
puts one, or a grove, in front of you.

**Made quicker while building it:** asking the world's shape for the ground under every fallen leaf took 0.4 s a grove; the leaves now find the
ground of the land already made (`TreePlacer.madeGround`): 22 ms a place of 9 chunks on a test machine with six servers on it.

**Put right in Neon's files:** the leaves are drawn as the page draws them (light on top, shaded below: one file had one picture on all sides);
nine of the hanging mistletoe's block states had no model; its parts would have been drawn solid and shaded black.

**Checked:** the full build; game tests `trees`, `ground`, `worldgen` (117 of 119 passed, the other two alone 3 of 3: the mopane test waited too short, mended; BUGS 664); real new land (seed 1, 256 by 256 blocks round -1600, 1216)
counted and drawn: 23 groves (`references/red_thornveld/mopane_groves_real_land.png`). **Not checked:** the running game's own light, the frame rate; the
film `tools/film/mopane_groves_look.film` waits for the user's word.

## Step 3, as built (2026-12-14, `claude/red-thornveld-bushes`; the user: "start step 3")

**The bushes** are Neon's approved ones, made again from the page's own code (`node tools/thorn_bushes.js game`; `check` holds the files to
the page), as the files in the pack were another shape. Black thorn: the low fan, the crooked fork, the half-dead one, in leaf, in cream
flower or burned; sickle bush: the airy vase in leaf, with pink and yellow lanterns, with curled pods, or burned. Each also has a young
form and a sprout, and grows from a seed. They are rows in the woodland's plant table (`block/plant/WoodlandPlant`), so they flower, burn,
sprout again, feed bees and hide hares by the rules the other bushes keep. Picture beside the page: `references/red_thornveld/bushes_in_game_files.png`.

**The flame lily** stands, leans off a wall or climbs the living bush beside it (`block/lily/LilyRoom.climbing`), bending into its crown. It
grows from a tuber. Its 22 block states with no model are filled in (`node tools/flame_lily.js game`). It is in flower about 4 days in 11
and does not die back until there are seasons.

**The thickets** (`worldgen/ThornThickets` the rule, `ThornThicketFeature` puts them): 2 to 5 bushes with touching crowns, seven in ten of the
thickets beside a trail, often a sickle bush at the fringe. Thick stretches and open glades, as one slow noise says. **Two thickets are never nearer than
four clear blocks**, none stands on a trail or in a dust hollow, and none within 5 blocks of a tree's foot, so the groves stay open underneath.
By the rule 2.1 bushes a chunk; on real land 1.4, as steps, trees, raisin bushes and water take some (Neon's panorama has about 1.5).

**Walking into a black thorn** holds you to under half your pace (0.45 of it) and hurts nobody; a sickle bush lets you through a little slower, as
the woodland's bushes do. Animals plan their way round both. Crickets hide in the black thorn by day, not in the sickle bush (its leaves
are too thin to hide one). Bees visit all three, the hawk moth drinks at the black thorn and the flame lily at night.

**My picks:** the lily climbs any living bush, not only a thorn; the hold of 0.45; no crickets in the sickle bush; the stretches and glades;
cream flowers on about a third of the black thorns until seasons come.

**Put right on the way:** a bush laid in tall grass could leave half a grass plant hanging in the air (the raisin bushes' too).

**Commands:** `/antcolonies land thornveld 8` lays the thickets too; `/antcolonies land thicket [number]` puts one in front of you;
`/antcolonies bush black_thorn|sickle_bush|flame_lily <stage> [form] [facing]`.

**Checked:** the full build; game tests `land`, `bees`, `ground` (the nine that failed: one the test's own list of plants, mended; the others are on
the list already); real new land (seed 1, 256 by 256 blocks round -1600, 1216) counted and drawn: 362 bushes, 38 flame lilies, no grass
left hanging, and **an animal two blocks wide reaches every free spot** (`references/red_thornveld/thorns_real_land.png`); 1.1 to 1.3 ms a
chunk. **Not checked:** the running game's own light and the frame rate; the film `tools/film/thorn_thickets_look.film` waits for the user's
word. "Feels closed in" is for the user's eye: the land is as open as Neon's picture, and one number (`ThornThickets.CELL`) packs it tighter.

## Step 4, as built (2026-12-14, `claude/red-thornveld-finds`; the user: "Sounds good start")

Picture of real new land: `references/red_thornveld/finds_and_giants_real_land.png` (seed 1 round -1600, 1216; the baobab in it was put there by
the command).

**The small finds** (`block/thornveld/`, `registry/ThornveldFindBlocks`), Neon's files as they came:
- **Tsamma melon:** sprout, vine, flowering, ripe, about 3, 3, 3 and 6 days. Picked by hand it gives its 2 melons and is a vine again; broken,
  its melons and seeds. A melon cuts into 4 slices (a quick bite each), a slice into a seed.
- **Devil's claw:** sprout, leaves, magenta trumpets, pod, about 3, 4, 4 and 5 days. Picked it gives its hooked pod; a pod gives 2 seeds.
- Both grow on grass, dirt and any earth; bees visit them in flower; no new flowers in the dry season once there are seasons.
- **Truffles** (`TruffleBlock`): cracked red earth with a truffle under it. It swells **only while it rains in the world** (rain falls in this
  land too: corrected in step 5), about a stage for a day of rain: cracks, one showing, two lying bare. Picked, the place stays and gives
  more after the next rains; dug up, it is gone. Eaten raw, cut in 2 slices, or roasted over any fire (the best of the three).
- **Who eats the melons:** a leopard tortoise or a warthog out grazing smells ripe melons 12 blocks off, goes to them before any grass and eats them;
  the vine stays (`Grazing.fruit`). Nobody eats the claw. The honey badger digging up truffles waits ("Later").
- **In the tumbleweeds:** melon seeds and the devil's claw's pod have joined their loot, the seeds' share as it was.

**Where new land lays them** (`worldgen/ThornveldFindsFeature`): on open red or ochre earth, off the trails and hollows; melons 1 to 3 vines a patch under
the open sky; a truffle 2 to 6 blocks from a mopane's foot or beside a melon vine. On real land (422 chunks): 63 vines, 20 claws, 15 truffle
spots, so a patch of melons about every 60 blocks and a truffle about every 85; 0.12 ms a chunk.

**The big trees** (`worldgen/ThornveldTrees` the rule, the structure `thornveld_tree`): one lone giant to about 105 by 105 blocks well inside the land (none within 40
of its edge), nine camel thorns to a baobab, about a third of them ancient, one in 13 dead. Off the trails and dust hollows; mopanes keep 10 blocks off a
camel thorn's foot and 15 off a baobab's. **A baobab stands on its bare red apron,** about 11 blocks out from its middle, no grass or bush on it. They are
ordinary trees of the tree book: they grow, die and fall, hold eagles, tree holes and wild hives (two of those round the spot above have one), and a
seedling comes up where no other giant lives within 80 blocks.

**The impala lily** is Neon's silver-stemmed one now (`tools/savanna_lilies.py game`), everywhere it grows.

**Commands:** `/antcolonies land thornveld 8` lays it all; `/antcolonies land find melon|claw|truffle` puts a ripe one 3 blocks in front of you;
`/antcolonies land giant [camel_thorn|baobab] [number]` a big tree 20 blocks ahead.

**My picks:** every number above; warthogs and tortoises choosing melons over grass; the truffle growing by the world's rain; the apron's width.

**Checked:** the full build; game tests `trees`, `land`, `bees`, `ground` (six failed: five are on the list already with the same
messages, the sixth passed alone 3 of 3, BUGS 668) and `worldgen` (all passed: on the map seeds 91 giants, the nearest two 55 apart, the nearest mopane 10 off a trunk); real new land counted and drawn.
**Not checked:** the running game's own light and the frame rate; the film `tools/film/thornveld_finds_look.film` waits for the user's word.

## Step 5, as built (2026-12-14, `claude/red-thornveld-air`; the user: "start step 5", and of the sounds: "put extra care into the sounds sounding good and realistic you can also use sounds you find online")

**What was really there, against the plan:**
- **Rain does fall here.** The land's own file says none does, and step 4's notes believed it; but the mod adds rain to every savanna (`savanna_rain`,
  M8.5), this one too. So steam after rain works as planned. A game test holds it now (`rainFallsInTheRedThornveld`).
- **The copper tumbleweeds cannot be "only drawn".** The rolling ones are real things you can open, so the copper ones are too. Everything else of this
  step is drawn or heard on your own side only.
- **The effects ask the blocks, not the biome:** leaves fall where a mopane crown is, steam rises off red clay, cicadas sing in crowns. So they fade
  where the land does, work on land the command laid, and a mopane you plant elsewhere drops its leaves and has its singers too.

**Drawn** (`client/dust/GroveAir` the rule, `LevelCanopy` the blocks, `ThornveldAir` the ticker):
- **Falling leaves** (`client/MopaneLeafParticle`, `LeafFall`): Neon's five pictures in the colour of the crown they leave, rocking down with the wind,
  about 16 over the page's 16 by 16 blocks in still air and 38 in a gust (Neon's 18 and 42), 120 at most; they lie 2 seconds on the ground and fade.
- **Sun specks** in the shade under crowns, brightest in the late afternoon, 80 at most. **Steam** off the red clay for two minutes after a rain of 10 seconds or more,
  in daylight, 80 wisps at most; gold grass and shaded ground give none. Both in the dust's own batch (`DustBits`, which can draw a picture now).
- **Red dust** blows off the trails and dust hollows as the flats' does, in three reds, with copper straws; over the bare red earth beside it blows on.
- All of it is gone by 28 blocks, thins by the Particles setting (the sounds do not), and leaves and specks stop in the rain.

**Copper tumbleweeds** (`weather/TumbleweedEntity.Colour`): the dusty ground round a player is kept stocked with them, never two within 32 blocks (the flats': 16). They find what the
gold ones do. **A grown black thorn or sickle bush now hooks any tumbleweed blown into it,** gold and silver too: it hangs shuddering in the crown for 10 to 30
seconds and then till a strong gust tears it out over the top. `/antcolonies land tumbleweed copper`.

**Heard** (`client/dust/GroveVoices`; files in `sounds/ambient/thornveld/`, made by `python -I tools/thornveld_sounds.py <folder>`):
- Real recordings under free licences, cut, cleaned, levelled and looped, in place of sounds made from the page's numbers; who recorded each is in
  `sounds/ambient/thornveld/credits.txt`, which ships with the mod (six of the nine ask for nothing, three need only the name there). Two are cicadas of southern Africa's
  woodland, one is a cricket of Botswana, and the bird is the fiery-necked nightjar itself.
- **Cicadas** 9:00 to 17:30 and **crickets** 17:45 to sunrise, up to 3 of each near you, at least 7 blocks apart, singing in bouts; one falls silent when you walk right up to it.
- **The nightjar** calls by dusk and before dawn, every 35 to 110 seconds, 14 to 22 blocks off.
- **The crowns rustle** by the same wind that blows the dust, loudest in a gust (heard to 20 blocks). **Leaves crunch** under anyone who walks on the leaf carpet or the twigs, seven
  steps of real dry leaves, about as loud as Minecraft's gravel.
- All are in the "Ambient/Environment" volume slider but the footsteps, carry 28 blocks, and have subtitles.

**My picks:** every number above; real recordings over made ones; crickets and the nightjar in the thornveld's groves only; sickle bushes hooking tumbleweeds too.

**Changed after the user's listen (2026-12-14, `claude/thornveld-wind`, below):** the nightjar is gone and the wind is new.

**Checked:** the build and its checks (`GroveAirTest`, `SoundFilesTest`, `BlowingDustTest`); game tests `ground` (all passed but BUGS 666, on the list: a test of the flats' dust piles asking too exact a number, its cause found now); a grove drawn offline
with its leaves, specks and steam: `references/red_thornveld/air_offline.png`. **Cost:** the rule 0.01 to 0.02 ms a tick and reading the blocks about 0.03 ms a tick, measured in tests (a tick is 50 ms); in play `-PdustCost` prints it, on your own side; nothing new runs
on the server but the copper tumbleweeds.
**Not checked:** how any of it sounds in play (Claude measured loudness, pitch and loop joins, and cannot hear), and how it looks in the running game; the film
`tools/film/thornveld_air_look.film` waits for the user's word.

## Step 5, after the user's listen (2026-12-14, `claude/thornveld-wind`; the user: "im in love with these sounds", two things)
- **The nightjar taken out** ("that piercing loud sound it just doesnt fit minecraft"): it was the loudest of them, its loudest moments about 8 decibels over the crickets and the wind.
  Its files, its hours and its code are gone; the recording stays in git (`2e8346b2`).
- **The wind remade** (the user: too one-sided in earbuds, the ear turned away "should still be able to hear 65% of it"; and "it just sounds far away and it just gets louder
  while still being far away"). Measured first, with the game's own sound library played off-screen (OpenAL Soft 1.23.1, `scratchpad` only): with the tree straight to one
  side, the ear turned away heard nothing at all (Minecraft's plain stereo: 0 from 60 to 120 degrees off, 38 to 50% with its Directional Audio on, the user's off);
  and the old sound had nothing below 250 Hz and was one in both ears, while real wind is deep and differs in each ear. So the wind is now three parts
  (`GroveAir.Wind`, `GroveVoices`): **the air** (`wind_air`, deep, two channels, from TRP's two-microphone recording of wind in trees, freesound 717552) and **the leaves overhead**
  (`wind_leaves`, two channels, bruno.auzet's gusts in a tree, freesound 714265) all round the listener, and **the nearest tree** (`canopy_rustle`, one channel, from the same tree
  recording) in its place, heard to 28 blocks. A gust swells the air about 7 decibels and the leaves about 20, as the real recordings do (7 and 15 there): the hiss right by you
  is what makes it near. The tree is as loud as makes the far ear hear `Wind.FAR_EAR` = 65% of the near one, at any distance and gust; the leaves are heard only within 18 blocks.
- **Measured through the game's sound library:** with the tree 6 blocks to the right the far ear 62 to 68% (70 to 79% with Directional Audio on); in a full gust the near ear as
  loud as before (within a decibel); a lull 13 decibels under a gust where it was 18 (the old lulls near silent). The clips: `references/red_thornveld/wind_before_after.html`.
- **My picks:** the recordings and their stretches (the clean ones, no cracks); how fast each part swells; the leaves' 18 blocks; only the wind made wider, the insects left
  pin-pointed (a cricket is one spot). The pitch no longer rises with the wind (a real gust does not do that).
- **Not checked:** how it sounds in the game itself (Claude cannot hear; the numbers above are from the same library the game uses).

## For the code (where each part goes)

- `SavannaRegion.addLands`: the dry savanna's slice cut once more, by temperature 0.30 and humidity -0.24; the 11 tags and
  the biome modifiers that name the deadwood flats (`DrylandsTest`); `land_check` fingerprints regenerated (only names may move).
- `Drylands`: `intoFlats` and a new `intoThornveld` through one shared measure; `Corners` as today.
- `DryGround.kind`: deep in, the thorn number is lifted to 1 and the openings grow till they join; a new kind for pebbly red
  earth; `GroundBlocks` gets ramps for the new soils, all in `minecraft:dirt`. `GroundEdgeModel` has the red edge already.
- `GrassFields.plant`: the fields' edge raised by the number, as on the flats; tall grass only in deep pockets.
- `TreeLands`: the one place for trees. `mayStand` refuses all the drylands today; the thornveld needs its own answer for
  the camel thorn and the baobab. Mopane groves as pieces of the giant trees' kind, so herds and bushes keep off them.
- Everything gated on `DRYLANDS` (grass, boulders, wind) read once more: 23 code files name these lands.
- Bushes: `WoodlandBushBlock`'s table rows, guards and climbing lines; a maker script that reads the page, and a check that
  holds the files to it.
- `MoundPlaces.holds`: no mound where the biome is one of a new tag, `antcolonies:no_mounds_yet`; Termites 2.0 empties the tag. A test
  holds it. Mopane wood must not slip into the termites' food by a shared tag (`termite_wood`, logs): the same test asks.
- Rose plume grass: the gold grass's block with a `stage`, in `GrassFields`' one rule, bent by `LilySway` as all our grass is.
- Take Neon's files one by one from `neon/studio` `0f266808`; the six pages are saved in `references/`.
- Built in its own copy: `C:\Ant Mod` holds Astra's unsaved termite worker files.

## Unsure, said plainly

- The map was read every 32 blocks and no Large Biomes world was looked at.
- The thickets' cost is counted, not filmed: about 450 faces a chunk, less than the plain's grass ("Step 3, as built").
- The cicadas, crickets, nightjar, rustle and crunch: real recordings since step 5; how they sit together in play is for your ear.
- Open caves (BUGS 660) showed in the red earth as on the gold plains; fixed 2026-12-15 (`worldgen/CaveRoof`).

## For Termites 2.0 (Astra's; nothing of it built here)

- **Mopane, black thorn and sickle bush wood is no food (strict realism).** The sources found call all three termite resistant, cut for
  fence posts for that reason ([SANBI](https://pza.sanbi.org/node/9638),
  [PROTA on mopane](https://uses.plantnet-project.org/en/Colophospermum_mopane_(PROTA)),
  [PROTA on sickle bush](https://uses.plantnet-project.org/en/Dichrostachys_cinerea_(PROTA)); reference books, no lab tests seen).
- **The leaf litter and the twigs would be.** *Macrotermes* eat what their land offers: grass on open land, tree litter where it is
  wooded, and woody food serves them better ([2022 study](https://pmc.ncbi.nlm.nih.gov/articles/PMC8928904/)). Claude's suggestion: thick
  litter 4 pieces, sparse 2, twigs 6, where a dry tuft is 4. Nothing found names mopane leaves as such.
- **Mounds belong here.** A survey of northern Kruger, mopane country, found *Macrotermes* at about 0.73 mounds a hectare, liking sandy
  granite soil better than heavy clay ([Meyer 1999](https://repository.up.ac.za/handle/2263/27703)); a Zimbabwe study saw no
  difference between soils (read as summaries, not the papers).
- A raid has to find its way through the thickets: lanes of 4 clear blocks are kept for it from step 3.

## Later, offered only

The honey badger digging up truffles (he digs grubs already, `animal/HoneyBadgerGoals`); impala and other antelope at the melons; the claw's pod hooking on to a passing hoof.
Parked by the user on Neon's card: antlion pits (they belong with the termites), weaver birds and their nests, the starfish flower.
Elephants pushing over mopane and dusting in the hollows (Neon has an elephant card; the hollows' tracks are theirs).
Warthogs rolling in the red dust. Mopane worms. Then the rocky steppe, and the kopjes with their animals.
