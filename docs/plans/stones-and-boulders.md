# Stones and boulders, and the crack a cricket spends the day in (planned 2026-12-05)

The user, 2026-12-05: "I want to add boulders and stones to the game but we need to plan it out. The entire reason why
I'm doing this is for the crickets to hide under in the day and later on other insects. First measure the cricket and
see how seamless we can make a small crack for it to fit under the rock."

Rocks are scenery and the cricket is an animal, so this is fun first, inspired by real life: every number here is my
pick unless it says otherwise. (Real crickets and katydids do shelter by day under stones, in a little scraped hollow
in the soil, and so do scorpions, centipedes and millipedes; real Matabele ants nest under rocks too.)

The look page: `references/stone_crack_preview.html` (`python tools/stone_crack_preview.py`), the artifact "A Crack
Under a Stone". A stone on savanna grass with the crack under it and the game's own cricket asleep inside, at every
size; the crack 2.5, 3 or 4 px; scooped in the soil or cut into the stone; cut open, lifted, its box shown. The stone on
the page is a stand-in, drawn with Minecraft's granite or andesite texture; the stones' own look is step 4.

## The cricket, measured

From the game's model and clips (`tools/stone_crack_preview.py` measures every part at every 0.05 s of each clip, at
the drawn scale 0.160, so 1 model unit is 0.01 block; 1 px below is a sixteenth of a block, as on a block):

| At size 1 | blocks | px |
|---|---|---|
| Body length | 0.30 | 4.8 |
| Length with antennae | 0.41 | 6.5 |
| Across its legs | 0.24 | 3.9 |
| Its back (body only) | 0.139 | 2.2 |
| Highest part standing (its hind knees) | 0.150 | 2.4 |
| Highest resting (`idle`, antennae waving) | 0.163 | 2.6 |
| Highest walking (`walk`) | 0.165 | 2.6 |
| Highest scuttling (`walk_fast`) | 0.176 | 2.8 |
| Its box (what Minecraft's physics moves) | 0.32 wide, 0.20 tall | 5.1 by 3.2 |

The world makes crickets 0.9 to 1.1 of that (its life file), and its box grows with it (Minecraft's `SCALE`): the
biggest rests at 0.179 and its box is 0.22 tall.

## How small the crack can be

- **With Minecraft's own physics (the cricket walking in by itself):** its box must fit the gap, so the crack needs 4 px
  (0.25) for the biggest, and a dip in front of the stone at least as long as its box (6 px), or its box rests on the
  grass behind it and its front hits the stone's edge. That reads as a pit in front of every stone.
- **With a move of its own (my pick):** the spider already goes in and out of its burrow this way (`SpiderDen`, drawn
  where its clip puts it, `SmallCreature.pinnedRoot`, a slim box, no physics while in). Done the same way, the crack only
  has to fit the cricket you see: **3 px (0.19 block) holds every cricket at rest** (the biggest 0.179, 0.1 px to
  spare; the usual one 0.4 px). Going in it creeps low (a new clip, below), so the mouth can be the same 3 px.
- **2.5 px** is too low: a resting cricket's knees and antennae go up to 0.4 px into the stone. **Under 2 px** nothing
  fits: its body alone is 1.8 px tall.

## Where the crack is: scooped in the soil (my pick)

The stone lies flat on the ground all round. The crack is a little hollow **scooped out of the soil under the stone's
front edge**: a rounded chamber about 8 by 9 px, 3 px deep, its rim a pixel shallower, its way out under the stone's
last row and a small crescent of scraped lip in front. From where a player stands it is a dark notch at the stone's foot.

Why the soil and not the rock:
- **It comes dark by itself.** The ground block with the hollow lets in only a little light while a rock covers it (my
  pick: it takes 10 levels, so about 5 of 15 inside by day). Minecraft lights a block's inner faces, and an entity, by
  the light inside the block, so the hollow, the cricket in it and the stone's underside (lit from the block below) are
  all shaded with nothing painted. Cut into the rock instead, the hollow is inside the stone's own block, which lets
  light through, so its inside would have to be painted dark and the cricket darkened by hand.
- **One block for every rock:** the same hollow lies under a stone, a boulder's edge, later anything lying on the ground.
  In the rock, every rock shape would need a hollow version.
- It looks right: the stone sits flush; in the rock the gap becomes an arch, which on a low stone eats its whole front.

The page shows both; in the rock stays the fallback.

## What a player sees

- Walking the savanna by day: stones lying in the grass here and there, now and then a stony patch, now and then a
  boulder. Under the front edge of some, a dark notch.
- Crouched by one at noon, its antennae tips may show at the crack.
- Break the stone (lifting it): the cricket is there in its scrape; it hunkers, snaps its mandibles, then scuttles off
  (its own `threat_hunker` and `walk_fast`), squirting yellow blood if touched, as today.
- At 17:00 the crickets creep out and go grazing; at 7:00 back under a stone, often the same one.

## The blocks

1. **The hollow** (`rock_hollow`, my name): a ground block looking exactly like the one it replaced (a `ground`
   property: grass, coarse dirt or dirt; the grass tinted by the biome as Minecraft's grass is), with the hollow facing
   one of four ways. Its shape follows the hollow, so nothing floats or sinks at its edge. Covered by a rock it takes 10
   light levels; uncovered (the rock gone) only 1, so a lifted stone's scrape is lit (a `covered` property, kept by the
   block above). Route planning sees plain ground (`isPathfindable` false; animals walk over the rock on it, never
   into the hollow). Never suffocates. Drops dirt. Termites leave it alone (`colonyframework:keeps_digging_off`).
   Uncovered for a few days it turns back into its ground (grass grows over a lifted stone's patch).
   **One cricket each:** each hollow is a Minecraft point of interest with one ticket, as a villager's bed is, so a
   cricket finds the nearest free one with one cheap question (`PoiManager`) and claims it; a boulder's bigger hollows
   later have more tickets or a bigger size class.
2. **Stones** (`savanna_stone`, my name): one-block rocks lying flat, about 10 to 15 px across and 4 to 8 tall, a few
   rounded, lumpy shapes drawn from 1 px cubes by a tool (block models written as the burrow tools write theirs), turned
   any of four ways, the crack's side toward its facing. Collision a few stacked boxes, so players (step 0.6) and animals
   walk over it. A soft contact shadow on the grass round it (Minecraft's own corner shading, by giving the stone a full
   block's shade value). Break it and it drops itself; placed again it is just a stone, and scrapes its hollow after a
   day or so if it lies on soil (my pick).
3. **Boulders:** 2 to 3 blocks across and 1 to 2 tall, rounded granite, each a set of block pieces that draw their slice
   of one rock (as the acacias' limb blocks draw theirs), a few designs; 1 to 3 hollows round each foot.

The stones' own texture (a savanna granite, pinkish grey with lichen spots, or a plainer grey) is shown to the user on
the page before it goes in.

## The cricket's day under a stone

- **At 7:00** (its hours end): the nearest free hollow within 10 blocks (my pick; plants are looked for within 6 today);
  none, a plant as today. It walks to the hollow's mouth, faces it and **creeps in** (pinned, no physics, a slim box).
- **By day:** it rests in the hollow facing the mouth (`hide_rest`: still, antennae slowly feeling). It remembers its
  stone and tries it first next dawn (my pick).
- **At 17:00:** it **creeps out**, pausing in the mouth with its antennae out first, and goes about its night as today.
- **Disturbed:** the stone broken, it is uncovered: it hunkers and scuttles off, and its claim ends. Anything else
  (a player near, a spider walking past) it ignores in there, as real ones keep still.
- **Three new clips** (made offline first, then the game, the animation rule): `creep_in` (head first, body pressed
  down, antennae swept back, hind knees folded; its own path), `hide_rest`, `creep_out`, each at sizes 0.9 to 1.1.

## In the world, and the balance

- **Laid with new land** in the savanna (quiet savannas too: stones are land, not animals): stony patches of 4 to 12
  stones within 8 blocks about one every 40 blocks, lone stones about one per 24 by 24, boulders about one group every
  128 blocks (my picks, to see in a new world). Never on a mound, a burrow, in water or against a trunk; each stone over
  a hollow facing a random way.
- **Will the crickets find them?** About 20 crickets live round a player (the spiders plan's step 1). With the numbers
  above there is about one stone per 150 square blocks, so about 2 within a cricket's 10 blocks on average; patches
  bunch them, so by my estimate about 3 crickets in 4 find a stone at dawn and the rest sit in grass. To be measured
  in a soak, not guessed.
- **The spawner** may also put a cricket in a free hollow by day (the hollow counts as cover): lift a stone at noon and
  sometimes there is one.
- **With the spider:** crickets are out 17:00 to 7:00 and the spider hunts 19:00 to 22:00, so stones change nothing at
  night; by day a cricket under a stone is safe.

**Since 2026-12-13 the rock itself is in the game** (Neon's stone, `claude/woodland-grass-and-boulders`,
`docs/plans/dry-savanna.md`, "The woodland's grass and the boulders"): boulders and loose cobbles lie in the dry savanna
of new land, so step 4's look and shapes are done (its `savanna_stone` is now the whole building block; a one-block rock
with a crack needs a name of its own). Left here: the hollow under a boulder's edge, the one-block stones over a hollow,
and the cricket's day in it; a boulder's foot is `BoulderFeature.lay`'s ring.

## Steps

1. **The hollow and one stone** (blocks only): the hollow block (three grounds, four ways, covered and uncovered), one
   stone shape, `/antcolonies stone` lays a stone over a hollow at the player's feet; filmed beside the page's cameras;
   players and animals walk over it; the light inside measured.
2. **The cricket's three clips offline** (`creep_in`, `hide_rest`, `creep_out`, a new tool like
   `tools/spider_burrow_clips.py`), checked with `clip_check.py` (nothing in the stone or the soil) and shown on the page
   for the user's OK.
3. **Its day under the stone in the game** (finding, claiming, in, rest, out, disturbed), tests in `land`, a film (its
   cameras checked first).
4. **The stones and boulders:** the stone shapes, the boulder designs and their hollows, their own texture (the user's
   look first), the stone item.
5. **In the world:** laid with new land, the spawner's hollows, a worldgen test, the share of crickets finding a stone
   measured.
6. **The check:** a full run, a soak with the spiders and insects.

## Later (sockets, not built)

Other tenants for the hollows: scorpions (the thick-tailed and emperor scorpions on the list) and sun spiders in
boulders' bigger hollows, millipedes and centipedes; the Matabele under boulders (the user's call in
`docs/plans/matabele-homes.md`, ants strict realism: the real ants do nest under rocks); baboons and the otter turning
stones over; river stones for the rapids and the crabs; the kopjes (parked, `docs/LIVING-THINGS.md`) built from the same
boulder pieces.
