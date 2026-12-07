# The dry savanna, the user's "outback" (planned 2026-12-07, nothing built)

The user, 2026-12-07: "there's a big part of the real savannah ... completely missing from our savannah. Everything is
green and has trees, which makes sense close to the river, but on the outskirts, the outback, that's what we're missing.
There's animals and plants that only live in the outback ... I want the outback to be the biggest part of it just like
real life." Also asked: would making the biome bigger be a good idea?

Read with: `docs/plans/big-savannas-big-rivers.md` (how the savanna's size and rivers were made),
`docs/plans/land-animal-homes.md` (where animals live), `docs/LIVING-THINGS.md` (the kopjes parked 2026-12-02 as a
structure, not a section; the colour bands noted then: river, floodplain green, edge, gold open savanna, dry ridges).

## Is the guess right? (the real savanna)

- **Mostly yes.** Across a region, rain decides how many trees a savanna holds: below about 650 mm of rain a year the
  most tree cover a savanna can have goes up with the rain (Sankaran and others, Nature 2005, 854 sites across Africa;
  the edge is fuzzy, 650 give or take 134 mm). Drier land: fewer, smaller, thornier trees, shorter grass in tufts with
  bare earth between.
- **Rivers break that rule.** Water under the ground lets big trees line a river right through dry country (riverine
  woodland), so a dry savanna has green ribbons along its rivers and wide dry land between them. Away from the rivers,
  the land is what the rain allows: that dry land is most of the ground.
- **Its real names:** bushveld and thornveld in southern Africa, the nyika bushland in Kenya, the Kalahari's red sand
  savanna. "Outback" is Australia's word for the same kind of land. My pick for the game's name: **Dry Savanna**
  (`antcolonies:dry_savanna`); the user can rename it.
- **What our savanna is today:** Minecraft's own savanna colour (a yellow-green) with a giant tree every few chunks and
  young trees between: the wetter, wooded kind. The dry kind is what is missing.
- **Things already in the mod that really belong to dry country:** the camel thorn (the Kalahari's own tree), the
  baobab, the raisin bush (*Grewia flava* is the Kalahari raisin), the impala lily (the desert rose), the armored ground
  cricket, the king baboon spider, the scrub hare. The dry savanna gives them their proper home.

### The ants and termites there (strict realism)
- **Macrotermes lives well into dry savanna:** *M. michaelseni* was studied by Turner in semi-arid savanna in northern
  Namibia, about 450 mm of rain a year, and a 2010 study there found its lived-in mounds evenly spaced. I do not know
  whether mounds get fewer as the land gets drier, so the mound spacing stays as it is.
- **The Matabele ant lives across sub-Saharan Africa** (25 degrees south to 12 north) and was studied in hot, arid
  reserves in South Africa's far north (Maremani, Musina). Whether it reaches the driest Kalahari I could not confirm.
- **Dry country is termite country:** with little rain, termites do much of the work of breaking down dead grass and
  wood (I am fairly sure of this from general reading; not checked against a paper). So more dry grass for our termites
  out there is real.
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

**A new biome,** because the look that matters most (the grass and leaf colours, the haze) is a biome setting, F3
shows it, other mods understand it, and Minecraft blends the colours over a few blocks where two biomes meet, so the
change is soft. It joins the savanna's tags (`#minecraft:is_savanna`), so everything already laid in savannas (mounds,
dry grass, pans, wallows, spiders, hares, insects, warthogs) follows it with no change.

**Where it goes, one rule:** *how far the woodland reaches from a river depends on how wet that part of the land is.*
- Minecraft draws rivers where its "weirdness" noise crosses zero; the floodplain is already the band within 0.15 of
  zero (`SavannaRegion`). Today's savanna would stay as the **woodland** band further out, and past it the land becomes
  dry savanna.
- How wide the woodland is comes from the humidity noise (Minecraft's wetness map): broad woodland round rivers in the
  wetter part of a savanna, a thin green ribbon in the driest part. That is the real pattern, and it keeps every river
  from looking the same. It is one table in the biome code, sliced the same way the rivers' widths already are by how
  far inland (`INLAND_EDGES`).
- **Target split (my pick, judged on the map):** dry savanna 55 to 65 percent of the savanna, woodland 25 to 35,
  floodplain and river about 10.
- Rejected: a dry savanna by wetness alone (big dry regions with no green along their rivers); by river distance alone
  (every river's woodland the same width, which looks made); no biome at all, only plants placed by distance to water
  (no colour change, and a distance measure at every spot of new land).

**What it does not touch:** the land's shape (the flattening reads the climate, not the biome, so the ground is as flat
as now); the ticking game (a biome costs nothing a tick); old land (chunks already made keep their biome: a new world for
the clean look; new chunks beside old ones may show a colour seam).

## Should the savanna be bigger?

- **Today** (`docs/plans/big-savannas-big-rivers.md`, step 2a): a typical savanna about 2,800 blocks across (2,264 to
  3,133 by seed), the biggest about 5,500, and savanna already **28.6 percent of all land**, against the 30 percent limit
  agreed then. Jungle already fell to 0.7 percent of the maps.
- **Minecraft ties size to share:** a wider climate band makes savannas both bigger and more common. In a normal world a
  bigger savanna means more of the world is savanna, taking land from forests and jungles (the planned jungle mod needs
  its jungles).
- **The dry savanna does not need it:** the land between rivers is already most of the ground, so the dry savanna can be
  the biggest part of today's savannas.
- **For real-Africa scale there is a free switch:** the Large Biomes world type (picked when making a world) draws every
  biome 4 times as wide, so a typical savanna about 11,000 blocks across. The mod already shapes Large Biomes land (its
  own files in `worldgen/density_function/overworld_large_biomes`); not yet looked at for this plan (step 1 maps one).
- **My pick:** keep today's size, let the dry savanna take the land between the rivers, and decide on growing only
  after walking it (step 4). **The user's call.**

## Steps (my picks marked; a full run after step 3, as every 3 steps)

**Step 1, the map.** The biome in the game with today's look (no colours yet), so only where it lies is judged.
- `antcolonies:dry_savanna` in `SavannaRegion`'s table by the one rule; its biome file (a copy of the savanna's for now);
  in `#minecraft:is_savanna` and the village tag.
- Every place that names a savanna biome read one by one and sorted (`TreeLands`, `SavannaSpawn`, `BigSavanna`,
  `MudSites`, `WarthogFamilyFeature`, `Forest`, `FlatSavanna`, `MinecraftZones`, `RaidSoak`), so nothing quietly stops
  in the dry savanna (for example a warthog site that only counts `minecraft:savanna`).
- The biome maps of 4 seeds (`SavannaWorldTests`) drawn as a page: river, floodplain, woodland, dry savanna, desert,
  other; the split per seed; one Large Biomes map. The band numbers tuned to the target split.
- The user looks at the map and flies over a new world with F3 open.
- Tests `worldgen`, `mound` (land fingerprints regenerated: only biome names may move), the mound survey.

**Step 2, the look.** All my picks, checked in pictures beside the woodland and from the air before the user sees them.
- Grass a straw gold (about `#CCB060`), leaves of Minecraft's plants a dusty olive, a warm dusty haze in the distance.
- The ground: patches of bare red earth (coarse dirt and red sand at first, a block of our own only if they look wrong,
  looked at offline first) between the grass tufts; laid by a feature on the top layer, never a surface rule (a surface
  rule switches TerraBlender's slow chooser back on: 18 percent of all world making, measured 2026-11-10,
  `worldgen/PlainSurface`).
- More dry grass and less green tall grass (dry grass patches about 7 a chunk, from 4).
- **Checked:** the termites dig their galleries and holes through the new ground and build mounds on it (their
  diggable tags; tests `mound`, `termitefood`, `colony`); the hare, insect and spider spawn spots still found.
- **My addition, the user can say no:** dust devils, small whirlwinds of dust drifting over bare ground at midday
  (real: they form over hot bare ground on calm sunny days); drawn on the player's side only, nothing to tick.

**Step 3, trees and plants by land.**
- `TreeLands.mayStand` and the tree makers: camel thorns and baobabs lead out in the dry savanna (lone giants), umbrella
  thorns in the woodland; about half the giant trees and a third of the young trees out there (my picks; real dry
  savanna holds less tree cover). Fewer trees also means fewer block entities to draw there (277 a grown acacia).
- Raisin bushes and impala lilies mostly out in the dry savanna; river lilies at pans and rivers as planned.
- Fallen branches kept as today (dead thornbush and tree wood is real out there), so the termites' rich food and the
  Matabele's raid targets stay.
- If the woodland's edge reads as a line of trees on the map or in the game: the tree chance fades over the band's
  last part (one number). Only if needed.
- **The balance soak**, dry savanna against woodland: termite colony sizes, Matabele raids, eagles (half the big trees,
  so about half the eagles out there), the lions' dens (a big tree near each dry-savanna pan?). Then the full run.

**Step 4, bigger? (only if the user wants it after walking the dry savanna).** Grow past the 30 percent limit with the
new land on the desert side (woodland, dry savanna, desert, as in real Africa), or leave it to Large Biomes.

## The game balancer's check

- **Water:** away from rivers the pans are the only water, about one per 192 x 192 blocks, so every spot is within
  about 135 blocks of one; impala keep within 64 blocks of water by their own rule, buffalo and lions live at pans. As
  in real dry country, the pans become where everything meets.
- **Shade:** fewer trees out there, so the shade-seekers at midday (lions by their den tree, warthogs, impala in the
  woodland) gather under the few: real, and good to watch; step 3 checks the lions' dens still find a tree.
- **Termites and Matabele:** more dry grass out there, the same dead wood and the same mound spacing; the soak checks
  neither side runs away (the "like League" balance unchanged).
- **Cost:** nothing a tick; new land's speed measured with `tools/flight.sh` as for every new feature.

## Later, each its own plan (the user's call; not in the steps)

- **Dry sand rivers:** in dry country most small rivers are beds of sand that run only after storms, with water under
  the sand (animals dig for it) and the dry land's biggest trees along the banks. The far-inland rivers of the dry
  savanna could be these; it takes the river life out of them, and fits best with seasons.
- **Plants:** the wait-a-bit thorn (hooked thorns that catch a passer; slows a player like a berry bush), the shepherd's
  tree (white-trunked, evergreen, the Kalahari's shade), aloes and candelabra euphorbias (on the colour plants list),
  devil's claw, wild tsamma melons.
- **Kopjes** (parked 2026-12-02 as a structure): granite outcrops belong out on the dry plains.
- **Animals of the dry country** (fun first): ostrich, an oryx, meerkats (on the list as "a stretch here": the dry
  savanna makes them fit), bat-eared fox, secretarybird, kori bustard, cheetah on the open plains, sociable weaver nests
  in the camel thorns.
- **The dry-country colony insects** above (strict realism).
