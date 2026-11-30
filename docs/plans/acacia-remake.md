# The acacias remade: Neon's umbrella thorn and camel thorn in the game (plan, 2026-11-30)

The user, 2026-11-30: "lets just focus on the trees what first and lets write out the plan and is there anything neon
needs to do?" (the rock python waits). Neon's approved remake: `docs/handoff/savanna_acacias.md`; the look was approved
by the user in Neon's viewer on 2026-11-30.

## In short

Neon's new acacias are grown by code in its viewer page: a skeleton (trunk, boughs, twigs) drawn as wood made of small
cubes (a third of a block for the umbrella thorn; half, third and fifth of a block for the camel thorn, around a real
one-block core), a crown of leaf cells, wisps, thorns and pods; one tree grows continuously from sapling to grown (the
young tree is the lower part of the grown one), then ancient, then dead (snag, shedding, fallen). The game must draw
that wood (a new "sculpted wood" block), grow it day by day the way trees grow today, and keep everything that lives on
trees working: termites eating dead wood, heart rot, branch shedding, the fall, fire, the eagle's nest, lion dens.

**First:** a reference made by running Neon's own page code (every wood cube and leaf cell of 18 trees at every stage
and every game day), then the Java port of the tree's shape, checked against it cube for cube (the nest's lesson, BUGS
534: never a second hand-made copy). Then the block that draws the wood, the leaves, growing, the insects' footing,
dying, termites and heart rot, new land. Ten steps.

**Neon's part:** fix a few things in the viewer before growing, the dead stages and the nest spot are ported
(wood lost and moved from day to day, floating pieces, the nest spot that exists only on paper), and paint the looks
the game needs that the viewer does not have (termite-eaten and mud-cased dead wood, burnt bark, heart-rot marks). The
list is under "Neon's part". The biggest: as Neon's page grows a tree day by day it loses and moves wood (the game's
rule since 2026-10-18 is that wood never moves); that must be fixed in the page before step 6 (growing).

## The goal: good and clean when done (the user, 2026-11-30)

The user: "I dont care how we get there I care about when its done and all that work is done its actually good and
clean but I would imagine spawning them in would have heavy load on the game". So the trees are done only when they
are as light as today's, measured, not guessed (my picks for the limits):
- **New land:** made no slower with the new trees than with today's (the server's time to make chunks, flying through
  new land in spectator at full speed, the same seed and route both ways); a tree's shape worked out in the background
  in at most about 18 ms (today's worst), once per tree (cached), never on the main game thread.
- **On screen:** frames per second over a grove of 30 grown trees within about 10% of today's trees on this PC; no
  stutter when chunks with trees come into view.
- **Saved and sent:** a chunk holding a tree at most about twice today's size on disk and over the network.
- **Daily life:** a tree growing, shedding or dying changes only the cells that changed (as today), with no stutter.

The ways to get there, used as the measurements say: each tree worked out once and kept; whole wood cells as plain
blocks with no data box; faces between cells hidden and flat faces merged into bigger ones; part-filled cells worked
out from the tree book instead of kept in data boxes; the finest twigs drawn as flat strips. Measured in step 4 against
the old trees, and again over the whole savanna in step 10.

## Sources (kept in the project 2026-11-30)

- Neon's final page `references/workshop/acacias/savanna_complete_final_viewer.html` (byte for byte the one in Neon's own
  folder, which is not in git), its earlier acacia viewers v1 to v4, and Neon's check scripts (`check_final.js`,
  `inject_and_verify_final.js`, `validate_exports.js`).
- `tools/acacia_reference/`: a Node loader (`harness.js`) that runs the page's tree code (lines 133-958, 1019-1330)
  outside the browser, and the first measuring scripts; `MathCheck.java` compares Java's maths with the page's.
- Neon's textures (in `assets/antcolonies/textures/block/`, listed in the handoff) and its headline snapshot
  `savanna/src/test/resources/acacia_shapes_viewer.json.gz` (18 trees' skeleton numbers only; made by
  `tools/acacia_art_export.js`, whose skeleton matches the page's exactly).

## What the page does (read 2026-11-30; line numbers are the page's)

- **Skeleton** (`generateSkeleton`, 371-674): one random stream `mulberry32((umbrella ? 7193 : 19421) + seed * 9973 +
  form * 31)` (form A 101, B 409, C 827), in blocks from the trunk's foot: trunk points with radius and path distance,
  roots, branches of levels 1 to 4 (level 1 Bezier boughs, 2 to 4 by `growSubCrown`), leaf pads, thorns, pods, and last
  `fallAz` (the way it falls). Draw order matters: some draws happen only in some cases, so the port keeps every draw in
  order, and JavaScript's left-to-right order inside array and object literals.
- **Stamping** (`stampTree`, 1038-1286; `makeVoxelGrid`, 755): spheres along each branch (a 6-connected line when thin)
  fill cubes of a grid; **the first branch to fill a cube picks its tile** (trunk, roots, then branches in list order).
  A cube is filled when its *corner* is inside the sphere (wood sits half a cube off the skeleton). Umbrella: one grid of
  1/3-block cubes, 4 twisted flutes on the trunk. Camel: four grids (a 1-block core, 64 to 104 blocks, y 0 to 11; 1/2
  for the trunk's flutes, roots and boughs; 1/3 for level 2; 1/5 for levels 3 and 4).
- **Tiles:** living bark `live_0` / `live_2` by 3D noise; twig bark on levels 3 and 4; ancient adds `ancient_grey`;
  dead wood silver or peel; fallen adds rotten and frass. Noise seeds use the tree's seed only (not its form).
- **Leaves:** pads stamped into leaf cells (1 block for the umbrella; 1 x 0.5 x 1 slabs for the camel), three tones by
  noise and exposure (top, mid, shade), the umbrella's rim half-plates (fringe), wisps (two crossed planes at a hashed
  turn) hanging under 24% (umbrella) or 19% (camel) of the outer crown's bottom cells, thorns (140 to 256 a tree), pods
  (camel, mature and older, 22 to 31).
- **Stages** (`STAGE_CFG`, 1043): ages 0.04, 0.24, 0.50, 0.78, 1.00, 1.25, the same scale as the game's tree ages
  (`TreeLife`: young from 0.06, grown 1.0, ancient about 1.25). **Growth is continuous in idea:** the grown skeleton
  drawn only up to a path distance `maxReach * age^1.35` and its radii thinned by `lerp(0.24, 1, g^0.72)`. **But stepped
  one game day at a time (the review, 27 days from 0.06 to 1.0) wood is lost on 16 to 25 of the days, 374 to 1,128 cubes
  a tree (up to about 100 in a day)**, against the game's rule since 2026-10-18 ("wood never moves": wood only lengthens
  and thickens, self-pruned twigs fall): the roots stretch outward (`rootF`, 1162-1164), the sapling's tip twigs ride up
  the trunk and vanish (1168-1177), and likely thin branches switching from lines to spheres (789) and the camel trunk
  moving from the 1/2 grid to the core at radius 0.65 (1150-1151). **Ancient** switches on all at once by stage name
  (1067, 1180, 1209; points more than 2 blocks out move out x1.08 and up 0.9), where the game takes 100 days from
  grown to ancient. The dead stages use `old` 0.2 and 0.3 (1050-1052), which pushes wood out and up (`slicePoly`
  1023-1027: a snag has 1,128 to 1,471 cubes the grown tree has not), and are drawn from the grown tree, so an ancient
  tree that dies would shrink. The seedling is fixed hand-made geometry. Fallen has its own code (1093-1121: a jagged
  hollow stump, the log lying along `fallAz`, always hollow).
- **Sizes** (grown): umbrella 18.2 to 22.0 tall, crown radius 18.8 to 22.6, trunk 3.2 to 3.9 across at the flared foot
  but 2.3 to 2.9 above it (379-389, 1144-1147); camel 18.4 to 22.8 tall (leaf tops to about 25), crown radius 14.2 to
  19.4. 157 to 555 leaf cells a tree (6 to 11% of the crown) share a block cell with wood. The page's code takes 31 to 54
  ms a grown or ancient tree in warm Node (meshes included); the game's shapes take 4.9 ms on average, 18 at most. Wood 12,000 to 14,800 faces a grown tree (15,700 to 22,700 ancient); 5,600 to
  7,100 wood cubes (umbrella); 2,500 to 4,900 leaf cells.
- **Maths:** Java's `StrictMath` matches the page's `sin`, `cos`, `exp`, `atan2`, `tan`, `sqrt` bit for bit; `hypot`
  needs V8's own sum (ported, 400,000 of 400,000 matched); `pow` differs by one last digit in 9% of calls but changed 0
  of 779,269 cells over 18 trees x 9 stages. One knife edge: a sprig radius 0.24 at grid 3 is exactly the 0.72
  line-or-spheres limit, so every `lerp` and `pow` is ported exactly as written.
- **Faults found in the page** (for Neon, below): the shed stage leaves 1 to 5 pieces of wood floating at y 11 to 20;
  the fallen tree leaves a floating lump at y about 5 (17 of 18 trees); camel C has a leaf cloud with no wood under it
  (260 to 340 cells, and over a young tree); some thin twigs touch their branch only along an edge (3 to 62 cubes truly
  apart); the nest's "goblet" (no central shoot, cradle shoulders, clearings) exists only as numbers in the export, no
  code makes it, the central shoot runs straight up through the nest's anchor, and camel C's anchor matches no fork;
  the handoff's "heart-rot knot" on ancient trees is not in the code; leaf cells are centred on whole numbers while
  wood starts at them (half a block apart).

## What the game has today and keeps (read 2026-11-30)

- **Shape and placing:** `TreeShapes.build` picks `UmbrellaShape` or `AcaciaShape` and returns `TreeVoxels` (a map of
  `TreePart`s: BARK, INNER, LIMB, THIN, LEAVES, THORNS, PODS, the dead parts, ROTTEN, FRASS, MUD...); `TreePlacer.placed`
  turns them into blocks; every chunk a tree crosses works out the same shape (`TreeRandom` is the same mulberry32);
  shapes cached (LRU 256) and worked out in the background (`placedSoon`, 4.9 ms on average, 18 ms at most).
- **Growing:** once a day a loaded tree's age goes up; `TreePlacer.grow(from, to)` changes only the blocks that differ;
  wood termites have started eating is never taken away. Dead stages change in 8 small steps (`TreeLife.STEPS`, the
  leaves withering, snag to mud to shed, one limb at a time).
- **Death:** snag (day 1), shed (limbs break off one by one, hitting what is under), fallen (11 to 21 days, waits for a
  storm, topples toward its heavier side as up to 2,500 BlockDisplays, crushes, leaves a stump and a hollow log with
  galleries and frass; logs crumble away 90 to 150 days later).
- **Blocks today:** `*_log`, `*_wood`, `*_branch` (tapering PipeBlock), `*_leaves` and `*_dead_leaves` (scorched),
  `*_seedling`, `thorny_twig`, `camel_thorn_pods`, the bleached, charred and rotten dead wood (`eaten` 0 to 3),
  `frass`, `bracket_fungus`, `pulp_heap`, the rot marks (`RotMarks`), `fallen_branch`, `mud_crust`; tags `tree_wood`,
  `tree_leaves`, `termite_wood`.
- **Read by:** termites (`macrotermes.json` food by block id, dead wood only; `DeadWorks`, `DeadWoodCall` by block
  class; `MudCrustBlock`; `Forest.termitesUnder`), the Matabele (`RaidGround.groundCell`,
  `MatabeleBiteOutGoal.woodOver`, by `tree_wood`), heart rot (`HeartRot`: brackets, wound, hollow, crumbling into
  pulp), branch shedding, fire (`TreeFire`, `Forest.inFire`, lightning), the forest book (`Forest`: cut through at the
  foot, `lookForLog` by RotatedPillarBlock), the eagle (`EagleNests.site` follows full wood, RotatedPillarBlock; perches
  by tags), lion dens (`LionPrides`, the trunk radius), worldgen (`big_savanna_trees` one per 4 x 4 chunks,
  `NewLandMounds`' dead tree by every mound).
- **The insects' legs** (framework `LevelCellMap`: a cell is open only with no collision, line 52; a foothold only with a
  full face, line 70): a part-filled cell is a wall with no foothold. On the new umbrella only 1 to 2 of 7 to 9 trunk
  cells a layer are full, and 1 to 2 of a fallen log's 200 to 232 cells, so without a new socket termites could no
  longer climb a standing dead tree (`DESIGN.md`) or walk along a log. Mud plates (`MudCrustBlock`), bracket fungus
  (`BracketFungusBlock`) and the eagle's spot (`EagleMind.spot`) sit at a cell's edge or middle, which may be air.
- **Placing reads block states only:** `Placed` is an array of block states; `TreePlacer.grow` skips a cell whose state
  is unchanged (1047), `blend`/`byLimb` compare states (639-643), the fill-down copies a state down up to 8 blocks
  (921-928, 1069-1077); a cell whose cubes change would never get its new recipe.
- **Hollows:** `TreeShapes.hollowOut` needs at least 9 trunk cells and a radius of 1.9 (87-99): the new umbrella trunk
  is too thin above its foot, so it would never be hollowed by termites or heart rot.
- **Termite food today:** by block id (`macrotermes.json`, a dead trunk block 32 pieces, the user's call); the dead-wood
  call counts blocks (20 noticed, 100 "big"). Fallen logs, measured: umbrella 200 to 232 cells, 73 to 90 blocks of wood;
  camel 248 to 299 cells, 130 to 186 blocks of wood.
- **Tests:** `trees` (`TreeTests`, `TreeGrowthTests`), `termitefood`, `mound`, `colony`, `raids`, `soldiers`, `land`
  (`EagleNestTests`); unit tests `TreeShapeTest` (no floating, same seed same tree, only adds wood, dead wood never
  jumps, sizes), `TreeFallTest`, `TreeHollowTest`, `TreeLifeTest`, `EagleNestSiteTest`.

## My picks (revised after the review, 2026-11-30; the user can say no)

1. **The page's code is the shape, ported exactly** (as the nest, BUGS 534). Anything that must differ is changed in
   the viewer by Neon first, then ported; the only changes made in the port are the game's own fitting: the leaves set
   on the block grid (half a block, the page's own mismatch), and hollows (carved in cubes by the game's own rules:
   termites and heart rot, so a fallen log is hollow only when they made it so, as today).
2. **The game's tree seed to the page's seed number:** `seedNum = 1 + floorMod(seed, 100_000)` (keeps `seedNum * 9973`
   and the `| 0` noise seeds exact in both), settled in step 2.
3. **One "sculpted wood" block per kind and life (living, dead, burnt);** ancient's grey bark is a tile in the recipe,
   not a block. Each part-filled cell keeps its recipe in a block entity (its cubes per grid, their tiles, its thorns
   and pods, and its leaf box when leaves share the cell: one model draws wood solid and leaves cut out). A cell all
   wood is a plain block, drawn at the same small-cube scale. Faces between cells are hidden by reading the real
   neighbours when the chunk section is drawn (no stored border, which would go stale); to confirm that NeoForge's
   `getModelData(level, pos, ...)` reaches the neighbours' block entities. Collision from the cubes, kept per cell
   (`dynamicShape`); light and occlusion fixed (`noOcclusion`, sky light passes) so the light thread never reads a
   block entity. This is all new code: the doum keeps a few numbers and fixed shapes, not cubes. Built this way only;
   another way only if step 4's numbers are over budget.
4. **`Placed` carries a recipe per cell,** and `grow`, `blend`, `place` and the fill-down use it, so a cell whose cubes
   change is updated without a new block.
5. **Insects walk the new wood through a neutral framework socket:** a block reports its footholds face by face (as the
   framework's climbing shape does), so the legs plan over part-filled cells; termite mud and bracket fungus are drawn
   on the cell (in its recipe) instead of as blocks at its edge; the eagle stands on the cubes' top.
6. **Termite food by wood volume:** a dead cell gives 32 pieces times its wood (in blocks), through a neutral food
   socket; the dead-wood call counts wood volume, not blocks (numbers settled in step 1 from the measured logs).
7. **Leaf tone worked out when the chunk is drawn** from the neighbouring cells (as the page does, 1246-1248), not
   stored; scorched kept as today. Wisps as plain blocks (crossed planes in four model files turned 0, 22.5, 45, 67.5
   degrees, picked at random by the blockstate with the four quarter turns: 16 turns, no code); camel leaves as
   slab-leaves; a cell holding thorny twigs pricks as `thorny_twig` does.
8. **The fall** drawn as one entity from the shed tree's recipe instead of 2,500 BlockDisplays (they cannot draw a
   block whose look is in its block entity).
9. **Drops:** a cell at least a third wood drops a log of its kind, less drops sticks; planks as today.
10. **New worlds only:** the old shape makers (`UmbrellaShape`, `AcaciaShape`) go once the new trees work (`Forest`
    works shapes out every day, so keeping old trees would keep them forever; test worlds are throwaway). Old blocks
    stay registered so recipes and saves load.
11. **One judge of the nest spot:** the port's nest spot (from Neon's goblet code), checked by `NestLane`.

**For the user to know (no question unless you object):** Neon's trees, as approved in its viewer, are smaller than the
size picked on 2026-10-18 ("Huge": trunks 4 to 5 across, crowns 40 to 50, tops 25 to 30): umbrella trunks about 3 to 4
across at the foot (2.3 to 2.9 above), tops 18 to 22; camel trunks about 4 to 4.5 across, tops 19 to 25. The plan
follows Neon's approved sizes.

## Neon's part (also in `docs/HANDOFF.md`)

To fix in the viewer (then Claude ports the change; the reference shows exactly what moved). **Fix 3 blocks step 6
(growing); the rest blocks only the step that uses it:**
1. **Nothing floating:** the shed stage's 1 to 5 wood pieces at y 11 to 20, the fallen tree's lump at y about 5 (17 of
   18 trees), camel C's leaf cloud with no wood under it (260 to 340 cells, over young trees too), twigs joined to
   their branch only along an edge.
2. **The goblet as code, not only numbers:** no central shoot (keeping its random draws so `fallAz` and the rest do not
   change), cradle shoulders, wood and leaves cleared round it, camel C's anchor on a real fork, room for the game's nest
   (up to 1.7 blocks from its middle on the old nest, more than the 1.48 clearing). Claude checks the eagle's way in
   (`NestLane`) over many seeds in Java and reports any form that has none.
3. **Wood is never lost or moved from one day to the next** (the game grows a tree one day at a time): the roots must not
   stretch out, the sapling's tip twigs must not ride up and vanish (self-pruned twigs may drop, they become fallen
   branches), thin branches must not switch drawing, the camel trunk must not jump from the 1/2 grid to the core; `old`
   must run smoothly from 0 (grown) to 1 (ancient) over the game's 100 days, thickening and lengthening only (no x1.08
   spread or 0.9 rise); the dead stages must be drawn from the age the tree died at without pushing wood out or up
   (today `old` 0.2 and 0.3). Claude's step 1 check measures it day by day for every tree.
4. **The heart-rot knot,** if wanted (the game has its own heart rot).

Looks to paint (16 x 16 textures in the same style; the game has the old trees' versions to compare):
5. **Dead wood eaten by termites,** `eaten` 1 to 3, and **termite mud** on the new dead bark (the remade fallen
   branches' `mud_crust` / `mud_dry` may serve). Where mud and fungus sit and the hollows' shapes are Claude's.
6. **Burnt:** charred bark for both kinds and their dead wood, scorched leaves for both.
7. **Heart rot on the new bark:** the spores mark and the wound (`RotMarks`).
8. **Inventory looks** for new blocks that drop as themselves (sculpted wood, slab-leaves, wisps).
9. **Keep committing the viewer** to `references/workshop/acacias/` when it changes (its own folder is not in git).

## Steps (revised after the review: ten smaller steps)

Each step builds with `./gradlew build`, runs the game tests it touches, and is filmed against Neon's viewer where it
changes a look. A full run after steps 3, 6 and 9 and at the end.

### Step 1: the reference and its checks
`tools/acacia_reference/dump.js` runs the page's code for umbrella and camel, forms A to C, seeds 1 to 3, at the nine
stages and at every game day from 0.06 to 1.25, and writes every wood cube (grid, place, tile), leaf cell (tone, rim,
fringe), wisp, thorn and pod, and the skeleton's numbers, to `savanna/src/test/resources/acacia_reference/*.json.gz`.
Its checks, written up for Neon: cubes lost from one day to the next (fix 3), floating wood and leaves (fix 1), the
nest anchor (fix 2), each dead cell's wood volume (the food numbers, pick 6).
**Done when** the dump is in, its counts match the page's own, and the list of faults is in Neon's hands.

### Step 2: the shape in Java (no blocks yet)
A new package `tree/acacia/`: `AcaciaSkeleton` (`generateSkeleton`), `AcaciaStamp` (`stampTree`, `makeVoxelGrid`, the
leaves, the extras), `JsMath` (V8's `hypot`; `StrictMath` for the rest), giving an `AcaciaTree` (grids, leaf cells,
wisps, thorns, pods, the nest spot). `AcaciaPortTest`: every reference tree matches cube for cube, cell for cell. A
sweep of a few hundred seeds a form: floating wood, leaf clouds, nest sites with a way in (`NestLane`). Speed measured
without the page's meshes against the game's 18 ms; the cache and background work kept.
**Done when** all reference trees match exactly and the sweep's faults are listed.

### Step 3: the sculpted wood block and its drawing
The blocks (living, dead, burnt per kind), the block entity recipe, `client/AcaciaWoodModel` (wood solid, the shared
leaf box cut out, faces hidden against the real neighbours, ancient grey as a tile), drops, tags (`tree_wood`,
`#minecraft:logs` where whole, `mineable/axe`). A grown tree put by a test command. Film: bare wood of each form
beside the viewer.
**Done when** the film matches the viewer.

### Step 4: collision, light, the measuring
Collision from the cubes (kept per cell), light fixed, then measured against today's trees ("The goal" above): new
land made while flying through it, a grove of 30 grown trees (frames per second, chunk drawing time), block entities a
chunk, save and network size.
**Done when** every number meets the goal (or the next way to lighten it is built and measured again).

### Step 5: leaves, wisps, thorns, pods
Leaf tone at draw time, the umbrella's fringe, the camel's slab-leaves, wisps, thorns and pods, the thorny prick.
Film: each grown form beside the viewer, near and from 30 blocks.
**Done when** the films match.

### Step 6: growing in the game (needs Neon's fix 3)
`Placed` with a recipe per cell; `TreeShapes` builds the new acacias; `grow`, `blend`, `place`, the fill-down use the
recipes; the seedling; `TreeShapeTest` holds (same seed same tree, only adds wood, no floating, new sizes). The
eagle's nest on the port's spot, `EagleNestSiteTest` per form; lion dens by the new trunk.
**Done when** `trees` and `land` pass and a day-by-day film shows no wood jumping.

### Step 7: the insects on the new wood
The framework's foothold socket (species-neutral), the legs planning over part-filled cells, mud and fungus drawn on
the cell, the eagle's spot on the cubes' top.
**Done when** a termite climbs a standing dead acacia and walks a fallen log in a test, and the `legs` tests pass.

### Step 8: death and the fall
Snag, shed (one limb at a time) and fallen from the page's dead stages (after Neon's fixes 1 and 3), drawn from the age
the tree died at; the falling tree as one entity; the stump and log (hollow only by termites or rot).
**Done when** `trees` passes and a film shows a tree die, shed and fall.

### Step 9: termites and heart rot
Termite food by wood volume through the neutral socket, the dead-wood call counting volume, galleries, eaten looks,
the termite hollow and the heart-rot hollow carved in cubes, brackets and the wound on the cell, crumbling into pulp.
Fire and lightning (burnt lives, scorched leaves). Matabele `RaidGround` and `woodOver` checked on the new trees.
**Done when** `termitefood`, `mound`, `raids`, `soldiers` pass and a film shows a fallen log eaten.

### Step 10: new land, balance, the full check
New land puts the new trees (`GiantTreeStructure`, the young trees, `NewLandMounds`); the goal's numbers measured
again over the whole savanna; balance written up (spacing
against the smaller trees, shade, termite food per area against today's, raid feeding spots, eagle trees per form, lion
dens); a 2-day soak and a full run; the old shape makers removed. Notes: `docs/DESIGN.md`, `docs/LIVING-THINGS.md`,
`docs/HISTORY.md`.
**Done when** the full run passes (bar listed flakes), the soak holds, and the user has walked the new savanna.

## Risks and unknowns

- **Cost on screen:** about 12,000 to 15,000 wood faces, 5,000 to 7,000 leaf quads and 1,000 thorn quads a tree; with
  one tree per 4 x 4 chunks, about 30 trees in view: around 600,000 faces in the chunks' pictures. Probably fine, not
  yet measured (step 3).
- **Block entities:** a grown umbrella has about 600 to 1,000 cells holding wood; most are part-filled. Step 3 decides
  between keeping their recipes and working them out from the tree book.
- **Exactness:** the page's maths ported to Java matched in every case measured, but one radius sits exactly on a limit;
  the reference catches any drift.
- **Speed:** the page's code takes 31 to 54 ms a tree in Node with its meshes; the game's budget is about 18 ms at most
  and worldgen calls `placed()` directly. Step 2 measures the port without meshes.
- **Neighbours at drawing:** that a model can read its neighbours' block entities while a chunk section is drawn is to be
  confirmed in step 3.
- **The growing rule:** the page loses and moves wood day to day (Neon's fix 3, the biggest); a cell changing its cubes
  means a block entity update a day per cell that changes (small).
- **Termite balance:** the new fallen log is a hollow tube about 7.5 to 15 blocks long (`max(7.5, 1.15 * forkY)`) and
  as thick as the fork; how its food compares with today's fallen giant is not yet counted (step 7).
