# Which animal lives in which land (planned 2026-12-19, nothing built)

The user, 2026-12-19: "lets make a plan to divide the spawn biome of each animal and what they would need in that new
biome to function. The only thing I could think of are trees, like the bees maybe an issue, but I don't know. I just think
now that we have made all the biomes it's time."

Animals are fun first (the `CLAUDE.md` rule): every share below is my pick, to be judged in a new world. Nothing here
touches the ants or termites (no mounds in any dryland till Termites 2.0; that stays).

This plan is the layer **above** `docs/plans/land-animal-homes.md`. That one sorts animals by *places inside* a savanna
(water's edge, trees, mounds). This one sorts them by *land* (biome). Both hold; a new animal gets a land here first, then
a place there.

## What is true today (read from the code, 2026-12-19)

**The lands.** New land's savanna is seven lands and two rivers:

| Land | Biome | What it holds |
|---|---|---|
| Woodland | `minecraft:savanna` | big trees about every 96 blocks, young trees, bush thickets, flower drifts, lush grass, mounds, pans, wallows |
| Open woodland | `antcolonies:open_woodland` | the step between woodland and plain; the woodland's things, thinner |
| Floodplain | `antcolonies:savanna_floodplain` | figs and doum palms, green grass, oxbows, river lilies |
| Gold grass plains | `antcolonies:dry_savanna` (59% of savanna) | gold grass fields and trails, one lone thorn to about 270 blocks, a shepherd's tree to about 90, boulders, raisin bushes, impala lilies, pans; rivers thin out and end |
| Deadwood flats | `antcolonies:deadwood_flats` | bare pan, dead leadwoods, bones, dust; 1 pan in 4 wet; three small plants |
| Red thornveld | `antcolonies:red_thornveld` | red earth, mopane groves, thorn thickets with flame lilies, melons, a lone camel thorn or baobab to about 105 blocks |
| Rocky steppe | `antcolonies:rocky_steppe` | grit and flat granite, kopjes, corkwoods, rock figs, baobabs, rock pools, aloes, grottos and caves |
| Savanna river | `antcolonies:savanna_river` | the river animals' home (zones by `RiverZones`) |
| Steppe river | `antcolonies:steppe_river` | falls, gorges, pools, lakes, five river trees; **no animals yet** |

**The animals.** Every land animal lives in *every* savanna land at the same rate, with one exception: the deadwood flats
are left out. Nobody chose this; each land was simply added to `#minecraft:is_savanna` as it was built.

**Where that is decided: in too many places.** Twelve spawn and feature files each carry their own copy of "savanna but not
the flats"; three more are written in Java (`WarthogFamilyFeature.land`, `MudSites.grassLand`, `InsectStock`); trees have
their own judge (`tree/TreeLands`). A new land or a new animal today means touching all of them. That is the first thing to
fix (step 2).

## The idea in one line

Each land gets its own **cast**: a few animals that are common there and make it feel like that land, the rest rare or
absent. One table says who lives where; every animal asks that one table, as every river animal already asks
`RiverZones`.

## Who lives where (the cast table; my picks)

Shares: **lots**, **some**, **few**, **none**. A share is the part of the animal's usual number that this land gets.

| Animal | Woodland | Open woodland | Floodplain | Gold plains | Deadwood flats | Red thornveld | Rocky steppe |
|---|---|---|---|---|---|---|---|
| Impala | lots | lots | some | lots (the user, 2026-12-19: cheetahs come next and need them) | none | some | none |
| Warthog | some | lots | some | some | none | some (the melons) | none |
| Cape buffalo | lots | lots | later (river herds) | some (wet pans) | none | none | none |
| Lion | some | some | none | few | none | none | none (a kopje pride is an idea) |
| Rock python | some | some | lots (the giants) | few | none | some (thickets) | some (kopjes) |
| Scrub hare | some | lots | few | lots | none | some | few (berry shrubs) |
| Leopard tortoise | few | some | none | lots | none | lots (the melons) | some |
| Honey badger | one roams | one roams | one roams | one roams | none | one roams | one roams |
| Martial eagle | 1 big tree in 4 (as now) | as now | none | 1 lone tree in 2 | none | 1 giant in 3 | 1 baobab in 3 |
| Honey bees | lots | some | some (figs) | none, or few if measured | none | some | few |
| King baboon spider | few | some | none | lots | none | some | none |
| Armored ground cricket | some | some | few | lots | none | lots | few |
| Picasso shield bug | lots | some | some | few | none | lots | none |
| Sun beetle | lots | some | some | few | none | some | few (aloes) |
| Savanna locust | some | lots | some | lots | none | few | none |
| Rhinoceros beetle | where rotting wood lies | same | same | none (no rotting wood) | none | none | none |
| Death's-head hawk moth | some | few | some (river lilies) | none | none | lots (thorn flowers, flame lily) | few |
| Cicada, field cricket | follow living bark and grass, as built: no change |
| Dragonfly, water bug, bullfrog, snail, flies | follow still water in every land, as built; the flats' wet pans too |
| River animals | no change on the savanna river; a new, smaller cast for the steppe river (below) |

**The feel this gives each land:**
- **Woodland:** the full house. Herds, lions, bees, moths, shield bugs.
- **Open woodland:** the busiest grazing land: impala, warthogs, hares, locusts.
- **Gold plains:** small, tough, open-country life: hares, tortoises, spiders in their burrows, crickets and locusts in
  the grass, an eagle on the one tree in the field. The big herds only at its wet pans.
- **Red thornveld:** a night land: moths at the thorn flowers, crickets on the leaf carpet, bees at the giants; tortoises
  and warthogs at the melons by day.
- **Rocky steppe:** pythons and tortoises on the rocks, an eagle on a baobab, otters and fish in its river.
- **Deadwood flats:** empty on purpose. Life only at its wet pans (frogs, snails, flies, the water bug), which is already
  how it works. Its emptiness is its look. **Call 1 for the user.**

**The steppe river's cast (new):** river barbs, tilapia, crabs, snails, the otter, dragonflies and the water bug in its
pools and lakes; catfish in the lakes only. No crocodiles, hippos, bull sharks or distichodus: the falls keep them out, and
that makes it the one river safe to swim.

## What each animal needs, and what each land lacks (the gaps)

Read from the code, not measured yet. Step 1 measures every line marked *measure*.

| # | The gap | Who it hits | Where | What to do (my pick) |
|---|---|---|---|---|
| G1 | **Grazers eat no gold grass.** `Grazing.edible` takes only green grass; the plains were nearly all gold, and their few green tufts dried to gold in three game days | hare, tortoise, impala, warthog, buffalo, locust | gold plains | **Built 2026-12-19, the user's answer: more green grass in the gold fields, "just not a bright green".** Patches of lasting soft olive grass, about a fifth of the plains' tufts ("G1, as built" below). The thornveld and the steppe are still open |
| G2 | **Bees need flowers within 48 blocks.** Fed well a hive matures; on about 12 points it stops at stage 3; on none it dies in about 12 days | bees | plains, thornveld, steppe | *Measure* the flower points round each land's big trees. Thornveld has black thorn, sickle bush, flame lily, mistletoe, devil's claw; steppe has aloes, fireball lilies, berry shrubs; the plains only impala lilies and raisin bushes |
| G3 | **A swarm needs a new home 40 to 120 blocks off** (a limb, a hole, an old comb) | bees | plains (trees 270 apart) | A plains hive could never swarm. So: no hives on the deep plains, unless the measure shows shepherd's trees can carry them. This is the tree worry the user had, and it is real |
| G4 | **The spider's burrow needs grass ground** (`Turf`) | spider | thornveld's red earth | Let a burrow be dug in the red and ochre earths; check its mouth's look on red ground |
| G5 | **Lion dens want a big living tree's shade** near the pan | lions | plains | Take a shepherd's tree or a boulder's shade as a den; *measure* how many plains pans have one |
| G6 | **Shade at midday.** Each animal has its own shade finder, written for leaves and trunks | impala, warthog, tortoise, badger, python | steppe (rock shade), flats | One shared shade finder that also takes rock (`worldgen/RockShade` already knows rock shade); *measure* first |
| G7 | **A drink a day.** Rivers end in the dry lands; wet pans are about 192 apart | impala, warthog, buffalo, tortoise, badger | plains, thornveld, steppe | *Measure* the walk to water per land. On the steppe let rock pools count as water |
| G8 | **The python hunts only warthog piglets** | python | steppe, floodplain | It lives there but never eats. Fine for now (it rests and basks); hares as second prey is its own step |
| G9 | **Insects spawn only inside a plant** | the four savanna insects | thornveld's open earth, steppe rock | Nothing to fix: they gather in the grass pockets and bushes, which looks right. *Measure* that some spots exist |
| G10 | **Rotting wood** | rhinoceros beetle | every dryland | Nothing to fix: no rotting wood, no beetle. Leadwood never rots (real) |
| G11 | **The steppe river is in no water list** (`#antcolonies:savanna_waters`) | all river life | steppe river | Add it, with its own zone in `RiverZones` holding the cast above |
| G12 | **Burrows and families laid on new ground** | warthog, impala | plains, thornveld | The ground checks already take the new earths (they are in `#minecraft:dirt`). Check the burrow's grass lip on red and straw ground: a look, not a rule |

Not a gap (checked): the land spawner's ground rule (`#minecraft:dirt`, not mud) already takes straw turf, the red and
ochre earths, steppe grit and steppe turf. Flat granite is rock, so nothing spawns on it, which is right.

## The game balancer's check

- **Caps are per player, not per land.** A group's cap (8 hares, 2 tortoises) is shared round the player. A share works
  as the river's do: a kind may fill only its land's share of its cap near that spot. So a land with "few" really is
  quiet, and walking from plain into woodland changes what you meet within about 64 blocks.
- **Laid animals** (herds, prides, families, burrows, eagles, hives) are counted per land in step 1, then each land's
  odds are set so the table above comes true. Today's numbers per land are not known; that is what step 1 is for.
- **Hunters follow prey.** Lions only where buffalo and impala are. Eagles where hares are (the plains suit them best).
  The spider where the crickets are.
- **59% of all savanna is gold plains.** Whatever is "lots" there is what a player meets most. That is why its cast is
  small animals: cheap to run, and they leave room for the plains' future big animals (below).
- **Old worlds:** land already made keeps its laid animals. Only spawner animals change there.

## Where the planned animals would go (no build; one line each in `docs/LIVING-THINGS.md` at step 5)

- **Gold plains:** zebra, wildebeest, ostrich, cheetah, meerkats, secretarybird, oryx, bat-eared fox, kori bustard,
  sociable weavers in the lone camel thorns.
- **Woodland:** giraffe, elephant, kudu, baboons, vervets, bushbaby, leopard, wild dogs, hornbills, chameleon, genet,
  porcupine.
- **Red thornveld:** black rhino and kudu in the thorns, elephants at the mopane, puff adder, scorpions.
- **Rocky steppe:** rock hyrax, klipspringer, red-headed agama, a leopard or lion pride on a kopje, baboons.
- **Deadwood flats:** vultures, jackals, hyenas passing through, scorpions and sun spiders at night.
- **Termite eaters** (aardvark, aardwolf, pangolin): wait for Termites 2.0.

## Steps

1. **The survey** (a measure; nothing in the game changes). A `worldgen` game test, kept out of full runs, makes a
   1,024 by 1,024 area on 3 seeds and counts, per land: fresh and gold grass, cover, flower points within 48 blocks of
   each big living tree, the nearest other tree to each (for swarms), the walk to the nearest water and mud, shade, flat
   grass spots, rotting wood; and every animal laid today (herds, prides, families, burrows, eagles, hives). Out comes one
   table. It turns every *measure* above into a number and corrects the cast table where a pick cannot work.
2. **One judge, one table** (no change in play). `worldgen/SavannaLands` answers "which land is this spot" for all seven
   lands and both rivers. `animal/LandShares` holds the cast table. The twelve files and the Java checks ask them. All
   shares start as today's (everything 1, the flats 0), and a test proves nothing moved.
3. **Set the shares**, one group of animals at a time: the spawner's animals, then the laid ones (new land only). Each
   changed animal gets the spawning check list's test in its lands. The user walks a new world.
4. **Close the gaps**, one small step each, in this order: G1 (grazing), G11 (the steppe river's cast), G4 and G5
   (burrows and dens), G6 and G7 (shade and water), then G2 and G3 together (the bees).
5. **The notes:** a "Lands" column in `docs/LIVING-THINGS.md` for every animal, built and planned.
6. **The check:** a soak of each land (herds hold their size, hives live, nothing starves or piles up), the `land`,
   `river`, `bees` and `worldgen` tests, the frame and tick cost in the busiest land.

## G1, as built (2026-12-19, `claude/plains-green-grass`)

- **The lasting green** (`worldgen/GrassFields.lasting`, laid by `GrassFieldsFeature` on the gold grass plains only):
  soft-edged patches of grass that stays green for good (the woodland's `LUSH` growth: it never dries, grazers eat it,
  it is no termite food). They are cut from the same slow noise as the old green patches, so those are their hearts;
  a tree's shade has twice as much. Counted by `GrassFieldsTest`: 21.7% of the plains' grass, 35 tufts a chunk, patches
  15 to 40 blocks across about every 40 blocks (the map `references/drylands/fields_map.png`); gold is still 76%.
- **Its colour** (`client/LushGrassClient.PLAINS`, 0xD6DC78): a pale sage olive, my pick by eye beside the gold grass's
  own picture. The savanna's own green came out dark and hard among the gold.
- **The impala find it** (`ImpalaGoals`, `GRASS_HERE`, `GRASS_REACH`): a herd's leader with no fresh grass within 4 blocks
  walks toward the nearest within 24, the herd grazing along behind. In the woodland grass is always near, so nothing
  changes there.
- **Impala herds were already laid on the plains** (near a wet pan, river or oxbow, as everywhere); they only had nothing
  to eat. How many herds the plains get is not counted yet: that is the survey's job (step 1, parked for this).
- New land only. Old land keeps its gold fields.
- Not filmed (the rule). Tests: `GrassFieldsTest`, `DryGroundTests` (`ground`), `ImpalaTests` (`land`).

## The user's calls

1. **The deadwood flats stay empty** but for their wet pans. My pick: yes. Its bones and silence are its character.
2. ~~Grazers eat gold grass in the dry lands~~ **Call made (2026-12-19):** no; the user: "lets just add more green grass to the golden fields just not a bright green a pleasant look I need impalas to be there im gonna add cheetahs and other things there pivotal to the ecosystem". Built the same day.

## Not sure yet

- How many flower points a thornveld or steppe hive really gets (G2). The cast table's bee row may change.
- Whether the plains' wet pans are close enough for herds (G7).
- How a share behaves on a land's border inside one player's cap; the river's zones do this already, so I expect it to
  work, but it is not tried on land.
