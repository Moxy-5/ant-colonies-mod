# The red thornveld (planned 2026-12-14; nothing built yet)

The user, 2026-12-14: "lets plan out adding the next biome to the game look to neons handoff which one do you think would
be better". Two of Neon's four dryland biomes are left: the **red thornveld** (4) and the **rocky boulder steppe** (3).
**Claude's pick: the red thornveld first,** the steppe after it.

**Read with:** Neon's card `docs/handoff/red_thornveld_biome.md` and four-biome plan `docs/plans/drylands-four-biomes.md`
(both on `neon/studio`), our `docs/plans/dry-savanna.md` and `docs/plans/deadwood-flats.md` (how the last biome was made;
this one reuses its parts). **Pictures:** `references/red_thornveld/both_lands_and_map.png` (start here). Neon's six
approved studio pages, three a biome, lay in no branch, and some shapes exist only there; they are saved in
`references/red_thornveld/` and `references/rocky_steppe/`.

## Why the thornveld first

| | Red thornveld | Rocky steppe |
|---|---|---|
| Beside what we have | Red earth, copper and green trees, thickets: like nothing in the game yet | Pale tan ground and boulders, near the look of the deadwood flats just built |
| What it gives the animals | Shade, cover and browse. The gold plains and the flats gave nearly all theirs up | Little cover, little food |
| What it gives the termites | Leaf litter and twigs. Plains colonies have dry grass and one fallen log, flats colonies no wood at all | Thin soil on bare rock: the poorest mound ground of the four |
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

1. **Mopane wood is not termite food (strict realism).** Neon's card calls the fallen wood termite food. In the sources
   found, mopane, black thorn and sickle bush wood are all termite resistant and cut for fence posts for that reason
   ([SANBI](https://pza.sanbi.org/node/9638), [PROTA on mopane](https://uses.plantnet-project.org/en/Colophospermum_mopane_(PROTA)),
   [PROTA on sickle bush](https://uses.plantnet-project.org/en/Dichrostachys_cinerea_(PROTA)); reference books, no lab
   tests seen). So dead mopane trunks stay out of the food lists, as leadwood does.
2. **They eat the leaf litter and the twigs instead.** *Macrotermes* eat what their land offers: grass on open land, tree
   litter where it is wooded, and woody food serves them better
   ([2022 study](https://pmc.ncbi.nlm.nih.gov/articles/PMC8928904/)). So a thornveld colony lives on fallen mopane leaves and a
   plains colony on dry grass, with no new rule: two lines in the food list. Nothing found names mopane leaves as such.
3. **The mounds stay as on the plains.** A survey of northern Kruger, mopane country, found *Macrotermes* at about 0.73 mounds a
   hectare, liking sandy granite soil better than heavy clay ([Meyer 1999](https://repository.up.ac.za/handle/2263/27703));
   a Zimbabwe study saw no difference between soils (read as summaries, not the papers). Nothing there says mounds should be
   fewer here. Astra owns their future; told in the handoff.
4. **The fade must be a real fade.** On Neon's intro page the turf goes from 93% to 15% between 10 and 14 blocks in: a line.
   Ours thins evenly over the same 40 blocks (my pick).
5. **How red?** Neon's two pages differ: the panorama is 46% red, 34% ochre, 20% grass; the intro's deep end 81% red and 2%
   grass. My pick: the panorama's. The grass feeds the grazers and termites and gives the red something to glow against.
6. **Thickets must leave ways through.** To animals and ants a bush is a wall. Thickets of 2 to 5 with 4 clear blocks
   between, none on a trail (checked in step 3 with a raid marching through).
7. **The fading needs a second measured border.** `Drylands.intoFlats` is the flats' own number. It becomes one shared
   sum, "blocks inside a land", that both lands give their own limits: one rule, no copy.

## The steps (each one small, seen and tested before the next)

**Step 1, the land and its ground.** The biome with Neon's sky and haze, in the savanna tags. Red, ochre and pebbly ground in
the panorama's mix, the gold plains' trails running on through it, grass only in its turf pockets, the 40-block fade.
Raisin bushes along the rim. The dust hollows with their tracks. `/antcolonies land thornveld 8` lays it round you.
*Look for: is the red right in the game's light, is the fade soft, can you read the trails.*

**Step 2, the mopane.** Groves of 3 to 7 in mixed coats, low browsed ones between, here and there a dead one; each turned,
mirrored and a little taller or shorter, so no two look copied. Litter under them, thick at the middle, and twigs. It stays
for good and grows from a seedling as the shepherd's tree does; cut through, it falls (my pick, checked first: the falling
code is made for our cube trees, and this one is whole blocks). Litter and twigs become termite food.
*Look for: groves from far off, the shade and leaf carpet underneath.*

**Step 3, the thorns.** Black thorn in three shapes and sickle bush, made from the page and shown to you beside it before
they go in. Thickets with clear lanes. White flowers on a third of the black thorns after rain, pink lanterns and pods on
the sickle bush; bees and moths visit them. Walking into a black thorn slows you, no hurt (my pick, our own older plan's
wait-a-bit thorn). Hares and crickets hide in them.
*Look for: walking a trail between thickets feels closed in, never stuck.*

**Step 4, the small finds and the big trees.** Tsamma melons (picked, eaten, seeds; tortoises and warthogs eat them) and devil's
claw, both also into the tumbleweed's loot, which has waited for them. Neon's new silver-stemmed impala lily, which
changes that lily everywhere. Lone camel thorns, about one to 100 by 100 blocks, and a rare baobab, so eagles, bees and
tree holes have a home here.

**Step 5, the check,** the deadwood flats' own step 5 with it, as both need the same tools: what really stands on new land,
how fast new land is made and drawn, whether colonies in the thornveld, on the plains and at the flats' rim are fed, whether a
raid gets through the thickets, which animals live there and where they drink. Then the red tumbleweed and red dust, if
you want them.

**Tests by step** (6 servers, never a full run unasked): 1 `ground`, `worldgen`, `mound`; 2 `trees`, `termitefood`, `away`;
3 `land`, `legs`, `raids`; 4 `trees`, `land`, `bees`; 5 a soak. Films wait for your word.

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
- `macrotermes.json` `food`: litter thick 4 pieces, sparse 2, twigs 6, the fallen branch 8 (my picks; a dry tuft is 4).
- Built in its own copy: `C:\Ant Mod` holds Astra's unsaved termite worker files.

## Unsure, said plainly

- The map was read every 32 blocks and no Large Biomes world was looked at.
- What the thickets cost to draw and to walk round: counted in step 3, before they go into new land.
- Whether litter makes thornveld colonies too rich beside the plains: step 5 counts food per mound.
- Open caves (BUGS 660) will show in the red earth as on the gold plains till that bug has its own fix.

## Later, offered only

Elephants pushing over mopane and dusting in the hollows (Neon has an elephant card; the hollows' tracks are theirs).
Warthogs rolling in the red dust. Mopane worms. Then the rocky steppe, and the kopjes with their animals.
