# Which animal lives in which land (planned 2026-12-19; steps 1 to 3 built)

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

(The plan as first drawn. What the game does is the table in `animal/LandShares`, shown under "Step 3, as built".)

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
| Rhinoceros beetle | where rotting wood lies | same | same | same (measured: fallen branches lie there) | none | same | same |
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

## Step 1, as measured (2026-12-19, `claude/land-survey`)

**The tool:** `tools/land_survey.sh [servers] [patches a land]` (3 and 3; about 12 minutes). Headless servers on new worlds
find patches of each land from the biome noise, make each (17 by 17 chunks), count it and let it go (`watch/LandSurvey`);
`tools/land_survey.py` adds the counts up. The first run's whole table is `docs/soaks/land-survey-2026-12-19.txt`: 3 seeds,
9 patches a land, about 0.7 of a 1,000 by 1,000 square of each land (the floodplain 0.29).

**What it found (per 1,000 by 1,000 blocks unless said):**

| | Woodland | Open wood | Floodplain | Gold plains | Flats | Thornveld | Steppe |
|---|---|---|---|---|---|---|---|
| Fresh grass (share of the land) | 37% | 37% | 40% | 13% (the new green) | 0.6% | 1.5% | 0% |
| Gold grass | 3.5% | 3.5% | 3.6% | 41% | 6.5% | 10% | 0.1% |
| Land further than 96 blocks from water | 18% | 21% | 14% | 52% | 80% | 31% | 13% |
| Impala | 190 | 168 | 140 | 185 | 0 | 147 | 172 |
| Warthog | 126 | 110 | 229 | 146 | 3 | 145 | 94 |
| Buffalo | 110 | 81 | 0 | 94 | 20 | 72 | 84 |
| Lions (all three) | 37 | 48 | 0 | 26 | 24 | 35 | 23 |
| King baboon spider | 159 | 148 | 31 | 157 | 0 | 101 | 127 |
| Martial eagle | 74 | 68 | 3 | 6 | 0 | 29 | 10 |
| Hives | 25 | 30 | 34 | 6 | 0 | 22 | 13 |
| Flower points round a hive (middle) | 72 | 79 | 15 | 41 | - | 35 | 174 |
| Rotting wood (blocks) | 7,900 | 8,200 | 3,200 | 3,200 | 8 | 3,300 | 3,100 |
| Ground the insects may spawn on | 46% | 45% | 51% | 56% | 8% | 13% | 1% |

**What that changes in this plan:**
- **The laid animals are spread evenly, whatever the land.** Impala, warthogs, buffalo and spiders are as many on the
  thornveld and the steppe as in the woodland. So "today" is worse than "nobody chose": about 170 impala and 84 buffalo
  to a square of rocky steppe **with no fresh grass at all**, and as many on the thornveld with 1.5%. This is now the
  biggest gap (G13 below), bigger than the plains' was.
- **The gold plains already hold as many impala as the woodland** (185 against 190), and with the new green 13% of the
  land is fresh grass. The user's ask ("I need impalas to be there") is met; no more herds are needed.
- **Buffalo and lions live on the deadwood flats** (20 buffalo, 24 lions to a square), at its wet pans, though no land
  animal spawns there. If the flats are to stay empty (call 1), their pans' herds and prides go.
- **Bees, G2, measured.** A woodland hive has about 72 flower points in reach (the bees' sums call 52 well fed, 12 the
  point where a hive stops growing). Thornveld hives have 35 and plains hives 41: enough to live, slow to grow. Steppe
  hives have 174, the richest of all (berry shrubs and aloes). **Floodplain hives have only 15**: they are the starving
  ones, not the dry lands'. That was not on the list (G14).
- **Bees, G3, half measured.** Shepherd's trees stand about 70 blocks apart, so a plains swarm does find a limb. The
  count is thin (only trees deep inside a patch are asked); enough to drop "no hives on the plains".
- **Water, G7.** Half the plains lie more than 96 blocks from any water, the flats four fifths. Herds are laid near
  water, so they have it; a roaming tortoise or badger on the plains may not find a drink.
- **The rhinoceros beetle lives in every land but the flats:** fallen branches lie everywhere (3,000 blocks of rotting
  wood to a square of plains). The cast table's "none" was wrong.
- **Eagles are rare off the woodland** (6 on the plains, 10 on the steppe, against 74): right as it is; the table's
  "1 lone tree in 2" stays a wish for later.
- **One termite mound start was counted on the gold plains** (1.4 to a square, with a king, queen and a Matabele queen).
  Most likely a mound on the land's border whose middle falls just inside the plains; to look at, and to tell Astra.
- **Shade was not measured:** the first run's shade count was wrong (0% everywhere; a crown's leaves are in no movement
  height map). The count is fixed for the next run. G5 and G6 wait for it.
- **The steppe river** got only 0.05 of a square; too little to say anything.

**Two new gaps:**

| # | The gap | Who it hits | Where | What to do (my pick) |
|---|---|---|---|---|
| G13 | Herds and families are laid where there is nothing to graze | impala, buffalo, warthog | steppe, thornveld | Step 3's shares: no herds on the steppe; on the thornveld only warthogs (the melons). Or grass for them there, as the plains got. **Built 2026-12-21, the user: take them off** |
| G14 | Floodplain hives have 15 flower points | bees | floodplain | Fewer hives there, or let the river lily patches be bigger; to weigh in step 4 |

## Step 2, as built (2026-12-21)

- **The judge:** `worldgen/SavannaLands` (`of` a biome, `at` a spot by the noise, `inLand` for a tree's foot).
- **The table:** `animal/LandShares`, a row an animal, a share a land. **To change where an animal lives, change its row and
  nothing else.** A missing row for a kind that asks is an error at once.
- **Animals from the spawner:** their files (`neoforge/biome_modifier/*_spawns.json`, type `antcolonies:land_animals`) say
  only how they come (weight, group size). A share under 1 is that part of the group's cap (`LandShares.room`), counted
  within 96 blocks (64 for the insects, which are kept no further), and what is left over a whole number is a dice for
  each 192-block square of land (128 for the insects), so a rare animal with a cap of 2 is in some squares and never in
  others. Step 2 first counted within the river's 64; over so little, a land with half the hares still filled up to all.
- **Laid animals:** each site, pan or tree rolls a dice against its land's share. New land only.
- **Plants** that grow in every land but the flats read one tag, `#antcolonies:grassy_lands`.
- Every share began as it was; `LandSharesTests` held every biome's lists against the old rules (tests: `lands`).

## Step 3, as built (2026-12-21)

The shares in the game (1 the usual number, 0 none, 2 twice as many):

| Animal | Woodland | Open wood | Floodplain | Gold plains | Flats | Thornveld | Steppe |
|---|---|---|---|---|---|---|---|
| Impala | 1 | 1 | 0.5 | 1 | 1 (about a third of the plains' herds: see below) | 0 | 0 |
| Warthog | 0.5 | 1 | 0.5 | 0.5 | 0 | 0.5 | 0 |
| Cape buffalo | 1 | 1 | 0 | 0.5 | 0 | 0 | 0 |
| Lion | 1 | 1 | 0 | 1 | 0 | 0 | 0 |
| African elephant (its own session's pick) | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| King baboon spider | 0.2 | 0.5 | 0 | 1 | 0 | 0.5 | 0 |
| Martial eagle | 1 | 1 | 0 | 2 | 0 | 1 | 1 |
| Honey bees | 1 | 0.5 | 0.2 | 1 | 0 | 0.5 | 1 |
| Scrub hare | 0.75 | 1 | 0.2 | 1 | 0 | 0.5 | 0.2 |
| Rock python | 0.5 | 0.5 | 1 | 0.2 | 0 | 0.5 | 0.5 |
| Leopard tortoise | 0.2 | 0.5 | 0 | 1 | 0 | 1 | 0.5 |
| Honey badger | 1 | 1 | 1 | 1 | 0 | 1 | 1 |
| Cheetah | 0 | 0 | 0 | 1 | 0 | 0 | 0 |
| Gemsbok, spotted hyena, vulture | 0 | 0 | 0 | 0 | 1 | 0 | 0 |
| Armored ground cricket | 0.5 | 0.5 | 0.2 | 1 | 0 | 1 | 0.2 |
| Picasso shield bug | 1 | 0.5 | 0.5 | 0.2 | 0 | 1 | 0 |
| Sun beetle | 1 | 0.5 | 0.5 | 0.2 | 0 | 0.5 | 0.2 |
| Savanna locust | 0.5 | 1 | 0.5 | 1 | 0 | 0.2 | 0 |
| Rhinoceros beetle | 1 | 1 | 1 | 1 | 0 | 1 | 1 |
| Death's-head hawk moth | 0.5 | 0.2 | 0.5 | 0 | 0 | 1 | 0.2 |
| Cicada, field cricket | 1 | 1 | 1 | 1 | 1 | 1 | 1 |

- **No herds or lions on the steppe and the thornveld** (G13, the user, 2026-12-21: "Take them off"): there is no green
  grass for them. The thornveld keeps half the warthogs, for its melons. Not for now, not never: with green grass there,
  as the plains got, their rows can go up again.
  Counted after (2 seeds, a patch a land each, 2026-12-21): no impala, buffalo, warthog or lion on the steppe; on the
  thornveld 12 warthogs and none of the others.
- **Impala on the deadwood flats** (the user, 2026-12-22: "some impala spawn in the deadwood flats not as much as the
  drylands", so the hyenas have something to hunt). Herds are laid only with water within 4 chunks, and three in four of
  the flats' pans are dry, so even a full share gives about 7 herds to a square of 1,000 by 1,000 blocks against the
  plains' 24 (worked out from the rules, not counted in a world; `impalaSites...` in the `worldgen` tests logs the count).
  A share of 0.2 would have been one herd to a square 800 on a side. There is hardly any green grass there; impala do not
  starve, their leader takes them to what grows within 24 blocks (round the wet pans) and else they wander.
- **Hunters and their prey:** the cheetah only on the plains and the hyena only on the flats, both with impala. A pride is laid only by a pan that gets a
  buffalo herd, so where herds are fewer, prides are too. Hares live in every land that has eagles.
- **Other than first drawn, by the survey:** bees on the plains and the steppe (their flowers feed a hive), few on the
  floodplain (G14: they starve there); the rhinoceros beetle in every land but the flats.
- **Old worlds:** herds, prides, families, burrows, eagles and hives change only in new land. The animals the spawner
  sends change everywhere.
- **Checked:** 28 game tests (each spawner animal comes by the world's own checks in its lands and in no other; the
  places for herds, families and burrows are about as far apart as before), and the full build.
- **Counted in new land** (the survey again on step 1's three seeds, `docs/soaks/land-survey-2026-12-21.txt`; to a square
  of 1,000 by 1,000 blocks, before and after; counted before the herds left the thornveld and the steppe):

| | Woodland | Open wood | Floodplain | Gold plains | Flats | Thornveld | Steppe |
|---|---|---|---|---|---|---|---|
| Impala | 190 / 195 | 168 / 161 | 140 / 69 | 185 / 175 | 0 / 1.5 | 147 / 139 | 172 / 154 |
| Warthog | 126 / 60 | 110 / 101 | 229 / 62 | 146 / 80 | 3 / 3 | 145 / 145 | 94 / 96 |
| Buffalo | 110 / 106 | 81 / 80 | 0 / 0 | 94 / 62 | 20 / 0 | 72 / 99 | 84 / 78 |
| Lions (all three) | 37 / 37 | 48 / 47 | 0 / 0 | 26 / 19 | 24 / 0 | 35 / 37 | 23 / 26 |
| King baboon spider | 159 / 34 | 148 / 67 | 31 / 7 | 157 / 157 | 0 / 0 | 101 / 58 | 127 / 1.6 |
| Martial eagle | 74 / 74 | 68 / 67 | 3 / 3 | 6 / 13 | 0 / 0 | 29 / 31 | 10 / 11 |
| Hives | 25 / 27 | 30 / 19 | 34 / 7 | 6 / 4 | 0 / 0 | 22 / 12 | 13 / 13 |

  A few animals count for a land where their share is 0 (3 on the flats, 1 spider on the steppe): most likely laid just over
  the border, as a site is judged by its own middle and the survey counts each animal where it stands. The thornveld's
  buffalo went up by chance: both surveys laid the same 162 pans, and there two pans without room for a herd got one.
- **The survey's shade count was wrong here too** (0% in the woodland): it took a crown's top for the ground. Fixed
  2026-12-22 (it counts the land under leaves, limbs and trunks) and counted on one patch a land, one seed: woodland 11%,
  open wood 11%, floodplain 11%, gold plains 2%, flats 11% (dead wood overhead), thornveld 8%, steppe 4%. The ground,
  grass and flower counts above were taken with crowns as ground, so they read a little low. G5 and G6 can use a full
  run (`tools/land_survey.sh`, 3 seeds) when they are built.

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

1. ~~The deadwood flats stay empty~~ **Call made (2026-12-21):** hyenas and vultures live on them; the user: "yes, put them on the flats". The
   gemsbok already does.
2. ~~Grazers eat gold grass in the dry lands~~ **Call made (2026-12-19):** no; the user: "lets just add more green grass to the golden fields just not a bright green a pleasant look I need impalas to be there im gonna add cheetahs and other things there pivotal to the ecosystem". Built the same day.
3. ~~Herds on the rocky steppe and the red thornveld~~ **Call made (2026-12-21):** the user: "Take them off". Only some
   warthogs stay, on the thornveld.
4. **Call made (2026-12-22):** some impala on the flats, fewer than on the plains.

## Not sure yet

- How many flower points a thornveld or steppe hive really gets (G2). The cast table's bee row may change.
- Whether the plains' wet pans are close enough for herds (G7).
- How a share behaves on a land's border inside one player's cap: a quiet land beside a busy one may fill up from the
  border. Not tried in play.
