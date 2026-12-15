# The rocky boulder steppe (planned 2026-12-15; nothing built yet)

The user, 2026-12-15: "Lets plan out adding the next biome to the game". This is the last of Neon's four dryland biomes,
the **rocky boulder steppe** (number 3 on Neon's list). The red thornveld plan already named it as the one after
the thornveld. Granite country like Samburu, Tsavo, Ruaha and Matobo: low boulder fields, flat rock shelves, leaning
corkwoods and orange aloes. **The big kopjes stay parked** (Neon's plan and the user's approval): they come later
with their own animals (rock hyrax, klipspringer, rock agama, leopard, rock fig).

**Read with:** Neon's card `docs/handoff/rocky_steppe_biome.md` and four-biome plan `docs/plans/drylands-four-biomes.md`
(both on `neon/studio`, pack `3ffec607`), our `docs/plans/red-thornveld.md` (how the last biome was made; this one
reuses most of its parts). **Pictures:** `references/rocky_steppe/scene.png` and `from_above.png`; Neon's three
approved pages saved there (`neon_ground_and_boulders.html`, `neon_corkwood.html`, `neon_plants.html`); the map
`references/drylands/rocky_steppe_map.png` (the steppe in purple, four seeds).

## No termites here (the user, 2026-12-14)

The same rule as the thornveld: no mounds, so no Matabele either, and nothing of the termites changes. The steppe
goes into `#antcolonies:drylands`, which `no_mounds_yet` already holds, so that takes no new line. The corkwood's
fallen branch is on Neon's list as termite food. **It stays off the food list** until Termites 2.0 (noted for Astra
below).

## What it is

Rising, sun-warmed stony ground with granite just under the dust. Low boulders and flat rock shelves break up the view.
On sunny rock lips there are orange aloe torches, and in the cool shade of the rocks there are stiff striped
sansevieria fans. Silvery grass grows in gravel pockets, coppery corkwoods lean beside the boulders, and now and then
a lone baobab stands on it. It is open, bright and hard underfoot. It is the stony opposite of the red thornveld,
which is closed in by thickets.

## Neon's pack against what we have (checked 2026-12-15)

| Part | State |
|---|---|
| `steppe_grit` (warm tan gravelly earth), its 4 ragged edge pictures | Ready. Ours to add: the colonies' soil ramps and the soil tags, as for every new soil, and its place in `GroundEdgeModel`'s order |
| `bedrock_pavement` (flush granite, plain and lichen) | Ready. Solid stone, not soil: not in `minecraft:dirt`, not diggable |
| 4 new boulder shapes (`PAVEMENT_SHELF`, `SPLIT_CREVICE`, `SUN_LEDGE`, `TOR_STACK`) | **Ready to drop in.** `worldgen/rocky_steppe_boulders.json` uses the same `Lump(x, y, z, rx, ry, rz, square, undercut)` and `sink` that `BoulderShape.Kind` already uses for the dome, balancing rock and whaleback |
| Savanna aloe (6 stages, 5 forms with a wall-hugger), sansevieria (7 looks), silver Bushman grass | Ready. Aloe in flower is heavy (about 1,800 lines a model, like the flame lily), so it is checked in a crowd of them in step 3 |
| Corkwood blocks (bark, limbs on the acacias' `acacia_limb` loader, leaves in 4 coats, roots, seedling, dead wood, fallen branch) | Ready |
| **The corkwood's shape** | **Only on the page** (`addCorkwoodStage` in `neon_corkwood.html`). `trees/corkwood_specs.json` gives only sizes. It gets ported to Java from the page's own code and matched cube for cube, as the shepherd's tree and the leadwoods were |
| Drylands impala lily | **Already in** (the thornveld's step 4) |
| Rare baobab | Ours already |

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
2. **The fade is a real 40-block fade** (Neon's standard): the gold turf thins first, then rock shelves peek through,
   then the full boulder fields. Ours thins evenly over the 40 blocks, as for the thornveld.
3. **Everything that reads `#antcolonies:drylands` gets checked** (the grass fields, the boulders, the tree lands,
   two biome modifiers). Today it means "gold grass country". The steppe must thin the gold grass by its own number,
   not lay the plains' fields over its rocks.
4. **Boulders must leave ways through.** To animals a boulder is a wall. The fields keep clear lanes between rocks, as
   the thickets do, and nothing floats on a slope (the boulders' solid stone under the ground already sees to that).
5. **Shade has to be read from the blocks.** Sansevieria grows only in rock shade and aloes only in sun. "Shade" is
   one small rule (the north side of a rock, or under an overhang or a crown) and every placer asks it.

## The steps (each one small, seen and tested before the next)

**Step 1, the land and its ground.** The biome with Neon's sky (`#64A8F2`), haze (`#EAE0CE`) and dusty olive leaves,
in `#minecraft:is_savanna` and `#antcolonies:drylands` (no mounds). Steppe grit, flat granite pavements (one in some
with lichen), pebble grit at the margins, the gold turf thinning to pockets, the 40-block fade, cobbles scattered in
the fade. `/antcolonies land steppe 8` lays it round you.
*Look for: does it read as stony ground from far off, is the tan warm (no cold grey blotches), is the fade soft.*

**Step 2, the rocks.** Neon's four new shapes beside our three: low shelves off the pavements, split slabs with a
shaded gap, sunny ledges with a cool undercut, small three-tier tors. They lie in loose clusters with lanes between,
much thicker than on the flats. My addition (real granite country): **rock pools**, shallow bowls worn into the
pavement that hold rainwater; one in four is wet, as with the flats' pans, so animals there have somewhere to drink.
`/antcolonies land boulder <shape>` gets the new shapes.
*Look for: walking through feels open between rocks, never stuck; the shapes look like weathered granite.*

**Step 3, the plants.** Aloes in clumps of 2 to 4 on sunny rock lips, one in a clump in flower, for the bees and the
hawk moth. Sansevieria in 1 to 3 fans only on shaded rock sides and in the split slabs' gaps. Silver Bushman grass
sparse in gravel pockets. Impala lilies on sunny grit (they are already in the game). All of them are made the way
`block/plant/` makes plants, and new land lays them by the shade rule.
*Look for: orange torches against the grey rock, the dark fans hiding in the shade.*

**Step 4, the trees.** First, Neon's export is checked against the page (the thorn bushes' lesson). Then the corkwood
is ported from the page into Java in its stages (seedling, young, twisted fork, leaning rock-clinger, ancient,
dead snag) and matched cube for cube (`tree/cube/`, as the shepherd's tree). Singles and pairs grow beside boulders,
leaning off the rock. It stays for good and grows from a seedling (`Forest.Tree.stays`, as the shepherd's tree and
mopane do). Cut it and it falls, and a dead snag drops its fallen branch. A rare lone baobab stands on wide open
rock. In `TreeLands`, no umbrella or camel thorns (Neon's tree table), so in this land the eagles, the bees and the
tree holes live in the baobabs.
*Look for: the copper peel and green under-bark, the leans off the rocks.*

**Step 5, the air and the sounds.** Only what reuses the thornveld's (`client/dust/GroveAir`, which asks the blocks):
the wind round you, rustling corkwood crowns, crickets at dusk, and dust off the grit. **Offered:** a heat shimmer
over bare rock at midday.

**Step 6, the check:** what really stands on new land, how fast new land is made and drawn, that no mound is inside,
which animals live there and where they drink, and a Large Biomes map.

**Tests by step** (6 servers, never a full run unless the user asks): 1 `ground`, `worldgen`, `mound`; 2 `ground`,
`land`; 3 `land`, `bees`; 4 `trees`; 5 the build's own checks; 6 a soak. Films wait for the user's word.

## Real details added (my picks; say no to any)

- **Rock pools** (step 2): real granite outcrops hold rain in worn bowls ("gnammas"), and they are often the only
  water in rock country.
- **Aloes flower in the dry season** in real life, when little else does, and sunbirds come to them. Today the shared
  season source always answers "rains", so a flowering rule tied to the dry season would mean aloes never flower. So:
  one in a clump flowers now, and it asks the season source so that it moves to the dry months once seasons come.
- **The corkwood** (*Commiphora*): papery bark peeling off a green under-bark that photosynthesises, bare most of the
  year (in leaf while the season source says "rains").

## Unsure, said plainly

- **Does deep inland really stand higher in our savannas?** `tools/flat_savannas/` squeezes the peaks, so the rise
  may be gentle or nothing. Measured in step 1. If it is flat, the steppe is still stony; it just does not climb.
- **How heavy an aloe field is to draw.** Measured in step 3 with a field of them.
- The map dumps date from 2026-12-14 (before the thornveld was built). The thornveld was cut out by its built rule,
  so the numbers should hold, but step 1 checks them on a real map.

## For the code (where each part goes)

- `worldgen/Drylands`: `ROCKY_STEPPE`, `STEPPE_INLAND`, `intoSteppe` on the shared `blocks(...)`; the biome is picked
  in `worldgen/SavannaRegion` beside the thornveld (its climate points split by continentalness), its JSON and tags
  beside it; `tools/drylands/steppe.js` reads the same number.
- `registry/GroundBlocks` (`steppe_grit`, `bedrock_pavement`), `client/GroundEdgeModel` (the steppe's fringes),
  `worldgen/DryGround` (the steppe's ground by `intoSteppe`).
- `worldgen/BoulderShape.Kind` (four new kinds from Neon's JSON), `BoulderFeature` (clusters, lanes, rock pools).
- `block/plant/` (aloe, sansevieria, silver grass rows), one shade rule shared by the placers.
- `tree/corkwood/` on `tree/cube/`, `TreeKind`, `TreeLands`, `GiantTreeStructure` size `steppe`.

## For Termites 2.0 (Astra's; nothing of it built here)

Real Macrotermes do build in rocky country, but in pockets of deeper soil between the rocks, and their mounds are
smaller there. Steppe grit is soil (diggable), and pavements and boulders are not. The corkwood's dead wood and
fallen branches are real termite food. All of this waits for Termites 2.0.

## Later, offered only

The kopjes and their animals (Neon's parked plan); a corkwood stick that roots when planted (real: people plant
corkwood cuttings as live fences); the corkwood's resin.
