# The dry savanna, the user's "outback" (planned 2026-12-07; step 1, the map, built 2026-12-12)

The user, 2026-12-07: "there's a big part of the real savannah ... completely missing from our savannah. Everything is
green and has trees, which makes sense close to the river, but on the outskirts, the outback, that's what we're missing.
There's animals and plants that only live in the outback ... I want the outback to be the biggest part of it just like
real life." Also asked: would making the biome bigger be a good idea? Then talked through with the user the same day
(no building, the user's ask); **the decisions are in "Decided with the user" just below**, the rest of the page is the
reasons and the steps.

Read with: `docs/plans/big-savannas-big-rivers.md` (how the savanna's size and rivers were made),
`docs/plans/land-animal-homes.md` (where animals live), `docs/LIVING-THINGS.md` (the kopjes parked 2026-12-02 as a
structure, not a section; the colour bands noted then: river, floodplain green, edge, gold open savanna, dry ridges).
The picture page: `references/dry_savanna_plan.html`, the artifact "The Dry Savanna Plan".

## Decided with the user (2026-12-07)

- **The order of the work (the user's):** 1. the **woodland** first, made as good as possible (its plants, flowers and
  animals, and the habitat likings), while waiting for the next model; 2. the **dry savanna** (the map, the look, its
  trees and plants) and the animals that belong out there moved over to it; 3. the **termite and Matabele revamp**.
  Claude's check: this order works. The revamp then writes "where mounds stand" once, on the real lands (see "The
  termites, for the revamp"), instead of the dry savanna placing mounds and the revamp redoing it. So the dry-savanna
  steps leave the mounds' placing as it is, and the termite balance is judged in the revamp.
- **The split stays as planned:** dry savanna about 60 percent of a savanna, woodland about 30, river and floodplain
  about 10 (the user: "the numbers were perfect").
- **The savanna grows to about 3,200 blocks across** (typical, from about 2,800), for more woodland without less dry
  land. Cost, Claude's rough estimate from the last growth (1.5 times wider took the share from 21.6 to 28.6 percent):
  savanna about 31 percent of all land, a little past the 30 percent limit of 2026-11-16, taken from forest and jungle.
  The step 1 maps measure the real figure. Rivers keep their spacing (their own noise): a bigger savanna holds more
  rivers and more dry stretches, not longer ones.
- **A wooded side and a dry side to each savanna:** the wetness rule made strong. In the wetter part of a savanna the
  woodland reaches far from the rivers (some gaps nearly all woodland); in the drier part it is a thin green ribbon with
  about 400 to 450 blocks of open dry land between rivers, the deep outback.
- **The fade from woodland to dry land is gradual, 200 to 250 blocks** (the user's number), **but every gap between two
  rivers keeps a true dry core** (about 150 blocks, my pick) **and a true woodland band by the river**; where a gap is
  too narrow for both, the fade shortens just enough. So the wet side has long slow fades, the dry side shorter ones
  with long stretches of deep outback.
- **Animals keep to their habitats by liking, not by walls (the user's idea):** each animal has a liking for each land
  (floodplain, woodland, dry savanna), one shared rule; a specialist hardly leaves its land, a generalist roams all and
  leans to its favourite (below, "Habitat likings").
- **Every new woodland thing is marked woodland from the day it is built** (Claude's note, agreed): until step 1 makes
  the lands, the woodland is the whole savanna, so a woodland tree says so in `TreeLands` and a woodland animal in its
  liking; when the dry savanna comes they keep out of it with nothing to redo.
- **Still open:** which of the new trees and plants to make first (the lists below), and which woodland animals first
  (the user wants all of them in time).

## Is the guess right? (the real savanna)

- **Mostly yes.** Across a region, rain decides how many trees a savanna holds: below about 650 mm of rain a year the
  most tree cover a savanna can have goes up with the rain (Sankaran and others, Nature 2005, 854 sites across Africa;
  the edge is fuzzy, 650 give or take 134 mm). Drier land: fewer, smaller, thornier trees, shorter grass in tufts with
  bare earth between.
- **Rivers break that rule.** Water under the ground lets big trees line a river right through dry country (riverine
  woodland), so a dry savanna has green ribbons along its rivers and wide dry land between them. Away from the rivers,
  the land is what the rain allows: that dry land is most of the ground.
- **How woodland turns into dry land, walking out:** the trees change kind first (broad leaves to fine thorny leaves),
  then shrink and spread apart (touching, scattered, lone); the woodland breaks into islands on termite mounds (richer
  soil) and along small gullies, with green fingers reaching out along them; the grass gets shorter and patchier until
  red earth shows. Sometimes the change is sharp (a seep line on a slope where trees stop), the exception. The edge is
  the richest place: grazers from the open, browsers from the trees, hunters between.
- **Its real names:** bushveld and thornveld in southern Africa, the nyika bushland in Kenya, the Kalahari's red sand
  savanna. "Outback" is Australia's word for the same kind of land. My pick for the game's name: **Dry Savanna**
  (`antcolonies:dry_savanna`); the user can rename it.
- **What our savanna is today:** Minecraft's own savanna colour (a yellow-green) with a giant tree every few chunks and
  young trees between: the wetter, wooded kind. That is the woodland of this plan.
- **Things already in the mod that really belong to dry country:** the camel thorn (the Kalahari's own tree), the
  baobab, the raisin bush (*Grewia flava* is the Kalahari raisin), the impala lily (the desert rose), the armored ground
  cricket, the king baboon spider, the scrub hare. The dry savanna gives them their proper home.

### The ants and termites there (strict realism)
- **Mounds follow drainage, not rain.** In Kruger, along 250 km from wetter to drier land, Macrotermes mound numbers did
  not follow rainfall (Levick and others 2010; Davies and others 2014): mounds stand on well-drained ground. In wetter
  land they keep to the crests; in the driest they spread over the whole slope, and more of them are lived in. Near
  rivers few, on floodplains almost none. Real average there about 0.46 mounds a hectare, about 2 on crests; ours about
  1.1 (one per 96 blocks). Heat is not the draw: a big colony holds its nest near 30 degrees whatever the weather.
- **Macrotermes lives well into dry savanna:** *M. michaelseni* was studied by Turner in semi-arid savanna in northern
  Namibia, about 450 mm of rain a year, and a 2010 study there found its lived-in mounds evenly spaced (neighbours fight
  over the ground between; mounds closer together were smaller).
- **Woodland mounds look different (Claude's favourite; the user has not said):** in a West African park *M. bellicosus* builds simple round
  mounds in shady gallery forest and the tall turreted cathedrals in open savanna; cutting the shade made the forest
  mounds grow turrets (Korb and Linsenmair). Our woodland termites could build domes, the dry land's cathedrals: real,
  no new species. For the revamp.
- **The Matabele ant lives across sub-Saharan Africa** (25 degrees south to 12 north), studied in moist West Africa, dry
  Kenya and hot, arid reserves in South Africa's far north (Maremani, Musina); its prey changes with the place
  (*Macrotermes*, *Odontotermes*, *Microtermes*, *Pseudacanthotermes*). It follows the termites and nests in dead
  mounds, so where most mounds are, most Matabele are. Whether it reaches the driest Kalahari I could not confirm.
- **Colony insects only dry country has** (each a big project of its own, the user's call, none in the steps below):
  - **Harvester termite** (*Hodotermes mossambicus*): forages in the open mainly by day in the cool season, switching to
    nights when the rains start; cuts grass and carries the pieces down; nests from near the surface to more than 6 m
    deep, no mound; does better on bare ground than in thick grass. Unusual for a termite: dark workers with eyes.
    Termites a player can watch by day.
  - **Snouted harvester termite** (*Trinervitermes*): small dome mounds in the grass, grass stored under the mound's
    skin, soldiers with a nozzle head that spray a sticky defence, night foraging guarded by soldiers. The aardwolf's
    main food (reported up to 300,000 in a night): the aardwolf comes with this termite, as it does not really live on
    Macrotermes.
  - **East African harvester ant** (*Messor cephalotes*; Ethiopia, Kenya, Tanzania): warm, sunny open ground,
    collects and stores seeds; a Tanzanian study blamed it for bare patches. An African harvester, if the harvester
    ant's code (kept at the tag `harvester-last`) should ever come back.

## How it would be done (the Minecraft half)

**New biomes,** because the look that matters most (the grass and leaf colours, the haze) is a biome setting, F3 shows
it, other mods understand it, and Minecraft blends the colours over a few blocks where two biomes meet. They join the
savanna's tags (`#minecraft:is_savanna`), so everything already laid in savannas (mounds, dry grass, pans, wallows,
spiders, hares, insects, warthogs) follows them with no change.
- `antcolonies:dry_savanna` (straw gold) and, between it and the woodland, **an open woodland** (`antcolonies:open_woodland`,
  my pick of name) with an in-between colour: Minecraft blends colour over only a few blocks, so three colour steps
  read as one long fade where two would read as a line.

**Where it goes, one rule:** *how far the woodland reaches from a river depends on how wet that part of the land is.*
- Minecraft draws rivers where its "weirdness" noise crosses zero; the floodplain is already the band within 0.15 of
  zero (`SavannaRegion`). Today's savanna stays as the **woodland** band further out, then the open woodland, and past
  it the land becomes dry savanna.
- How wide the woodland is comes from the humidity noise (Minecraft's wetness map): broad woodland round rivers in the
  wetter part of a savanna, a thin green ribbon in the driest part. One table in the biome code, sliced the same way the
  rivers' widths already are by how far inland (`INLAND_EDGES`).
- Rejected: a dry savanna by wetness alone (big dry regions with no green along their rivers); by river distance alone
  (every river's woodland the same width, which looks made); no biome at all, only plants placed by distance to water
  (no colour change, and a distance measure at every spot of new land).

**One dryness number for the fade:** every spot gets a dryness from 0 (deep woodland) to 1 (deep dry land), worked out
from the same noise that places the bands, so it has no hard line anywhere. One place in the code answers it (as
`TreeLands` answers where a tree may stand), and everything that changes over the fade reads it: how many trees, how big,
which kinds (broad-leaved fading out, thorny fading in), bare-earth patches, grass height, and the animals' likings.
The 200 to 250 block fade and the dry core in every gap are this number's shape. **Islands and fingers:** tree clumps
kept on termite mounds (the raisin bushes already gather at mounds' feet) and tree lines along low ground reaching out
into the dry land, so the edge never looks ruled.

**The ground** is laid by a feature on the top layer, never a surface rule (a surface rule switches TerraBlender's slow
chooser back on: 18 percent of all world making, measured 2026-11-10, `worldgen/PlainSurface`).

**What it does not touch:** the land's shape (the flattening reads the climate, not the biome, so the ground is as flat
as now); the ticking game (a biome costs nothing a tick); old land (chunks already made keep their biome: a new world for
the clean look; new chunks beside old ones may show a colour seam).

## Size

- **Today** (`docs/plans/big-savannas-big-rivers.md`, step 2a, four test maps 16,384 blocks square): a typical savanna
  about 2,800 blocks across (2,264 to 3,133 by seed), the biggest about 5,500, small scraps under 1,000 (637 of them, 5
  percent of savanna ground). Savanna **28.6 percent of all land**, jungle 0.7.
- **Decided: about 3,200** (above). Across 3,200 blocks roughly 1,900 of dry savanna, 950 of woodland (with the open
  woodland), 320 of river and floodplain, over several stretches. Between two rivers (about 500 apart, a guess the step 1
  maps measure): water about 24, floodplain about 20 a side, woodland from a 20 to 30 block ribbon to most of the gap,
  the dry core at least about 150.
- **Large Biomes** (picked when making a world) draws every biome 4 times as wide, a typical savanna about 11,000
  blocks; the mod already shapes that land (`worldgen/density_function/overworld_large_biomes`), step 1 maps one.
  Neither Minecraft nor the mod promises a biome within any distance: `/locate biome` looks 6,400 blocks out, the mod's
  spawn search for a big savanna `SavannaConfig.SPAWN_SEARCH_RADIUS` (default 6,400, up to 32,000). In Large Biomes a big
  savanna may come only about every 16,000 blocks, so the spawn search could miss (my guess, not measured): step 1
  checks, and the fix would be a wider search in Large Biomes worlds.

## Habitat likings (built in the woodland phase, the user's "habitats")

- **One row of numbers an animal:** its liking for floodplain, woodland and dry savanna (the open woodland between,
  read from the dryness number). Where it picks somewhere to wander, graze, browse or rest, it leans to the land it
  likes; nothing walls it in. One shared rule in the framework's animal kit, every animal's row in its own data.
  Specialists (an oryx: woodland near zero) almost never cross; generalists (the lion) go everywhere, leaning one way.
  Animals with homes already (buffalo within about 24 blocks of their pan) keep them; the liking shapes their roaming.
- **The lions live on the edges:** a Serengeti study found lions choose where prey is easiest to catch (near water,
  cover, river and woodland edges), not where it is most plentiful. So the lions' liking peaks where woodland meets dry
  savanna, near water.
- **Until the lands exist** (dry savanna step 1), every spot answers "woodland", so the likings change nothing in play;
  the rows are written as each animal is built and start working with the map.
- First rows (my picks, the user can change any): impala woodland, its edges and water; buffalo floodplain and
  woodland, to the pans anywhere; warthog open woodland and dry savanna (short grass, burrows); scrub hare dry savanna
  and edges; the spider and its insects dry savanna; eagles wherever the big trees are; the hippo, crocodile, otter,
  monitor and python the river and floodplain.

## The woodland (step 1 of the order, now)

**Its trees** (plants are fun first: real trees, generalized):
- **Umbrella thorns** stay the woodland's main tree.
- **Marula:** big, round-crowned; fallen fruit animals come for.
- **Leadwood:** dead trunks that stand grey and twisted for decades. Termites leave it alone (corrected 2026-12-13: the
  real wood is termite resistant, which is why it stands; the jackpot is a dead camel thorn, `docs/plans/deadwood-flats.md`).
- **Jackalberry:** a dark, dense crown that really often grows out of termite mounds, a link to the termites.

**Its flowers and plants:** the savanna lilies (built; the river lily by water), the raisin bush where woodland opens
(built), and what the user picks next; each new one marked by land in `TreeLands` or its own placing.

**Its animals** (the user wants all of them in time; fun first, on `docs/LIVING-THINGS.md`):
- Plant eaters beside the impala: the **greater kudu** (a browser hiding in thickets, freezing then crashing away; my
  top pick to pair with the impala, which grazes the edges), the giraffe (browsing the acacia tops), the black rhino
  (rare, thicket browser), the elephant (pushing trees over, opening the canopy).
- Climbers and tree life: baboons (fig trees to water, rock flipping, sleeping in big trees), vervet monkeys, the
  bushbaby (night leaper, glowing eyes, gum and insects), chameleons, the honey bees (wild hives in old hollow trees,
  being planned).
- Hunters: the **leopard** (stalks impala and kudu, drags kills up a tree away from lions; the giant trees are ready),
  African wild dogs, the lions on the edges.
- Small ones: the honey badger (raids hives; the honeyguide bird), the genet, the porcupine, the black mamba (old
  mounds, hollow logs), hornbills (in the crowns and on the ground, at termite flights).
- A food chain of its own: impala and kudu feed the leopard, the bees the honey badger, the insects the hornbills and
  bushbabies.

## The dry savanna (step 2 of the order)

**Its trees:** the **camel thorns and baobabs** stay out here as the lone giants; new: the **shepherd's tree** (white
trunk, dense dark evergreen crown, the one tree green all dry season, so the shade everything crowds under), **mopane**
(butterfly leaves turning copper and red in the dry season, growing in its own stands: coloured patches among the lone
giants), **corkwood** (*Commiphora*: short, fat, swollen trunk, papery peeling bark), the **black thorn** (thorny
thickets, white with flowers after rain; the wait-a-bit thorn's place: hooked thorns that slow a player like a berry
bush). About half the giant trees and a third of the young trees of the woodland's count out here (my picks).

**Its ground plants:** Bushman grass (silvery feathery heads shining against the light, the dry land's grass),
sansevieria (stiff spiky clumps in bushes' shade), aloes (orange-red spikes in the dry season), devil's claw (hooked
pods), tsamma melons (wild melons on the sand, water for animals), the sickle bush (pink and yellow lantern flowers);
the raisin bushes and impala lilies mostly out here.

**Its animals:** the ones already built that belong out here move over by their likings (hares, the spiders and their
insects, warthogs mostly); later new ones (fun first): ostrich, an oryx, meerkats, bat-eared fox, secretarybird, kori
bustard, cheetah on the open plains, sociable weaver nests in the camel thorns.

**What the termites eat out here** (for the revamp to weigh; strict realism):
- **Dry grass is the everyday food** in dry savanna: standing grass drying and its litter. More dry grass out here.
- **Dead wood is the jackpot:** fallen branches, dead thornbush, dead camel thorns (not leadwood); less of it out here than in the
  woodland, so each find is worth a long trail.
- **Dung:** real Macrotermes eat herbivore dung; buffalo dung is in the game; termites coating a pat in mud and eating
  it from inside is real.
- **In the woodland the mix turns the other way:** more fallen leaves and wood, less grass.

### Steps (my picks marked; a full run after step 3, as every 3 steps)

**Step 1, the map.** The biomes in the game with today's look (no colours yet), so only where they lie is judged.
- `antcolonies:dry_savanna` and the open woodland in `SavannaRegion`'s table by the one rule, the savanna's climate
  band widened to about 3,200 typical; their biome files (copies of the savanna's for now); in `#minecraft:is_savanna`
  and the village tag. The dryness number's one answering place.
- Every place that names a savanna biome read one by one and sorted (`TreeLands`, `SavannaSpawn`, `BigSavanna`,
  `MudSites`, `WarthogFamilyFeature`, `Forest`, `FlatSavanna`, `MinecraftZones`, `RaidSoak`), so nothing quietly stops
  in the new lands (for example a warthog site that only counts `minecraft:savanna`).
- The biome maps of 4 seeds (`SavannaWorldTests`) drawn as a page: river, floodplain, woodland, open woodland, dry
  savanna, desert, other; the split per seed, the savanna's share of all land and its typical size, the gaps between
  rivers and their dry cores; one Large Biomes map and its spawn search. The band numbers tuned to the split.
- The user looks at the map and flies over a new world with F3 open.
- Tests `worldgen`, `mound` (land fingerprints regenerated: only biome names may move), the mound survey.

**Step 2, the look.** All my picks, checked in pictures beside the woodland and from the air before the user sees them.
- Grass a straw gold (about `#CCB060`) out here, the open woodland between it and today's colour, leaves of Minecraft's
  plants a dusty olive, a warm dusty haze in the distance.
- The ground: patches of bare red earth (coarse dirt and red sand at first, a block of our own only if they look wrong,
  looked at offline first) between the grass tufts, more of them as the dryness rises; laid by a top-layer feature.
- More dry grass and less green tall grass out here (dry grass patches about 7 a chunk, from 4), by the dryness.
- **Checked:** the termites dig their galleries and holes through the new ground and build mounds on it (their
  diggable tags; tests `mound`, `termitefood`, `colony`); the hare, insect and spider spawn spots still found.
- **My addition, the user can say no:** dust devils, small whirlwinds of dust drifting over bare ground at midday
  (real: they form over hot bare ground on calm sunny days); drawn on the player's side only, nothing to tick.

**Step 3, trees, plants and animals by land.**
- `TreeLands.mayStand` and the tree makers read the dryness: camel thorns and baobabs lead out here, umbrella thorns
  (and the woodland's new trees) in the woodland, fading over the fade; islands on mounds, fingers along low ground; the
  new dry-land trees and plants as they are made (each its own small plan).
- Fallen branches kept as today (dead thornbush and tree wood is real out there), so the termites' rich food and the
  Matabele's raid targets stay.
- The animals moved over by their likings (now working on the real lands).
- **The balance soak**, dry savanna against woodland, for what this step moves: eagles (half the big trees, so about
  half the eagles out there), lion dens (a big tree near each dry-savanna pan?), water and shade (below). The termites
  and Matabele only checked for not breaking (mounds still placed as today); their balance is the revamp's. Then the
  full run.

## The termites, for the revamp (step 3 of the order; the user's plans, to be planned with them)

Noted so the dry savanna and the revamp fit; nothing decided here beyond the user's own words.
- **Smaller mounds (the user: "32 blocks is absurd"):** at the land's scale (1 block a metre) a real mound is mostly 2 to
  4 blocks tall, a big one 5 to 6, the rare giants 8 to 9; at the insects' scale (1 block 30 mm of ant) a 3 m mound
  would be about 100 blocks. The mound has always sat between the two scales: the revamp picks its height on purpose,
  for what looks right beside a person and beside a termite.
- **Spacing (the user: "singular, farther away from other termites"):** real lived-in mounds are evenly spaced
  (neighbours fight over the ground between), and close ones are smaller; on a big scale they gather on high,
  well-drained ground. With the lands built first, the revamp places mounds by them in one rule: few near rivers,
  almost none on floodplains, on crests in the woodland, spread over the dry savanna (Levick, Davies). **Rows:** Claude
  knows of no real Macrotermes mounds in rows; left out unless the user has seen it somewhere.
- **Woodland domes, dry-land cathedrals** (Korb and Linsenmair, above).
- **The food mix by land** (above, "What the termites eat out here").
- The Matabele follow the mounds, so where the revamp puts most mounds, most Matabele live.

## Step 4, bigger still? (only if the user wants it after walking the dry savanna)

Grow further with the new land on the desert side (woodland, dry savanna, desert, as in real Africa), or leave it to
Large Biomes.

## The game balancer's check

- **Water:** away from rivers the pans are the only water, about one per 192 x 192 blocks, so every spot is within
  about 135 blocks of one; impala keep within 64 blocks of water by their own rule, buffalo and lions live at pans. As
  in real dry country, the pans become where everything meets. A gap's dry core of 400 to 450 blocks on the dry side is
  past an impala's 64 from a river, so impala out there need a pan (real: they keep near water and the woodland edge).
- **Shade:** fewer trees out there, so the shade-seekers at midday (lions by their den tree, warthogs, impala in the
  woodland) gather under the few, the shepherd's trees most: real, and good to watch; step 3 checks the lions' dens still
  find a tree.
- **Termites and Matabele:** unchanged by the dry savanna's steps (same mounds, same dead wood); more dry grass out
  there is extra food, checked for not running away; the full balance ("like League") is the revamp's.
- **Size:** about 31 percent of all land (estimate), forest and jungle a little rarer; the maps give the real figure
  before it is kept.
- **Cost:** nothing a tick; new land's speed measured with `tools/flight.sh` as for every new feature; fewer trees out
  there means fewer block entities to draw (277 a grown acacia).

## Later, each its own plan (the user's call; not in the steps)

- **Dry sand rivers:** in dry country most small rivers are beds of sand that run only after storms, with water under
  the sand (animals dig for it) and the dry land's biggest trees along the banks. The far-inland rivers of the dry
  savanna could be these; it takes the river life out of them, and fits best with seasons.
- **Kopjes** (parked 2026-12-02 as a structure): granite outcrops belong out on the dry plains.
- **The dry-country colony insects** above (strict realism).
- **A woodland colony insect** (talked about, not picked): African weaver ants sewing leaf nests in the river trees (wet,
  tree-rich land only; closer to the jungle mod's work), or *Odontotermes*, a second fungus-growing termite and a main
  Matabele prey (not only a woodland species). Claude's favourite is the woodland domes instead (above).

## Step 1, measured before building (2026-12-12, branch `claude/drylands-map`; nothing changes in-game yet)

**[Astra's second opinion](../reviews/drylands-second-opinion.md)** — The size figures below apply with existing
rivers. With the proposed river endings, today's boundaries yield 3,143 blocks and 30.49% of land, the wider ones
3,966 and 35.06%. Neither passes the 30% cap. Test today's boundaries first. This is a recommendation only.

The user's go that day, with Astra's brief (`docs/projects/termites-2/Handoff.md` on `codex/astra-colonies`): "3,200".
Measured on the four map seeds with a climate dump (`SavannaWorldTests.stressDrylandsClimateDump`, run alone on one
server) and an offline tuner (`node tools/drylands/tune.js <folder> shapes | split <shape> [k=v]`).

- **3,200 fits under the 30 percent limit.** The warm band's cold edge moved from 0.05 to 0.00 (`SavannaRegion.SHAPE`
  0.00, 0.60, 0.30): typical 3,220 across (seeds 2,991 to 3,906; today 2,635), biggest 5,343, savanna 29.1 percent of
  land (today 25.3); forest 18.6 to 16.4 percent of the maps, plains 9.0 to 8.1, jungle and desert the same. The map
  test's `TYPICAL_MOST` (3,000) has to rise with it.
- **The plan's guess about the rivers was wrong.** It took rivers to lie about 500 blocks apart, with dry cores of 150
  to 450 between them. Measured: the middle between two rivers is a median 219 blocks across (a tenth over 362); only
  14 percent of a savanna is more than 128 blocks from river water, 2 percent more than 200. The river's biome is 22
  percent of a savanna and the floodplain 19: 41 percent together, not the 10 of the 60/30/10 split. A first try of the
  rule gave dry land 13 percent, in blobs about 64 to 180 across (`references/drylands/step1_first_try_seed_1.png`).
- So 60/30/10 and a deep outback cannot be had by sorting today's land into bands. **Waiting for the user's call**
  (Claude's pick: in the dry part of a savanna most river lines become dry sand beds, the plan's own "dry sand rivers",
  so the land's shaping fades the channel out by how dry the place is; the land shaping already reads the climate).
- **The user on dry sand beds (2026-12-12):** real ones fill with sand and dirt, and empty channels would look weird in
  the game. Claude's new pick: the rivers end where the land turns dry and the ground is filled level. Tried offline
  (`tune.js ends 8 dryAt=0.08 fade=0.06`): dry 60.4 percent, woodland with open woodland 27.1, river and floodplain
  12.2; dry stretches 1,450 to 1,750 across; the fade about 65 blocks, not 200 to 250. **Nothing built: the user asked
  for Astra's second opinion first.** Every number, the costs and the questions: `docs/reviews/drylands-map-findings.md`.

## Step 1, as built (2026-12-12, branch `claude/drylands-map`; the user: "That sounds perfect start")

**What the user said yes to** (after Astra's review, `docs/reviews/drylands-second-opinion.md`): today's savanna
outline kept (no widening: Astra caught that the 3,200 and 29.1 percent above were measured with the rivers still in
place, and that a savanna whose rivers end counts as one bigger patch), the rivers ending where the land turns dry
with the ground filled level, the trees fading over a long stretch by the dryness number, the map test's limit read
as 31 percent.

**In the game now (new land only; old chunks keep their rivers):**
- Savanna land has three names by the humidity (`worldgen/Drylands`, cut into `SavannaRegion`'s table):
  `antcolonies:dry_savanna` (humidity under 0.02), `antcolonies:open_woodland` (0.02 to 0.14), `minecraft:savanna`
  (the woodland, from 0.14). The two new biome files are copies of Minecraft's savanna (today's look everywhere, as
  the plan says for step 1); both are in every biome tag the savanna is in.
- **The rivers end.** Inside a savanna a river narrows and ends as the land turns dry: whole where the humidity is
  0.12 or more, gone at -0.02 (about 30 to 140 blocks of narrowing, a median 64). Water, river biome and floodplain
  biome narrow together, so no dry river-biome strip and no water left in savanna land.
- The dryness number (`Drylands.dryness`: 0 in woodland, 1 in the driest land, a smooth slope from humidity 0.26 down
  to -0.16, about 220 blocks) has its one answering place. Nothing reads it yet (step 3's trees and plants will).

**How (my pick, design B):** Minecraft's rivers run where its "weirdness" noise crosses zero, and both the land's
shape and the biome table read that one number. So the mod moves the number itself: `minecraft:overworld/ridges` is
now `antcolonies:rivers_end`, which pushes the weirdness out of its valley by the river dryness
(`Drylands.moved`), and the valley, the water and the river biomes all follow with no second rule. Tried and dropped
first (design A): scaling the valley in the land shaping and cutting the biome table into humidity bands; the two
never agreed at their steps (dry river-biome strips, or water in savanna land) and the table grew sixfold.
- The river dryness (`antcolonies:<size>/river_dryness`, written by `tools/flat_savannas/flat_json.py`) is the
  humidity step, times the savanna's own warm band (0 at its two temperature edges, whole 0.02 inside), times the
  shore mask. So nothing outside a savanna moves, and neither does the sea. Found and fixed while building: masked by
  the land's flattening mask (which fades out over 0.1 of temperature) rivers thinned up to 350 blocks out into the
  plains, forest and desert round a savanna, and sea columns changed their climate.
- A river that comes in from the plains or the desert runs about 60 blocks into the dry savanna and ends; an ended
  river's mouth stays at the sea.
- Beaches: where a dry savanna meets the sea the move would have turned the beach into savanna land (the beach is
  told from a valley by the weirdness too); `SavannaRegion.addCoast` keeps the beach there.
- River bends, sand banks and nest sites read the slope of the weirdness across the river line; they read Minecraft's
  own weirdness now (`Drylands.rawWeirdness`), so banks and bends lie where they did on the rivers that stay.
- Large Biomes worlds share the one `ridges` file with normal worlds, so the function holds both sizes' dryness and
  uses the running world's (`Drylands.setLargeWorld`, set as the server starts).
- Speed: the function keeps its last answer per thread, and reads the dryness only inside a valley. A ground height
  in savanna 2.3 ms (2.4 before the change, 3.5 without the memory), outside 1.7 (1.8); a biome read 0.05 ms (0.05).

**Measured on the four map seeds** (`SavannaWorldTests.theDrySavannaIsTheBiggerHalfAndItsRiversEnd`,
`bigSavannasHaveTheAgreedSizeAndRarity`):

| | built | before |
|---|---|---|
| typical savanna across | 3,125 blocks (seeds 2,661, 3,073, 3,178, 4,231) | 2,635 |
| biggest | 5,376 | |
| savanna, share of all land | 29.9 percent | 25.3 (32.5 with its rivers counted) |
| dry savanna, share of a savanna | 59.3 percent | |
| woodland with open woodland | 26.1 percent (open woodland 14.4) | |
| river and floodplain | 14.3 percent | about 41 |
| high ground (plateau, windswept) | 0.3 percent | |

- River or floodplain cells where the rivers should be gone: 0 on all four maps. Old river lines in dry land (150 a
  seed): none under water, none in a dip of 3 blocks or more (the test compares them with dry land that never was a
  valley); of the river-biome cells that stay, 87 percent are under water (the rest banks and bars).
- The land fingerprints (`data/antcolonies/land_check/`) are regenerated. Read column by column against the old
  ones: outside savannas nothing moved but beaches on savanna coasts (99 columns, most the ended rivers' mouths) and
  one sea column; inside, 477 columns changed only their name, and river and floodplain columns in dry land rose 6
  to 9 blocks to the land's level.
- The typical dry stretch is about 1,400 to 1,650 blocks across (read from the built maps with
  `node tools/drylands/tune.js <folder> ends 0 built=1`); the plan's "deep outback" is there without widening.

**The game balancer's look (what a dry savanna means for what is built):**
- River life (crocodile, hippo, fish, otter, monitor, crab) keeps to the rivers that stay: about a third of the
  river and floodplain there was. Near a river nothing changes (their spawn groups count round the player).
- Dry land keeps its water in the pans (`PanSites`: dry land 48 blocks or more from a river, 160 apart), and there
  is now far more land a pan may stand on. Impala herds (water within 4 chunks: a river, an oxbow or a pan), warthog
  families (mud within 3 chunks: a pan or a mud site), buffalo and lions (by the pans) all find their places by
  those, so they follow the pans out into the dry land. **Not counted yet:** how many pans, herds and families a
  dry savanna gets against a woodland; that is step 3's balance soak, and nothing in step 1 changes their rules.
- Mounds, trees, bushes, insects, hives: placed by `#minecraft:is_savanna`, which holds the new biomes, so they
  stand in all three lands as today (the plan: the same look everywhere until steps 2 and 3).

**Checked:** `DrylandsTest` (the maths, the numbers in the data files against the code, the ten tags); the map
tests above; `worldgen`, `mound`, the Matabele new-land tests and the tree test for the new biomes (6 servers: all passed but the three river tests below and one known flake, BUGS 440).
**Three older tests changed on purpose** (they read the land the old way): the tests that walk a river's middle line
(`riverBendsAreMeasured`, the crocodile nest, hippo pod and river mud site tests) walked on along an ended river's old
line through dry land and counted it as river (a hippo pod "every 403 blocks"); they now follow Minecraft's own
weirdness and stop where the river's biome ends: a nest site every 243 blocks of river, a pod every 232, river mud
every 53, sand banks as before. The nest sites' "no two close" check reads "under 130" for "under 150" (the sites'
own rule is 150 apart; the walk reads a gap up to 20 short, and with shorter rivers only 17 gaps are read). The
floodplain's share of a savanna may be as low as 5 percent (it is 8.0: a river keeps its floodplain, median 32 blocks
wide, but most of a savanna has no river now).

**Not checked, said plainly:** a Large Biomes world (the code path is written, no map drawn); the maps read every
32 blocks, so a river thinner than that shows only as cells; the user's own flight over a new world.

**Left for later steps:** `TreeLands.woodland()` still calls every savanna woodland; the look (step 2); the trees,
plants and animals by the dryness number (step 3); a single-biome "savanna" world loses its rivers in its dry parts
too (it is savanna everywhere).

## The look, offline: every new block on one page (2026-12-12, branch `claude/drylands-look`; the user: "build all the new blocks and I'll look over them in the viewer, make scenes of them together"; looks only, nothing in the game)

**The page:** `python tools/drylands_look.py` writes `references/drylands_look.html` (the artifact "The Drylands:
the New Blocks"); its parts are in `tools/drylands/` (`look_paint.py` the textures, `look_plants.py` the small
plants, `look_trees.py` the trees, `look_scenes.py` the scenes), the page's code in
`tools/drylands_look.template.html`. What to make came from Astra's brief (`docs/projects/termites-2/Ground.md`,
`Vegetation.md`, `Drylands.md` on `codex/astra-colonies`) and this plan. Check a view with
`python tools/viewer_shot.py references/drylands_look.html --hash "view=red_thorn&cam=walk"`.

**What is on it** (each on its own pad with a player for size, and together in four scenes: the gold plain, red
thorn country, a rock foot, the last shade at the woodland's edge; the game's own camel thorn, umbrella thorn,
baobab, dry grass, raisin bush and impala lily stand in the scenes as they are in the game today):

| | New | Size | Forms and looks |
|---|---|---|---|
| Ground | straw turf, red earth, worn ochre earth, stony earth (and red earth damp after rain; a dusty stone, only to give the rock foot a rock) | a block | beside Minecraft's grass in the dry savanna's colour, coarse dirt, red sand and gravel |
| Ground | ragged edges: one ground lying over the next (turf over ochre over stony over red) | a thin overlay | a switch on the page: ragged or hard block edges |
| Tree | shepherd's tree | 7 to 8 high, crown 11 to 13 | broad fork (two), wind-swept |
| Tree | mopane | 5 to 8 high | green, turning, copper; cut low and sprouting |
| Tree | corkwood | 4 to 5 high | in leaf (two), bare |
| Bush | black thorn | 1.5 to 2 high, 3 across | low fan, crooked fork, half dead; leafy, bare, in flower |
| Plant | aloe | rosette 0.6 high, torch to 2 | small, grown, one torch, two torches, spent stalk |
| Plant | silver Bushman grass | 1.5 and 0.75 high | tall, short broken |
| Plant | sansevieria | to 1 high | one, two, three fans |
| Bush | sickle bush | 2.3 high, 2.5 across | in leaf, in flower (pink over yellow lanterns), with pods |
| Plant | devil's claw | a mat under 0.35 high | leaves, in bloom, with its pod |
| Plant | tsamma melon | a vine of 2 to 4 blocks | run, end, each with or without a melon |
| Bits | small stones, dead twigs, first green shoots (after rain) | under a block | three, two, two |

**How they are built, so the game can take them without a remake:** the small plants as the game's plants are
(`docs/PLANT-MAKER-ENGINE.md`): boxes and cutout cards, a pixel of paint to a pixel of model, tilts of 22.5 and 45
degrees about one axis, parts turned about the block's middle; a look (leafy, bare, in flower, with pods) is a
change of paint only, as the raisin bush's round is. The trees as the new acacias are: whole leaf blocks and
quarter-block limb cubes along a skeleton. Not yet done for the game: the plants taller than 2 blocks split into an
upper block, the 5 growth forms, the wall-hugging form and the plant gate's checks.

**What the page found (my picks marked):**

- **The straw gold needs its own turf block.** Minecraft tints its grass block by the biome, and its grass texture
  is a mid grey (147 of 255), so the plan's grass colour `#CCB060` comes out a dull mustard (118, 101, 55), and no
  tint can reach the gold. The page's "Turf" switch shows both. My pick: our own straw turf block (its top painted
  at `#CCB060`), for the dry savanna only. In the game that means a block that behaves as grass does (spreading,
  what grows on it, what the termites and animals do with it), to be planned before it is built.
- **Red earth and worn ochre earth as blocks of our own** (my pick): red sand is brighter and orange and falls into
  galleries; coarse dirt is far darker and browner than the ochre rim. Both must be diggable by the termites and
  ants as dirt is (this plan's step 2 already says so).
- **Ragged edges** (my pick: on): a thin overlay of the higher ground on the next one's top wherever they meet
  level, in three paints and a corner piece, makes the patches read as soil showing through turf instead of
  squares. In the game it would be drawn by the lower block from its neighbours, with no block of its own.
- The dusty stone is only a stand-in: kopjes are left out of this build (the owner's call in Astra's brief).

**Waiting for the user's look.** Then each approved block goes into the game by the plant maker's and the acacias'
ways, and new land places them by the dryness number (this plan's steps 2 and 3).

## The grass: left for another time (2026-12-12, branch `claude/drylands-plants`)

The user liked the grass of Astra's `ground-seasons.png` more than today's dry grass. Two remakes were tried on the
page (flat cards in gold; then blades a pixel square with pale tips, in four colour families) and neither was it.
The user: "Let's just delete the grass, I'll make it another time; all the other plants look great so let's stick
with those." Both remakes are off the page (kept in git at `2083fcc7` and `c0f05476`), and the page is as it was
first shown: the scenes stand in the game's own dry grass on the pale straw turf.

**Settled by this:** the other looks are approved (the shepherd's tree, mopane, corkwood, black thorn, aloe,
sansevieria, sickle bush, devil's claw, tsamma melon, stones and twigs). **Not settled, the user's to make:** the
dry grass's new look, and with it the turf's colour, since the two have to match (and the silver Bushman grass
and the first shoots after rain, which are grass too). Do not remake the grass unasked.

One thing learned for whoever builds it: blades as little boxes cost 25 to 105 faces a tuft where today's crossed
cards are 4, so that way needs measuring in the game first.

## Step 2, into the game (2026-12-12, branch `claude/drylands-ground`; the user: "Lets start putting the new blocks and biome into the game using astras V1 grass")

The approved looks go into the game in this order, one small step each (my order; the grass is Astra's Savanna
Grass V1, already the game's `dry_grass` and `tall_dry_grass`; the silver Bushman grass and the rain shoots stay
the user's and Astra's to decide):

1. **The ground** (built, below): the four ground blocks, the ragged edges, the biome's colours, new land laying
   the ground, more V1 dry grass.
2. **The small plants:** aloe, sansevieria, devil's claw, tsamma melon, stones and twigs (the plant maker's way,
   `block/plant/`), laid by the dryness.
3. **The bushes:** sickle bush, black thorn (hooked thorns that slow a player).
4. **The trees:** shepherd's tree (built 2026-12-14, "The shepherd's tree" below), mopane, corkwood (the acacias' way), and the tree makers reading the dryness
   (camel thorns and baobabs lead out here; this plan's old step 3).
5. **The animals by land and the balance soak** (this plan's old step 3).

**Since 2026-12-14** the devil's claw, the tsamma melon, the sickle bush, the black thorn and the mopane of this list belong to
the next land, the red thornveld (`docs/plans/red-thornveld.md`; all five built that day); the corkwood, aloe and sansevieria to the rocky steppe
after it (planned 2026-12-15, `docs/plans/rocky-steppe.md`).

### The ground, as built

**The blocks** (`registry/GroundBlocks`, their pictures and files written by `python tools/drylands_game.py ground`
from the looks page's own paint, `tools/drylands/look_paint.py`, so the game and the page cannot drift):
- **Straw turf** (`antcolonies:straw_turf`, `block/ground/StrawTurfBlock`): the dry savanna's grass block, gold
  `#CCB060` on top, dirt under. A block of our own because Minecraft tints its one grey grass picture by the
  biome's colour and that cannot reach this gold. It lives as the grass block does: creeps onto dirt beside it in
  the light, goes back to dirt under a block, a shovel makes a path, a hoe farmland, snow lies on it; silk touch
  takes it, else it drops dirt.
- **Red earth, worn ochre earth, stony earth:** plain soil blocks (drop themselves), each with its soil ramp so the
  colonies' slopes carve into them.
- **All four are in `minecraft:dirt`** (my pick): plants stand on them, the colonies dig them
  (`colonyframework:diggable`), and the about 25 places in the mod that ask "is this soil?" needed no new rule.
- **Ragged edges** (`client/GroundEdgeModel`): where a ground meets one lying "over" it (straw turf over ochre
  over stony over red, the page's order), the higher one's fringe is drawn onto the lower block's top, three
  pictures a side picked by place and one for corners. Drawn into the chunk once; no extra blocks or block states.

**One judge of "grass ground"** (the game-code half): the framework's new tag `colonyframework:turf`
(`ModTags.TURF`: Minecraft's grass block, and straw turf through the savanna's data) and the savanna's
`block/ground/Turf` (`is`, `bare`, and `of(level, pos)`: the turf that belongs at a place, straw where new land
would lay straw). The about 35 places that named `Blocks.GRASS_BLOCK` (hippo wear, the honey badger's grubs,
impala grazing, the spider's dig, warthog spoil, pulp heaps, the termites' bare patches growing back, dead mounds,
river banks, oxbows, pans, mud, the raisin and woodland plants, tree soil) now ask it, so wear grows back as straw
out here and a burrow's mouth closes with straw. The warthog's turf lip and the spider's burrow mouth and dig take
the straw look where straw turf lies beside them (`client/StrawLandModel`; **left:** the lip's rim and root
pictures keep the biome's tint).

**New land** (`worldgen/DryGround` the rule, `DryGroundFeature` laying it, in every savanna biome, after lakes and
structures and before the plants; nothing is saved, the rule is worked out from the seed and the place):
- **Turf turns to straw** between dryness 0.54 and 0.66 (the dry savanna begins about 0.61), as a clumped dither
  about 30 blocks wide, so there is no line on the ground. The open woodland and the woodland keep Minecraft's
  grass block.
- **Bare openings** begin at dryness 0.56 and reach their full share at 0.85: red earth blobs (2 to 8 blocks
  across) with a rim of worn ochre, one opening in 6 stony. They come in "thorn country", wide patches (about 110
  blocks) where the ground is barer: there about 19% red, 12% ochre, 4% stony; on the gold plain between about 6%
  bare in all (the looks page's two scenes; measured by `DryGroundTest`, map `references/drylands/ground_map.png`).
- **Stony earth on steps:** turf beside a drop of 2 blocks or more turns stony (real: thin soil on slopes). (Out again
  2026-12-13, with the stony openings: "No more stony earth" below.)
- A plant standing on ground that turns bare is taken away; the savanna's grass tufts and Minecraft's grass are
  placed on the turf tag only, so bare earth stays bare. Sand, mud, river banks and mounds are left alone.

**The biome's look** (`python tools/drylands_game.py land` edits the biome files):
- Dry savanna: Minecraft's own grass and ferns tinted straw (`#FFDC78`), leaves a dusty olive (`#9E9654`), a warm
  haze in the distance (fog `#E7DEC4`); the open woodland's haze halfway.
- Out of the dry savanna (my picks): Minecraft's tall grass, warm flowers, mushrooms and pumpkins.
- **Kept thin, for the grazers** (the game balancer's find): impala, buffalo, hares and locusts eat only fresh
  grass (Minecraft's and the mod's tufts while not dry: dry ones are the termites'), so the dry savanna keeps
  Minecraft's short grass at 5 patches a chunk (the savanna has 20), straw tinted. Without it grazers out here
  would have nothing to eat. Their balance is step 5's soak.
- **More dry grass** (Astra's V1): 7 patches a chunk in the dry savanna (4 elsewhere), 8 dry to 1 drying, on turf
  only. Astra's `tools/dry_grass_art.py` now writes these files too and places grass on the turf tag (it gives
  back the approved V1 pictures unchanged).

**Not built from the old step 2:** dust devils (my addition there; its own small step, after the plants).

**Tests:** `DryGroundTests` (new category `ground`: the grounds are soil and only the turf is grass ground; straw
turf creeps and dies as grass does; new land's ground on a field matches the rule column by column, with the step,
the tufts and sand), `DryGroundTest` (the rule's shares and the map picture).

**Not checked:** the ragged edges and the straw burrow tops are drawn by the player's side of the game and no film
was made (the no-films rule), so their look in the real game is unseen; new land's speed with the new ground
feature was not measured with `tools/flight.sh`; a Large Biomes map.

### The ground, changed after the user's first look (2026-12-13, branch `claude/drylands-ground-2`)

The user walked it ("you did a really good job") and asked for three changes; these replace the lines above they touch.
- **The straw turf's and the worn ochre earth's tops are Minecraft's own grass-block top in their colours** (the user,
  with a picture of the ochre block: "just keep the color but put the texture from vanilla minecraft for the top of a
  grass block over it"; the turf too by their answer). `look_paint.recoloured`: every pixel of Minecraft's picture keeps
  its place and its light or dark, in the block's colour; the ochre's is mirrored so the two do not match pixel for
  pixel. The ochre now reads as worn grass. Red and stony earth stay as approved.
- **None of Minecraft's 3D grass in the dry savanna** (the user: "remove the normal grass from spawning in the drylands
  only the new grass"): `patch_grass_savanna` and the thin `patch_short_grass_drylands` of the first build are out.
- **More of the savanna's own tufts to make up for it** (the user: "more dry grass to make up for getting rid of the
  vanilla grass tufts"): 12 patches of short tufts and 2 of tall a chunk in the dry savanna (my picks: the 7 and 1 it
  had plus the 5 patches that left; the woodland keeps 4 and 1), in the dry savanna's own files
  (`patch_dry_grass_drylands`, `patch_tall_dry_grass_drylands`); the first mix now goes to every savanna but the dry
  one (`dry_grass.json`: `neoforge:and` of `#minecraft:is_savanna` and not `antcolonies:dry_savanna`).
- **Nearly all of them gold** (the user: "less green growing grass"; their answer: fewer green tufts): 1 green and 2
  drying in 25, where the first mix has 2 and 2 in 9.
- **Test:** `theDrySavannaGrowsOnlyItsOwnGrass` (`ground`) reads the three biomes' plant lists as the world's makers
  see them.

### The grass fields and the trails (2026-12-13, branch `claude/drylands-grass-fields`)

The user, on Neon's new set: "I dont really know how to spawn in the grass properly to look like a proper field with
pathways I think it loooks so pretty though"; on the two steps below: "Yes, steps 1 and 2". They replace the patches of
the section above.

**Step 1, Neon's grass and ground** (`docs/handoff/drylands_redesign.md`, approved by the user on `neon/studio`): the
turf, the three earths, the twelve ragged edges and the dry grass (4 short sprites, 3 tall, at three stages, on Neon's
star of four planes) are written by `node tools/drylands_redesign_export.js game` (`verify` checks them) and are Neon's
byte for byte. Our own makers no longer paint them: `tools/drylands_game.py` writes the models, states, loot and the
biomes' colours, `tools/dry_grass_art.py` the grass's loot and the woodland's patches. The same tufts stand in every
savanna (one block). The biome's colours follow (my picks: leaves and Minecraft's own plants tinted the turf's hue; the
fog is Neon's).

**Step 2, the layout** (`worldgen/GrassFields`, laid by `worldgen/GrassFieldsFeature`, the dry savanna only): one rule a
block column from the seed, the place and the dryness, as the ground's, so nothing breaks at a chunk's edge.
- **Trails** are drawn as Minecraft draws rivers: the line where a slow noise crosses its middle. Main trails about 3
  blocks wide, a fifth of their length worn down to ochre earth along the middle; side trails about 1.7. They wind, meet
  and lead on; one that would only run round a ring under about 22 blocks is left out. 9% of the land is trail, a spot
  is 7 blocks from one on average, and a 256-block square can be crossed on trails alone in 29 of 30.
- **Fields:** between them the grass stands shoulder to shoulder in big patches with soft edges. A slower noise makes one
  stretch a sea of grass and the next thin, open land; thorn country (the red openings) is thinner. By the rule 72% of
  the turf has grass (20 to 92% by place).
- **Tall grass** in pockets deep inside a patch, never beside a trail, so the way ahead stays open.
- **Green tufts in patches of their own**, about 6 green and 14 drying a chunk in real new land (3 and 6 before, as
  single dots: what the grazers live on, the open question below), and more under big trees (my addition: real grass stays green longest in their shade).
- **At the dry savanna's edge** the fields start thin and are full from dryness 0.70; 92% of the dry savanna is past it
  (measured on the four map seeds, `theDrySavannaIsTheBiggerHalfAndItsRiversEnd` logs it).

**Checked:** `GrassFieldsTest` counts the rule and draws it (`references/drylands/fields_map.png`); `DryGroundTests`
(`ground`) holds new land to it; `worldgen` passes. Real new land read back from the saved world (seed 8675309, from
-1500, 0 east, the same 1 km before and after): 69 tufts a chunk (29% of the turf) before, 146 (62%) now; fields and
trails as on the map. New land is made as fast: the same flight twice without the fields and twice with them, 5.2 ms a
tick against 4.9 and 5.2, no stalls.
`/antcolonies land dry <chunks>` lays the ground and the fields round you on any grass (`land bare`: the ground alone),
to look without a new world.

**Not checked:** the real game's look and what the grass costs to draw: about 1,300 faces a chunk where about 540 stood
(by the sums). `tools/film/grass_fields_look.film` films both and waits for the user's word (the no-films rule).

**A correction:** the trails do not stop a grass fire. Told the user 38% of the grass burned from one spark; measured
properly it is 82% (a fire jumps a gap of two blocks). Grass that burns does not grow back today; a burnt field coming
back green and drawing the grazers is an idea for later.

**For Astra (Termites 2.0), the grass counted:** a dry savanna chunk holds about 125 dry tufts (short 4 pieces, tall 8)
where 61 stood, so twice the food an area; the woodland as before. The food numbers are left alone (my pick): near and far colonies were
already full at the old amounts (round 5, R5-73), so more grass changes little for them and less would hurt the woodland. One rule
places all of it (no second grass pass in the dry savanna), with no straight rows; the trails are laid by the land, so a
termite trail and a game trail are still two things.

**No more stony earth (2026-12-13, `claude/drylands-no-stony`).** The user, after walking it ("wow they look amazing"):
"what are the grey patches im guessing there dead grass but I think it looks better without them for minecraft". They
were the stony earth: 463 patches of 8 blocks or more in the land they had made. New land lays none: the one opening in
six that was stony is left out (turf and grass run on over it; the red ones stay as many and where they were) and a
step in the ground keeps its turf. The block stays, to build with and for land already made. Checked: no stony earth in
1,039 chunks of real new land, the fields and trails unmoved. The grey that is left is the mud of the pans and wallows.

**Offered, not approved (step 3):** trails that lead to the pans, and a bare ring with greener grass round a termite mound
(both real).

**Open, the user's call (the game balancer's find):** the grazers (buffalo, the tortoise, locusts; the impala also
bite bare turf) eat only fresh grass: Minecraft's, and the savanna's tufts while green or drying ("dry ones are the
termites'", `Grazing.edible`). With Minecraft's grass gone and the tufts nearly all gold they find almost nothing to
graze in the dry savanna. My pick: let grazers graze gold tufts too without taking them away (real grazers live on
standing dry grass through the dry season), so the termites lose no food. Asked 2026-12-13.

**For the termites' revamp:** the dry savanna now holds about three times the woodland's tufts a chunk (about 90
against 30, by the patch sums; not counted in a world), nearly all dry, which is termite food.

**The real thing, for later steps** (the user asked whether small patches of red sand are real): red soil is real (the
Kalahari's sand and Tsavo's earth are red with iron), and dry savanna ground is mostly bare between the tufts. Bigger
bare patches usually have a cause: trampled rings round water, game paths, wallows and dust baths, the hard bare
apron round a Macrotermes mound, bare ground under thorn thickets, salty "sodic" patches, and the fairy circles of
the Namib's edge (bare red discs 2 to 12 m across ringed by taller grass; sand termites or grasses competing for
water, still argued). Ideas offered to the user: tie the openings to their causes (round pans and mounds, under the
thorn bushes when they come), fairy circles as a rare place.

### The woodland's grass and the boulders (2026-12-13, branch `claude/woodland-grass-and-boulders`)

The user: "also replace the savanna woodland vanilla green grass plant with our grass plant and make it a slightly lusher
darker green like the color the vanilla grass plant is i feel like it makes sense being by the river and add neons rocks
and boulders to the drylands".

**The lush grass.** A fourth look of the savanna's own tuft, `growth=lush` (short and tall; `tools/drylands_game.py lush`
makes its pictures from Neon's green ones). It takes the land's own grass colour a step lusher and darker
(`client/LushGrassClient`), so it is olive in the woodland and greener by the river. It never dries, so no termite eats
it; the grazers do, and a hare, a warthog or a newborn impala uses it as it used Minecraft's. It stands where
Minecraft's grass stood and as thick (20 patches a chunk, 92 to 111 tufts counted in new land): the woodland, the open
woodland, the floodplain and the river. Minecraft's grass is gone from new land there; the old humps of dead mounds, the
warthogs' banks and the oxbows' rims get lush grass too. The few straw tufts stay as they were. It burns half as easily
as the dry. My picks: that it never dries, and how dark it is.

**The boulders.** Neon's stone (`docs/handoff/deadwood_flats_biome.md` 2B, the user's approval): `savanna_stone`, its
slab, and `savanna_cobbles` are Neon's files as they are. The boulders over the ground are a block of our own,
`savanna_boulder` (`block/stone/BoulderBlock`, drawn by `client/BoulderModel`), whose state says which of its eight
half-block cells are rock: Neon's five shell pieces (`savanna_stone_shell`) cannot make the approved boulders, which have
lone corners and standing half columns. The shapes are the page's own rule and numbers (`worldgen/BoulderShape`), held
cell for cell to the three boulders of the approved page by `BoulderShapeTest` (its rows came out of the page's own
code); new land turns and mirrors them and makes them 0.85 to 1.25 times the size (the small one beside, 0.6 to 0.8),
25 to 50% in the ground, with whole stone under it. Two things added to the rule: no lone cell sticks out, and a top
layer of under 6 cells is left off (a button on a wide rock).
- **In new land** (`worldgen/BoulderFeature`, the dry savanna only, after the ground and before the plants): about one
  chunk in 13 has a boulder (about 57 blocks from one to the next), two in five with a smaller one beside it, 2 to 5 cobbles round
  them; lone cobbles in one chunk in 5. A boulder takes the most open spot of those it tries (by a trail, at a bare
  opening) and stands in a ragged ring of worn ochre earth: in deep grass a low rock was lost to the eye. Off the
  trails; clear of mound places (14 blocks), big trees' feet, water, mud and sand; never in a chunk where a spider, a
  warthog family or a wallow digs. All my picks.
- **To animals** a boulder is a fence: their routes go round it, never over it. A player climbs it half a block at a
  time. Ants and termites go round it, and no colony digs stone. A pickaxe gets a slab from a piece.
- `/antcolonies land boulder [dome|balancing|whaleback]` lays one in front of you.

**Checked:** `BoulderShapeTest`; `BoulderModelTest` (all 512 looks of a piece drawn with no window: exactly the open
sides of its cells, each pixel where it lies); the game opened to its title screen with no model faults; `DryGroundTests.aBoulderLiesAsItsShapeAndAnimalsGoRoundIt` (laid piece for piece, the
stone under it, an impala's way round each) and `theDrySavannaGrowsOnlyItsOwnGrass` (which land grows what);
real new land read back and drawn (seed 8675309, 1,012 chunks of dry savanna: 111 boulders in 80 chunks, the fields'
grass unmoved; 4.8 ms a tick, no stalls, as before). **Not checked:** the game's own picture (no films till the user says), and
what the woodland's grass costs to draw (our tuft is 8 faces where Minecraft's is 4: about 740 a chunk against 370).

**Left out:** the rest of Neon's deadwood flats (its hardpan, dust, leadwood, bones and dust devils: a land of its own),
the kopjes (parked), and the crickets' crack under a stone (`docs/plans/stones-and-boulders.md`, which can now use these
stones).

### The lone trees (2026-12-13, branch `claude/lone-thorns`)

The user: "could we remove umbrella thorns and camel thorns from the dead wood and boulder flats and not remove them but
make them rare in the golden grass plains so 1 really sticks out in a big field". This replaces the old pick above ("about
half the giant trees and a third of the young trees of the woodland's count out here").

**Where the plains' thorns came from,** and what each does now:

| Source | Before | Now |
|---|---|---|
| Big trees of new land | one to 64 by 64 blocks | none; in their place the lone trees, one to about 270 by 270 |
| Young trees of new land | about one to 48 by 48 | none |
| The dead tree by each termite mound | standing or fallen, half and half | always a fallen log, low in the grass |
| Trees on old mounds | a thicket, a grown thorn or a young baobab | none |
| Seedlings after rain | till a square holds 6 | only with no living tree within 160 blocks |

The mounds' log stays because it is the colony's food and where the raids go (the user's ask of 2026-10-25).

**The lone trees** (`GiantTreeStructure`, size `lone`; `structure_set/lone_savanna_trees.json`, 16 chunks a place, 8 apart
at least). Grown or ancient, standing; one thorn in eight dead on its feet. Kinds 5 camel thorn, 3 umbrella thorn, 2
baobab (my picks, after Neon's table of trees by land, which the user approved: the camel thorn leads out there, the
baobab is the rare landmark; its umbrella thorns by the pans are not built). Planned on the map seeds, 450 places: 383
trees, 13 a km2, one to 277 by 277 blocks, the next one 267 off on average, the nearest two 126; 198 camel thorns, 100
umbrella thorns, 85 baobabs; 110 ancient, 31 dead. **Baobabs got rarer too** (about one to 200 by 200 before, one to 590
by 590 now): left as they were they would have been commoner than the thorns.

**One rule of which land takes trees** (`tree/TreeLands`): `mayStand` says no on both drylands, `alone` says yes on the
plains, and only the lone trees, the lone seedlings and the mounds' logs ask it.

**What it changes for the animals** (worked out from the spacing, not watched in play): a pride's den, the shade tree 46 to
64 blocks from its pan, is found at about one plains pan in 13 where it was about two in three; the others lie in the open,
as they already did with no tree near. Eagles live in one big tree in four, so the plains have about one home to 550 by 550
blocks, where it was about one to 140 by 140. Wild hives and tree holes thin out the same way. The woodland keeps all of it.

**Read back from a real new world** (`tools/flight.sh`, map seed 8675309, 150 seconds of flight; the region files and the
tree book): in 0.21 km2 of plains three lone trees (an umbrella thorn, a camel thorn, a baobab, over 200 blocks apart), no
young tree, and 20 fallen logs, one by each mound. New land came as it should (91% of the land in view made, 4.0 ms a tick).
It also showed the lone umbrella thorn lying down: big trees on a step fell by themselves, an older fault, fixed (BUGS 655).
No flats with their groves were flown over, so those are only planned and tested, not read back.

**Checked:** full build; `trees`, `ground`, `worldgen`, `mound` and the two Matabele new-land tests. New tests:
`loneTreesStandFarApartOnTheGoldPlains`, `aSeedlingOfTheGoldPlainsStandsAlone`,
`aMoundOfTheGoldPlainsHasALogAndNoStandingTree`; `noDryTreeStandsOnTheFloodplain` also plans 363 chunks of the drylands and
finds no woodland tree there.

### The shepherd's tree (2026-12-14, branch `claude/shepherds-tree`)

The user: "Lets add the shepherds tree to the drylands specifically the golden field". **Neon's approved tree**
(`docs/handoff/shepherds_tree.md`, its page kept as `references/shepherds_tree/neon_trunk_studio_v3.html`) stands in new land on
the gold grass plains, and nowhere else: none on the deadwood flats, none in the woodland.

**The first try was the wrong tree** (the user, 2026-12-14: "something went wrong with the trees on how there leaves were put in
it should look like this not that", then "just start from new replace then fully"). It was built from the older shape on the
page "The Drylands: the New Blocks", though Neon's remake had been approved the day before. All of that tree is gone.
**Lesson: look for Neon's card on `neon/studio` before building any approved look.**

**The shape** (`tree/shepherd/ShepherdShape`): Neon's maker in Java, the same cube for cube and leaf for leaf on its three forms,
green and dead (`ShepherdShapeTest`; `node tools/shepherd_golden.js` writes the page's down: change a shape on Neon's page first,
then run it). The broad fork (three in five of the grown ones), the wind-swept one (two in five, Neon's shares), and one in
eight an old giant with a trunk two blocks thick; one in eight of all is a dead, sun-bleached snag with 2 to 4 broken branches
round it (both shares my pick). Every tree is turned and mirrored by its seed, its crown's edge frayed anew, and the wind-swept
ones lean west, away from the plains' east wind (`DrylandsWind.LEE`). Of 600 grown: 9 to 12 blocks high, the lowest leaf 5 blocks
over the ground, up to 7 blocks of reach, no two green ones alike. One thing differs from the page: two of the old giant's
root steps lay half a block clear of its trunk there and are pulled in to touch it.

**The paint and blocks**: Neon's 14 pictures as they are (`registry/ShepherdBlocks`; models and data by `python
tools/drylands_game.py shepherd`): limb, leaves, log, dead wood, planks, fallen branch. The leaves are drawn from both sides as
the new acacias'.

**At its foot** (Neon's card): a ragged ring of bare ochre earth about 2 blocks wide, and under its crown about a third of the
plains' grass. Under a crown a player or an animal walks in upright, 35 to 85 columns of shade.

**Where it stands** (`GiantTreeStructure`, size `shepherd`; `structure_set/shepherds_trees.json`). On level ground only: its trunk
and roots all on one height, the land under its crown within 2. First one to about 173 by 173 blocks; **since the same day about
one to 92 by 92** (next section).

**In play.** It is in the tree book like any tree; grown, it does not age or die by itself (`Forest.Tree.stays`, as the dead
leadwoods): green all year, a dead one a snag for good. A bough cut off comes down with its leaves; cut through, the tree creaks,
falls and lies bare, and its log weathers away in its time. A grass fire blackens the bark and browns the leaves, which green
again; lightning only scars it. A thick piece gives a log (of a dead one dead wood), a thin one sticks; either makes 4 planks of
its own. No eagles, tree holes or hives are laid in it. No termite food (my pick): no source was found on whether *Macrotermes*
eats its wood.

**Lions:** a pride's den looks for a living tree 46 to 64 blocks from its pan, and takes these too: about half the plains' pans
have one now, where the lone giants alone gave one in 13 (worked out from the spacing, not watched). The number of lions follows
the pans, so there are no more of them.

**Shared code:** the dead leadwoods' cube code moved to `tree/cube` (`CubeTree` the blocks and the fall, `CubeChop` what a cut
brings down), used by both trees; the next trees of cubes (mopane, corkwood) use it too. A falling tree is no longer drawn
with the boughs chopped off it before. A bough inside leaves is drawn a hair behind them, so the two do not flicker (the new
acacias' boughs too). A lone thorn's seedling on the plains keeps 160 blocks from other trees but only 46 from a shepherd's
tree (`Forest.SHEPHERD_ROOM`), or none would ever come up.

**To look at one:** `/antcolonies land shepherd [fork|wind|ancient|dead] [number]`, 10 blocks in front of you, on level ground
(`seedling` and `young`: next section).

**Checked:** the build; `trees`, `ground`, `worldgen` (2026-12-14, 108 tests, one known flake, BUGS 470). New tests:
`ShepherdTreeTests` (stays as it is 2,000 days and gives shade, the worn ring and thin grass, a bough and the whole tree cut, fire),
`shepherdsTreesStandOverTheGoldPlains`, and the seedling rule in `aSeedlingOfTheGoldPlainsStandsAlone`. Read back from a new world (`tools/flight.sh`, map seed 20261106, 75 seconds of flight over the plains, no
stall): five trees on level ground, two forks, a wind-swept one, an old giant and a dead one, each with its ring; drawn offline
with `tools/land_shot.py` beside the user's picture. The film `tools/film/shepherds_tree_look.film` waits for the user's word.

**Not built** of Neon's card: the root block and the twigs' bark. (The seedling, the young tree and growing up: next section.)

### The shepherd's trees closer, and growing up (2026-12-14, branch `claude/shepherd-growing`)

The user: "Lets make them uncommon like once every 90 blocks lets try that and go to the seedlings and young trees as well".

**Closer.** A place every 5 chunks, 3 apart at least, none within 3 chunks of a lone giant's place (were 9, 5 and 4: change the
numbers in `tools/drylands_game.py` `shepherd()`, then `python tools/drylands_game.py shepherd`). Planned on the map seeds, 600
places: 450 trees, 117 a km2, **one to 92 by 92 blocks**, the next one 78 off on average, the nearest two 46, the nearest to a lone
giant 46; that is about 3.5 times as many as before. Level ground is now asked of every column an old giant's roots reach (2 trees
of 685 had a root over a step).

**The looks.** The seedling is Neon's file as it is. The young tree is Neon's, from the page before the approved one
(`references/shepherds_tree/neon_studio_v2.html`, the only page that shows one; `ShepherdShape.pageYoung`, held to it cube for cube by
`ShepherdShapeTest`): a pale stem, three thin boughs, a small round crown, 7 blocks high. Its foot post lies an eighth of a block
over from the page's, as the game's wood sits on quarter blocks; its underside is in the approved page's shaded leaf.

**Growing up** (`ShepherdShape.at(seed, age)`, the way between Neon's two looks my pick; the age the tree book's, one step a day,
23 to 40 days in all, each tree at its own pace): a seedling (about 3 days), a whip 3 blocks high with a tuft of leaves, its stem rising and forking into
Neon's young tree (about day 8), which it stays for 5 or 6 days; then its own grown tree: the trunk three quarters and then a whole
block thick, leaning over in two half steps, its boughs longer from the trunk outward and never out past the crown, its crown wider and higher,
roots from half way. At most 13 blocks change in a day, and the wood never comes loose (200 trees at every age).

**In play.** A seedling is got from the tree's leaves (one in 20, as the acacias'), from a tumbleweed (one of its seeds and pods, which are as
likely together as before) or the creative tab; it grows on any earth or grass, also in a garden. Bone meal brings it on a day
at a time up to the young tree. As every little tree it may die while small (4 seedlings in 5, about a third of the young ones; bone meal
gets it through), and a fire kills it. **Past the young look nothing kills it but an axe** (my pick, simple and kind to one you planted):
no fire, lightning, rot or termites. It always grows into a green fork or wind-swept tree; old giants and dead snags come only
with new land. A little one cut through comes down as its wood, one dying leaves its own bleached branch: never termite food.

**In new land** about a third of the green grown trees have a little one 12 to 20 blocks off, on level ground with room for its
grown crown, anything from a seedling to 70% grown, three in four of them Neon's young tree or smaller (my picks; 124 with the 450
trees above, 11 of them seedlings). It is
in the tree book and grows on from there.

**Over caves.** The flight over new land found a tree hanging over a ravine: Minecraft still cuts ravines and caves into savannas far
inland (BUGS 660, fixed 2026-12-15). No giant tree, of any kind, is put down any more where a hole has opened under its trunk or roots.

**Checked:** the build; `trees`, `ground`, `worldgen` (111 tests, one flake, BUGS 661). Flown over in a new world (map seed 20261106, 75 seconds, no stall): 25 trees of 15 blocks and more and 3 seedlings
on the plains, all on sound ground.

**To look:** `/antcolonies land shepherd seedling [number]`, `young [number] [how grown, 0 to 99]` (25 is Neon's young tree, 100 would be grown).

**Not built, to ask the user:** grown trees seeding themselves after rain, and dying of old age.

