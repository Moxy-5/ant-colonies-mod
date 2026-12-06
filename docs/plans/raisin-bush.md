# The raisin bush, remade from scratch (planned 2026-12-05)

The user, 2026-12-05: "lets make some berry bushes for it [the impala] to feed off of raising bushes I wasnt happy with
the original work for the raisin bushes so lets just remake them from scratch". Neon's earlier brief
(`neon/studio`, `references/inspiration/raisin_bush.brief.md`, 2026-12-02) is set aside: nothing of it is reused.

A plant, so fun first and inspired by the real one (the `CLAUDE.md` rule: realism is for the ants and termites). Every
number here is my pick; no source checking.

## The real plant (what the look copies)

The velvet raisin, *Grewia flava*, a shrub of the dry sandy savannas of southern Africa:

- **Shape:** many thin stems from one root crown, going up steeply and arching outward and over, like a fountain; the
  ends of the sprays droop toward the ground. An open, twiggy bush you can see into, about as wide as it is tall
  (1 to 2 metres). Grey-brown bark, the young twigs paler.
- **Leaves:** small and oval, in two neat rows along each twig (one row each side, so a spray is flat like a fern
  frond), grey-green on top and pale, almost white, felted underneath: a bush in a breeze flickers two colours.
- **Flowers:** bright yellow stars, five narrow petals, along the twigs in the leaf joints.
- **Fruit:** pea-sized and often twin-lobed (two round halves side by side), in ones and twos along the twigs under
  the leaves: green, then yellow-orange, then glossy red-brown when ripe; left on the bush they dry into dark wrinkled
  "raisins" that hang on for weeks (the name). Sweet; people brew beer from them.
- **Where:** loose clumps on open sandy ground, and thick round termite mounds (the mound thickets of the real
  savanna), and at the edges of big trees.
- **Who eats it:** impala and kudu browse its leaves and pick up its fruit; baboons, monkeys, hornbills, guineafowl,
  tortoises and jackals eat the berries; hares lie up under it.

## What a player sees (my picks)

- **Size:** a grown bush is about **2 blocks tall and 3 across**, rounded: a dome over its root crown with drooping
  sprays reaching about a block out each side. Beside the impala (back 1.2 to 1.3 blocks, ears 1.8) it stands about
  head high, so an impala browses its side with its head up, as the real one does; a player sees over it standing on
  a block. Young bushes are a single block, knee high; a sprout is a few leaves.
- **Its round (asked of the shared season source, `Seasons`, as the season rule says; today it always answers the
  rains, so every bush keeps going round):** leafy, then flowers (about 1 day), green berries (2 days), ripe (2 days),
  raisins (3 days, a few dropped on the ground under it), then leafy again (2 days) before the next flowers. About
  10 days a round, each bush on its own clock, so a clump shows several stages at once.
- **Picking:** right-click a ripe bush for its berries (a food, 2 hunger, eaten quickly like sweet berries) or a
  raisin bush for raisins (3 hunger, the better food); it goes back to leafy. No thorns, no damage: walking into it
  slows you a little.
- **Who uses it:**
  - **The impala** browses its leaves (head up into the side of the crown), picks its ripe berries and raisins off it,
    and eats fallen raisins off the ground. A bush with fruit in its range is preferred over grass (one change to the
    impala's "next bite" pick, not a new system).
  - **The scrub hare** lies up under it by day (`#antcolonies:hare_cover`); the **savanna insects** hide in it.
  - **The termites:** a dead bush (burned) is dry plant matter, their food.
  - Later (when they come): baboons, hornbills, the leopard tortoise, jackals.
- **Where it grows (new land):** loose clumps of 2 to 5 bushes, about one clump every 32 blocks of open savanna, more
  round termite mounds and at the edges of big trees' crowns; never on the floodplain's wet ground, river mud, sand
  bars or in pans.

## How it is built in Minecraft (my picks; changed while making step 1, see "Step 1, as it stands")

- **One block draws the whole bush.** A block's model may reach one block past its own on every side and one block up,
  exactly a grown bush (3 across, 2 tall); the eight blocks round it are kept free by invisible blocks (as the spider
  burrow's guard) so routes go round it, grass does not grow in it and nothing is put into it; clicking any of them
  is clicking the bush. A young bush is its own block alone (reaching a little past its sides). One block, one
  judge: its block state holds the bush's stage and Minecraft's own random ticks move it on (as every crop).
  The first plan (a part in every block) was dropped: a stem crossing a block's side would be cut in two, and the
  lighting and culling gain is small for an open shrub.
- **The look in Minecraft's pixels:** every stem and twig drawn in its own upright plane and turned to its heading
  (16 headings, 22.5 degrees apart: the four sides times Minecraft's -45 to 45 turns); leaves as small boxes three
  quarters of a pixel thick in two rows along the twigs (drawn without their two small end faces), berries and
  flowers as boxes of a pixel or a pixel and a half. Seen from every side.
- **Cost:** the model is baked once into the chunk, as every block, so a savanna of bushes costs frame time and video
  memory through its face count. Budget: about 1,500 faces a grown bush (my pick: with clumps every 32 to 40 blocks
  about 200 to 300 bushes round a player, about as much as the tall grass), measured in the game in step 3.

## The game balancer's check (to measure in step 3)

- One clump every 32 blocks, 2 to 5 bushes each: a herd's range (48 blocks round home) holds about 7 clumps, so a herd
  always has bushes in reach, and their rounds (10 days, 2 ripe) mean about one clump in five has ripe fruit at any
  time: a herd walks to fruit, not from fruit to fruit.
- Fruit eaten by a herd is gone till the next round, so a herd strips its own range and goes back to grass; nothing
  starves (the impala does not need the bushes).
- Bushes and termites: a clump round a mound is real and makes a mound a little island; the bushes take no room the
  termites need (they grow at the mound's foot, never on it).

## Steps (each with the user's OK, the workshop's way)

0. **The impala merged in** (2026-12-05): the impala's step 1 was built on `claude/impala-game` but never reached the
   branch the game runs from; this plan's branch `claude/raisin-bush` holds it and every newer work.
1. **The look, offline** (`python tools/raisin_bush.py` writes `references/raisin_bush_look.html`, the artifact "The
   Raisin Bush"): the grown bush, a young one and a sprout on a block grid beside the impala and a player; the shape in
   plain colours first (the user's OK), then every stage of its round and the paint (the user's OK).
2. **The blocks in the game:** the parts and their models written by the same tool, the stages, picking, the berries
   and raisins as food, a command to put one down (`/antcolonies bush raisin <stage>`), tests (`land`), a frame film
   beside the page.
3. **Out in the world:** new land grows clumps (where it grows, above); the frame cost of a savanna of them measured;
   the balance check measured; the hare, insects and termites using it.
4. **The impala feeds from it:** a `browse` clip (head up into the crown) made offline and checked, then in the game:
   browsing, picking berries and raisins, eating fallen raisins with its grazing clips; tests and films.

## Step 1, as it stands (2026-12-05, `claude/raisin-bush`)

- **Built:** `tools/raisin_bush.py` grows the bush from a few seeded numbers and writes the page
  `references/raisin_bush_look.html` (the artifact "The Raisin Bush",
  https://claude.ai/artifact/XdcZhTpabMihgbxjRvZUkF): grown (three of them, A to C), young, sprout and a clump, its five
  stages (leafy, flowers, green berries, ripe, raisins, a few raisins dropped under it), beside the game's impala ewe
  and ram and a player, Minecraft's own face shading (top 1.0, north and south 0.8, east and west 0.6, bottom 0.5).
  `python tools/raisin_bush.py counts` prints each bush's size and cost.
- **The shape (my picks):** a vase: 5 leaning stems from a root crown 3 to 8 pixels across, each curving up to its
  peak (17 to 21 px) and over to a drooping tip 3 to 7 px off the ground about a block out, most forking once; 2
  upright stems making the top (about 28 px). Grown: 1.7 to 1.8 blocks tall, 2.5 to 2.8 across. Leaves 3.25 by 1.5
  px, every 1.5 to 2.1 px along stems and twigs; berries 1.5 px (raisins 1.25), in ones and twin-lobed twos.
- **Tried and dropped on the way (my own checks):** stems laid on the block grid (2,300 boxes, a pixel-counting slip
  doubled it); stems rising straight then arching (an umbrella tree with a trunk); leaves a quarter pixel thick
  (vanish from the side: bare twigs).
- **Two fails, so stopped (the two-fails rule):** the stems drawn as one-pixel stairs cost about 2,500 faces a bush
  (fail 1); drawn as two-pixel stairs to save cost they turned chunky and woody (fail 2). The idea assumed a curved
  stem must be stairs of upright boxes; a block model can instead tilt a straight box by 22.5 or 45 degrees. **New
  idea (my recommendation, waiting for the user's go):** each stem as 5 or 6 straight sticks tilted at those angles
  (its plane then one of the four sides, its twigs and leaves still turned to any of the 16 headings): about a third of
  the stems' cost, thinner and smoother stems, the leaves and fruit unchanged.
