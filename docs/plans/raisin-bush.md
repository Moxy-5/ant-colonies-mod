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
  - **The scrub hare** lies up under it by day (`#antcolonies:hare_cover`); the **savanna insects** hide in it and come for its flowers and fruit ("The insects at the fruit", below).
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
- **The look in Minecraft's pixels: painted sprays on stick stems (the user, 2026-12-06: "thats alot of faces for a
  berry bush any ideas?", then "That sounds perfect build it that way").** Drawn as boxes the bush cost about 2,470
  faces always there and 3,200 ripe (stems and twigs as pixel stairs 1,230, 260 leaf boxes 1,040, berries and stalks
  700). Now, as Minecraft draws every plant (sweet berry bush, saplings, flowers):
  - **The sprays are flat painted pictures** (cutout, the leaves painted pixel by pixel at Minecraft's own 16 a block):
    each spray a cross of two pictures along its twig, one upright (the frond from the side, its droop painted) and one
    lying flat (the frond from above, its two rows of leaves), both turned to the spray's heading (16 headings). A real
    velvet raisin spray is flat like a fern frond, so the flat picture is its real shape; the flat picture's underside
    is painted the leaf's pale felted underside, and the upright pictures' two sides differ (more pale leaves on one),
    so the bush shows two colours as you walk round it.
  - **The stems are straight sticks** a pixel thick tilted at Minecraft's own angles (0, 22.5, 45, 67.5 and 90 degrees
    from level). A box may turn about one axis only, so a tilted stick leans toward one of the four sides; drawn that
    way the bush was a plus sign from above (my own check, 2026-12-06). So **each stem with its sprays is its own part
    of the model, turned to any heading**: NeoForge 1.21.1 bakes every block model through its `ElementsModel`, which
    applies a model's root `transform` (any rotation), and its `neoforge:composite` loader bakes each child model with
    its own (read in NeoForge 21.1.256's sources: `UnbakedGeometryHelper.bake`, `CompositeModel.bake`,
    `composeRootTransformIntoModelState`). The five outer stems spread about 72 degrees apart, their forks 30 to 45
    degrees off them, the two upright ones opposite; the sprays turn in 22.5 degree steps within their stem's part.
    Step 2 must check the transform's turn sign and its origin (the crown, the block's centre) on a frame film.
  - **The round is a change of paint, not of shape:** one shape a bush, a sheet of paintings for each stage (leafy,
    flowers, green, ripe, raisins) and for the fruit left (below); flowers and fruit painted at the leaf joints (a
    flower where the berry will hang), a few berry bunches kept as small boxes at the perches so the fruit stands out
    and an insect sits on a real bump (their colour from the sheet, see-through when the stage has no fruit), fallen
    raisins as small boxes on the ground (shown in the raisins stage).
  - **Each bush's own block state says which shape it is** (three grown shapes, A to C, each in four turns: chosen when
    it is put down, so the server knows where its perches are) and its stage and fruit left.
- **Cost:** the model is baked once into the chunk, as every block, so a savanna of bushes costs frame time and video
  memory through its face count. Budget: about 1,500 faces a grown bush (my pick: with clumps every 32 to 40 blocks
  about 200 to 300 bushes round a player, about as much as the tall grass), measured in the game in step 3; the
  painted bush is about 570 to 620 at every stage. The paintings go into the block atlas (keep each bush's sheets small, sides a
  multiple of 16 so the atlas keeps its mipmaps).

## The insects at the fruit (added 2026-12-06, the user: "will insects still be able to climb up it to get the fruit?", then "add the insects to the plan")

Fun first, inspired by the real insects (every number my pick):

- **The sun beetle** (a flower chafer: the real ones crowd onto flowers and ripe fruit) flies in by day and lands on a
  perch at a flower or a ripe berry or raisin; eats there with its `fruit_nibble` (15 s), flies on.
- **The armored ground cricket** (real ones climb shrubs and crops at night to feed) climbs a stem after dark to a perch
  at ripe fruit or raisins and eats with its `graze_chomp`; climbs down again.
- **The Picasso shield bug** (a sap sipper) climbs by day to a perch and sips at the twig or the fruit (`sap_sip`), at
  any stage of the round; its kind gather on the same bush, as they do on plants now.
- **How (the bush is grown by my own tool, so it knows every stem and every fruit):** the tool writes with each bush
  shape its **climbing lines** (from the ground at a stem's foot up its sticks and out along a spray's twig) and its
  **perches** (a point on a twig over a fruit joint, the way the insect faces, whether a berry box is there). A climbing
  insect is held on its line as the spider is held at its burrow's mouth (`SmallCreature.pinnedRoot`), never Minecraft's
  own walking, so the stems being only paint does not matter; the beetle's `BeetleFlight` lands it on a perch. The
  insects use the bush's perches turned with the bush's own turn (its block state).
- **The fruit left:** a bush with fruit holds a count of bites (my pick: 12 when ripe, 12 again as raisins); an insect
  takes one a visit, an impala three, a player picks them all. Its paint shows all (12 to 7 left), half (6 to 1:
  half the joints bare, the boxes of half the bunches see-through) or none (picked: the leafy paint till the next
  round).
- **Balance (to measure in step 5):** insects are many (the `savanna_insect` group, cap 40 round a player) but take a
  bite each and rest between visits (an insect visits one bush at most once a game hour), so a herd of impala still
  strips most of the fruit; the spider's hunt round the bushes is a bonus (insects gather there at night).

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
   plain colours first (the user's OK), then every stage of its round and the paint (the user's OK). Since 2026-12-06
   painted sprays on stick stems, with its climbing lines and perches shown.
2. **The blocks in the game:** the parts and their models written by the same tool (the elements as the page draws
   them, the sheets as the block's textures, the perches and climbing lines as data the game reads), the stages and the
   fruit left, picking, the berries and raisins as food, a command to put one down (`/antcolonies bush raisin
   <stage>`), tests (`land`), a frame film beside the page.
3. **Out in the world:** new land grows clumps (where it grows, above); the frame cost of a savanna of them measured;
   the balance check measured; the hare, insects (hiding) and termites using it.
4. **The impala feeds from it:** a `browse` clip (head up into the crown) made offline and checked, then in the game:
   browsing, picking berries and raisins, eating fallen raisins with its grazing clips; tests and films.
5. **The insects at the fruit** (above): the beetle lands on a perch, the cricket and the shield bug climb the lines,
   each eats a bite; the fruit left goes down; tests and films (the animation checks rule).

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

## Step 1, the painted bush (2026-12-06, `claude/raisin-cards`)

The user, 2026-12-06: "thats alot of faces for a berry bush any ideas?" (my measure: 2,470 faces always there, 3,200
ripe: stems and twigs 1,230, leaves 1,040, berries and stalks 700); my recommendation, painted sprays on stick stems,
taken ("That sounds perfect build it that way and add the insects to the plan").

- **Built:** `tools/raisin_bush.py` grows the bush as a block model's elements (from, to, one turn, faces with uv as
  FaceBakery lays them) in parts turned about the upright, paints its sheets (seven a grown bush, 192 by 128 to 144
  texels; one for a young bush and a sprout) and writes its perches and climbing lines; the page draws the elements
  exactly so (Minecraft's face shading blended for turned faces, cutout, nearest texels). The first try is kept in
  `tools/raisin_bush_boxes.py` for the page's **Drawn as: Side by side**.
- **Its figures (bushes A to C):** 1.61 to 1.67 blocks tall, 2.86 to 2.89 across; 568 to 617 faces at every stage
  (stick stems 222 to 264, the sprays' pictures 240 to 268, berry boxes 60 to 66, fallen raisins 25 to 40); 60 to 67
  sprays; 57 to 61 perches. A young bush 0.56 to 0.58 tall and about 100 faces; a sprout 26.
- **My picks on the way:** a leaf at every texel along a twig, one side then the other (every other one looked lacy);
  leaves a fuller five or seven texel oval; side sprays 6 to 9 texels on the outer stems; the stems' end sprays
  droop 3 to 5 (a longer painted droop hung like a curtain); the two upright stems bend little and throw their sprays
  sideways and back over the middle (the crown was two lobes); berry boxes 1.5 px (twins 1.25); a twentieth of a
  standing picture's leaves pale on one side, a sixth on the other; the inner sprays a tenth darker.
- **Left for step 2:** the composite model and its parts' transforms in the game (and a frame film beside the page);
  how many shapes and turns a block state carries; the atlas room the sheets take (21 sheets for three grown shapes,
  about 0.5 million texels).

## Step 2, the blocks in the game (2026-12-06, `claude/raisin-bush-game`)

The user, 2026-12-06: "It looks good put it in game I may change the color later so it fits in with the savanna but
this is perfect". The colours are one table, `PAL` in `tools/raisin_bush.py`: change one there and run
`python tools/raisin_bush.py` (the page) and `python tools/raisin_bush.py game` (the game's files).

- **The files, written by the tool (`python tools/raisin_bush.py game`):** each shape's parts
  (`models/block/raisin_bush/<kind>_<n>/p<i>.json`: a stem with its sprays, its berry boxes and fallen raisins; cutout,
  no ambient occlusion), a `neoforge:composite` model for every shape and sheet (`grown_<n>_<sheet>.json`, each part a
  child with its `transform`, a turn about the upright through the block's middle, `"origin": "center"`), the sheets
  (`textures/block/raisin_bush/`, 28 pictures, 0.58 million texels in the block atlas), the block states (the grown
  bush's 780: 3 shapes, 4 turns, 5 stages, 0 to 12 bites), the outline, perches and climbing lines the game reads
  (`data/antcolonies/raisin_bush/<kind>_<n>.json`), the berries' and raisins' item pictures. A stick longer than its
  16-texel bark tile (the two upright stems' first stick) now stretches the tile a little instead of reading past it.
- **The blocks (`block/bush/`, signed up in `registry/RaisinBushBlocks`):** `raisin_bush` (`RaisinBushBlock`: shape,
  facing, stage, bites), its 17 guards `raisin_bush_guard` (`RaisinBushGuardBlock`: their place round the root in
  their state), `raisin_bush_young` and `raisin_bush_sprout` (`RaisinBushYoungBlock`); the stages `RaisinStage`; the
  data `RaisinBushShape` (the outline as three stacked boxes, perches and climbing lines, turned by the facing a
  quarter clockwise from above for each step from north, as the block state's `y` turns the model).
- **As built (my picks):**
  - The root block draws the whole bush; the 8 blocks round it and the 9 over those and it hold invisible guards (two
    tall: the spider burrow's lesson). Every one of the 18 is a wall to routes, outlines the whole bush (one outline
    wherever it is pointed at), picks the bush when used, breaks the bush when broken; a guard gone any other way
    (water, a piston) takes the bush with it. Nothing to bump into; anything living over half a block wide walking in
    is slowed as in a sweet berry bush (0.8, no thorns); insects and the hare pass under.
  - It stands on soil (the `minecraft:dirt` tag: grass, dirt, coarse dirt and the rest); its soil dug out, it goes.
  - Its round on random ticks, each stage its days on average (leafy 2, flowers 1, green 2, ripe 2, raisins 3: about
    10 a round); in the dry season (the shared `Seasons`, today always the rains) a leafy bush does not flower and
    sprouts and young bushes do not grow.
  - **The fruit left:** 12 bites when it ripens; the berries left dry into as many raisins (**changed from the plan's
    "12 again as raisins"**: eaten berries cannot dry); the paint shows all (12 to 7 left), half (6 to 1) and, eaten
    bare, the leafy paint; at none left it is leafy again at once (the plan's "it goes back to leafy"), so its next
    flowers come about 2 days later.
  - **Picking:** an item for every 3 bites left (4 from a full bush: raisin berries 2 food, fast; raisins 3 food, 0.5
    saturation, fast), dropped where the bush was clicked, a little toward the picker; breaking it gives the same
    and 1 or 2 sticks. A young bush and a sprout break at once to nothing.
  - **Growing:** a sprout into a young bush in about 3 days, a young bush into a grown one in about 6 more when the
    grown bush's 17 other blocks give way (air, or plants that give way such as grass tufts; never water), keeping its
    shape and turn.
  - **The command:** `/antcolonies bush raisin <stage> [shape 1-3] [facing]` at the runner's feet (`execute
    positioned` for a place): `sprout`, `young`, `leafy`, `flowers`, `green`, `ripe`, `ripe_half`, `raisins`,
    `raisins_half`, `picked`; a bush already there is replaced.
- **Tests:** `RaisinBushTests` (`land`, 5): standing in its 18 blocks and breaking whole (the command, the outline
  from every block, the route walls, a guard broken, the soil dug out, a plank in the way); picking and eating; its
  round on random ticks (200 rounds, each stage's mean days within 25%, the dry season); growing only with room; a cow
  walking round it. `RaisinBushModelsTest` (unit): every block state's model by `RaisinStage.sheet` and its turn,
  every model, part and sheet there, every element one Minecraft takes, the outline, perches and climbing lines inside
  the bush's blocks at every turn. Film `tools/film/raisin_bush_look.film`: the page's own cameras.
