# The rocky steppe (planned 2026-12-15, remade the same day to Neon's v2; nothing built yet)

The user, 2026-12-15: "Lets plan out adding the next biome to the game". This is the last of Neon's four dryland biomes,
the **rocky steppe** (number 3 on Neon's list). Granite country like the Serengeti's kopjes, Matobo, Samburu and Tsavo.
**Remade to Neon's v2 the same day** (the user: "I wasnt happy with the rocky steppe yet so I had neon make the kopjes
and remake the trees"): the kopjes are no longer parked, they are the heart of the land; the low half-block boulders of
v1 are out; the corkwood is remade and a second tree, the red-leaved rock fig, is added; and a third pass of extras
(lichen, the resurrection bush, the fireball lily after rain, rock art, rock gongs, grottos, the air).

**Read with:** Neon's card `docs/handoff/rocky_steppe_biome.md` (on `neon/studio`, commits `ac0ab541` and `e432ed64`),
our `docs/plans/red-thornveld.md` (how the last biome was made; this one reuses most of its parts). **Neon's approved
pages, saved in `references/rocky_steppe/`:** `neon_kopjes_v2_studio.html` (the six kopjes), `neon_trees_v2_studio.html`
(corkwood and rock fig), `neon_wonders_and_grotto_studio.html` (the extras and the grotto), and from v1 still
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
| **The six kopjes** (`worldgen/rocky_steppe_kopjes.json`): tors `BALANCING_TOR` 8 tall, `SPLIT_CLEFT_TOR` 7, `TERRACE_OVERHANG` 8 (14 to 16 across); hero kopjes `CASTLE_KOPJE` 15, `SENTINEL_PROMONTORY` 14, `WHALEBACK_CROWN` 12 (24 to 26 across) | **Shapes as data** (lumps, carves, pools, soil pockets), but the block rule (when a cell is a slab, a stair or a wall) is written only in words in the JSON and in code on the page (`generateKopjeBlocks`). Ported from the page's code and matched block for block, as the shepherd's tree was. **Only Minecraft's own blocks:** packed mud skirt, dripstone block body, andesite crowns, tuff in the shade and the streaks, cobblestone accents, their slabs, stairs and walls, real water. No placement numbers: how many and how far apart is ours |
| v1's four low boulders (`rocky_steppe_boulders.json`) | **Superseded** (Neon's card: no half-block boulders on the kopjes; the apron is Minecraft rubble and our cobbles). My pick: none of our half-block boulders in the steppe, so the rock reads as one kind |
| Aloe, sansevieria, silver Bushman grass | Ready; Neon fixed their composite models for our `CompositePartsTest`. Aloe in flower is heavy, checked in a crowd in step 3 |
| **Corkwood v2** (6.5 to 9.5 blocks, full-block trunk, 12 px collars, 8 px limbs on our `acacia_limb` loader; sapling, young, bottle-fork, leaning rock-clinger, ancient, dead snag) | Blocks ready. **The shape only on the page** (`addCorkwood`); `corkwood_specs.json` gives sizes only. Ported and matched cube for cube |
| **Red-leaved rock fig** (*Ficus ingens*; cliff-hugger and ancient; emerald leaves, copper new flush, hanging drapes, pale cliff roots; `rock_fig_fruit`) | Blocks ready, on our `acacia_limb` loader. **The shape only on the page** (`addRockFig`), and its cliff roots are **placed by hand** for each scene there: in the game they need a rule that follows the real rock face (step 4) |
| Pass 3: `granite_lichen` (3 tones, clings like glow lichen), `resurrection_bush` (dry, waking, alive), `kopje_rain_lily` (and its bulb), `kopje_rock_art` (4 pictures), `kopje_rock_gong` (3 pitches), grotto kit (`rock_fig_cave_root`, `grotto_fern`, `grotto_moss`, `kopje_salt_vein` and its salt), 5 particles | Models, pictures and a spec (`data/antcolonies/rocky_steppe/wonders_and_ambience_spec.json`); **no behaviour and no sounds**: all ours. The grotto's own shape is only words (6 to 12 blocks deep, 1 to 2 skylights, a seep pool) |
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
   **My pick for the spacing (real kopjes stand in loose groups in open grass):** one kopje group to about every
   130 by 130 blocks (about 15 in a typical 500-across steppe), each a hero kopje with 0 to 3 tors round it within
   40 blocks, the tors 12 or more apart; open grit and pavement between groups. Measured on the map in step 2.
5. **Kopjes leave ways round.** To animals a kopje is a wall: groups keep open lanes between rocks, and a kopje's root
   goes 2 to 3 blocks into the ground (Neon's rule) so none floats on a slope.
6. **Dark rock grows monsters.** Minecraft spawns zombies and skeletons on any dark solid block, day or night. The dens
   under overhangs and the grottos are dark. Measured in step 2 and step 6 (light under each overhang); my pick if
   they spawn: the deep floor cells get a bottom slab (Minecraft spawns nothing on one) rather than a new rule.
7. **Shade is read from the blocks.** Sansevieria grows only in rock shade, aloes and lichen only in sun. "Shade" is
   one small rule (the north side of a rock, or under an overhang or a crown) and every placer asks it.
8. **The pools are one rule.** Every gnamma pool, on a kopje's terrace or worn into a ground pavement (my addition,
   so grazers that cannot climb have water too), is laid wet or dry; rain fills a dry one with real water and after
   some dry days it dries again. Rain is weather, not season, so reading it does not break the one-season-source
   rule.

## The steps (each one small, seen and tested before the next)

**Step 1, the land and its ground.** The biome with Neon's sky (`#64A8F2`), haze (`#EAE0CE`) and dusty olive leaves,
in `#minecraft:is_savanna` and `#antcolonies:drylands` (no mounds). Steppe grit, flat granite pavements (some with
lichen), pebble grit at the margins, the gold turf thinning to pockets, the 40-block fade, cobbles in the fade.
`/antcolonies land steppe 8` lays it round you.
*Look for: does it read as stony ground from far off, is the tan warm, is the fade soft.*

**Step 2, the kopjes.** First Neon's six kopjes are built from the page's own code and compared block for block with
the page. Then the structure (spacing above), the apron of Minecraft rubble and cobbles, the gnamma pools (wet or dry,
filling with rain), the ground pavements' pools, the soil pockets on the terraces (where figs and aloes will go).
`/antcolonies land kopje <shape>` puts one in front of you.
*Look for: they read as granite in the real Minecraft textures (the page painted look-alikes); you can climb and walk
through them; walking between them feels open.*

**Step 3, the plants and the rock's skin.** Aloes in clumps on sunny ledges and lips, one in a clump in flower;
sansevieria only in shade and in the clefts; silver Bushman grass in gravel pockets; impala lilies on sunny grit;
granite lichen in patches on sunny tops and east and south faces; resurrection bushes in cracks; fireball lily bulbs
on the runoff at a kopje's foot. **After rain** (the desert bloom): the bushes wake (dry, waking, alive in about 20 s)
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

**Step 5, the shelters: grottos, rock art, gongs.** A grotto in about one hero kopje in 2: a vaulted chamber 6 to 12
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

**Step 7, the check:** what really stands on new land, how fast new land is made and drawn, that no mound is inside,
monsters in the dens and grottos, which animals live there and where they drink, and a Large Biomes map.

**Tests by step** (6 servers, never a full run unless the user asks): 1 `ground`, `worldgen`, `mound`; 2 `ground`,
`land`, `worldgen`; 3 `land`, `bees`; 4 `trees`; 5 `ground`; 6 the build's own checks; 7 a soak. Films wait for the
user's word.

## Real details added (my picks; say no to any)

- **Pools on the ground too** (step 2): Neon's gnammas sit on kopje terraces; real ones also wear into flat ground
  pavements, and those are the only water grazers there can reach. Wet or dry by the one pool rule.
- **The kopjes in groups** (step 2): real kopjes stand in loose groups in open grass, so a hero kopje with tors round
  it, not single rocks evenly spread.
- **Aloes flower in the dry season** in real life, when little else does, and sunbirds come to them. Today the shared
  season source always answers "rains", so a flowering rule tied to the dry season would mean aloes never flower. So:
  one in a clump flowers now, and it asks the season source so that it moves to the dry months once seasons come.
- **The corkwood** (*Commiphora*): papery bark peeling off a green under-bark that photosynthesises, bare most of the
  year (in leaf while the season source says "rains").
- **The rock fig's red flush** (*Ficus ingens*): its new leaves come out copper-red, then turn green; Neon painted both.
  Once seasons come, the flush follows them; till then the tree shows both, as on the page.

## Unsure, said plainly

- **Does deep inland really stand higher in our savannas?** `tools/flat_savannas/` squeezes the peaks, so the rise
  may be gentle or nothing. Measured in step 1. If it is flat, the steppe is still stony; it just does not climb.
- **How heavy an aloe field is to draw.** Measured in step 3 with a field of them.
- **How the kopjes look in Minecraft's real textures.** Neon's page painted look-alikes of dripstone, andesite and
  tuff. The first look in the game is in step 2.
- **Whether the dens and grottos spawn monsters**, and how many dark cells they have. Measured in step 2.
- The map dumps date from 2026-12-14 (before the thornveld was built). The thornveld was cut out by its built rule,
  so the numbers should hold, but step 1 checks them on a real map.

## For the code (where each part goes)

- `worldgen/Drylands`: `ROCKY_STEPPE`, `STEPPE_INLAND`, `intoSteppe` on the shared `blocks(...)`; the biome is picked
  in `worldgen/SavannaRegion` beside the thornveld (its climate points split by continentalness), its JSON and tags
  beside it; `tools/drylands/steppe.js` reads the same number.
- `registry/GroundBlocks` (`steppe_grit`, `bedrock_pavement`), `client/GroundEdgeModel` (the steppe's fringes),
  `worldgen/DryGround` (the steppe's ground by `intoSteppe`).
- `worldgen/kopje/`: the six shapes read from Neon's JSON, the block rule ported from the page (`generateKopjeBlocks`,
  matched by a build check as the shepherd's tree is), the structure and its spacing, the pools (one rule, wet or dry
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
lions do); Neon's next pass, a shallow kopje cave biome under the steppe (reusing the grotto kit); a corkwood stick that roots when planted (real: people plant
corkwood cuttings as live fences); the corkwood's resin.
