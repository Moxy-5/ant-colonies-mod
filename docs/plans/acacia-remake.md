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

**First:** a reference made by running Neon's own page code (every wood cube and leaf cell of 18 trees at every stage),
then the Java port of the tree's shape, checked against it cube for cube (the nest's lesson, BUGS 534: never a second
hand-made copy). Then the block that draws the wood, then the leaves, then growing, dying and the rest of the game.

**Neon's part:** fix a few things in the viewer before its dead stages, ancient stage and nest spot are ported
(floating pieces, the nest spot that exists only on paper, wood that moves when a tree gets old), and paint the looks
the game needs that the viewer does not have (termite-eaten and mud-cased dead wood, burnt bark, heart-rot marks). The
list is under "Neon's part"; none of it blocks steps 1 to 4.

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
  (`TreeLife`: young from 0.06, grown 1.0, ancient about 1.25). **Growth is continuous:** the grown skeleton drawn only
  up to a path distance `maxReach * age^1.35` and its radii thinned by `lerp(0.24, 1, g^0.72)`; nothing moves or
  shrinks (the game's rule since 2026-10-18, "wood never moves"), except at **ancient**, where points more than 2 blocks
  out move out x1.08 and up to 0.9 (a jump). The seedling is fixed hand-made geometry. Snag, shed and fallen are drawn
  from the grown tree (fallen by its own code, 1093-1121: a jagged hollow stump, the log lying along `fallAz`).
- **Sizes** (grown): umbrella 18.2 to 22.0 tall, crown radius 18.8 to 22.6; camel 18.4 to 22.8 tall (leaf tops to
  about 25), crown radius 14.2 to 19.4. Wood 12,000 to 14,800 faces a grown tree (15,700 to 22,700 ancient); 5,600 to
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
- **Tests:** `trees` (`TreeTests`, `TreeGrowthTests`), `termitefood`, `mound`, `colony`, `raids`, `soldiers`, `land`
  (`EagleNestTests`); unit tests `TreeShapeTest` (no floating, same seed same tree, only adds wood, dead wood never
  jumps, sizes), `TreeFallTest`, `TreeHollowTest`, `TreeLifeTest`, `EagleNestSiteTest`.

## My picks (to settle in the steps; the user can say no)

1. **The page's code is the shape, ported exactly** (as the nest, BUGS 534). Anything that must differ is changed in
   the viewer by Neon first, then ported; the only changes made in the port are the game's own fitting: the leaves set
   on the block grid (half a block, the page's own mismatch), and wood or leaves the game's rules refuse (floating)
   only until Neon's fix lands.
2. **One "sculpted wood" block per tree kind and life (living, ancient, dead, burnt)**, drawn like the doum palm's pieces
   (`client/DoumModel`: the drawing goes into the chunk's picture once, no cost per frame), each cell keeping its recipe
   in a small block entity: which cubes of each grid it holds, their tiles, and a one-cube border of its neighbours so
   faces between cells are culled. A cell entirely wood (all its cubes) is a plain block with no block entity, drawn at
   the same small-cube scale so the bark never changes size. Its collision shape is its cubes (you, animals and insects
   stand on the real branch). Step 3 measures this (block entities per chunk, save size, chunk drawing time, frames per
   second over a grove) against working each cell out from the tree book instead, and keeps the better.
3. **Gameplay reads "wood" by tag and by how full a cell is,** not by block class: the systems that ask for a
   RotatedPillarBlock (the eagle's fork, `lookForLog`) and the termites' calls by block class get a neutral question
   ("is this tree wood, how full") so a sculpted cell counts.
4. **Termite food and heart rot** use the cells that are mostly wood (the camel's real core; the umbrella's full or
   nearly full trunk cells): dead sculpted wood is eaten as dead logs are today (`eaten` 0 to 3, mud crust, galleries),
   a thin dead twig cell as a dead branch (8 pieces). The umbrella has no core in the page, but its trunk is about 3 to
   4 blocks across, so its inside is whole cells anyway.
5. **Wisps and fringes as plain blocks** (wisps: crossed planes in four model files turned 0, 22.5, 45, 67.5 degrees,
   picked at random by the blockstate, times the four quarter turns: 16 turns, no code); camel leaves as slab-leaves
   (bottom, top or both halves); thorns and pods drawn by the wood cell's model with the cell's recipe; a cell holding
   thorny twigs pricks as `thorny_twig` does.
6. **The fall** draws the falling tree as one entity from the shed tree's recipe (the same mesh code) instead of 2,500
   BlockDisplays, which cannot draw a block whose look is in its block entity.
7. **Drops:** a sculpted cell at least a third wood drops a log of its kind, less drops sticks; planks as today.
8. **Old worlds:** the old blocks stay registered (planks, recipes, termite food), so a world with old trees still
   loads; old trees keep their old shape until they die. New land gets the new trees (test worlds are throwaway).

**For the user to know (no question unless you object):** Neon's trees, as approved in its viewer, are smaller than the
size picked on 2026-10-18 ("Huge": trunks 4 to 5 across, crowns 40 to 50, tops 25 to 30): umbrella trunks about 3 to 4
across and tops 18 to 22, camel trunks about 4 to 4.5 across and tops 19 to 25. The plan follows Neon's approved sizes.

## Neon's part (also in `docs/HANDOFF.md`)

To fix in the viewer (then Claude ports the change; the reference shows exactly what moved):
1. **Nothing floating:** the shed stage's 1 to 5 wood pieces at y 11 to 20, the fallen tree's lump at y about 5, camel
   C's leaf cloud with no wood under it, twigs joined to their branch only along an edge.
2. **The nest spot as code, not only numbers:** the goblet (no central shoot, keeping its random draws so the rest of
   the tree does not change; cradle shoulders; wood and leaves cleared round it) made by the page itself, camel C's
   anchor on a real fork, room for the game's nest (it reaches 1.7 blocks from its middle on the old nest, more than the
   1.48 clearing) and an open side under the crown the eagle can fly in by (the game's `NestLane` rule: level, the
   eagle's width, 5 blocks of open sky past its mouth).
3. **An old tree grows without moving its wood:** ancient thickens and lengthens its tips but does not push existing
   wood out and up (the x1.08 spread and the 0.9 rise jump the whole crown, which the game cannot grow into).
4. **The heart-rot knot** the handoff names, if wanted (the game has its own heart rot: brackets, wound, hollow).

Looks the game needs that the viewer does not have (16 x 16 textures in the same style; the game already has the old
trees' versions to compare):
5. **Dead wood eaten by termites,** `eaten` 1 to 3 (cut away, galleries showing), and **termite mud** cased over the new
   dead bark (the remade fallen branches' `mud_crust` / `mud_dry` may serve).
6. **Burnt:** charred bark for both kinds and the dead wood, scorched leaves for both (the game chars wood and scorches
   leaves after fire and lightning).
7. **Heart rot on the new bark:** the spores mark and the wound (`RotMarks`), checked that the bracket fungus sits well
   on the sculpted trunk.
8. **Inventory looks** for any new block that drops as itself (sculpted wood, slab-leaves, wisps).
9. **Keep committing the viewer** to `references/workshop/acacias/` when it changes (its own folder is not in git).

## Steps

Each step builds with `./gradlew build`, runs the game tests it touches, and is filmed against Neon's viewer where it
changes a look. A full run after steps 3 and 6 and at the end (every three steps).

### Step 1: the reference
`tools/acacia_reference/dump.js` runs the page's code for umbrella and camel, forms A to C, seeds 1 to 3, at the nine
stages and at in-between ages (0.10, 0.35, 0.65, 0.90, 1.10), and writes every wood cube (grid, place, tile), leaf
cell (kind, tone, rim, fringe), wisp, thorn and pod, and the skeleton's numbers, to
`savanna/src/test/resources/acacia_reference/*.json.gz`. Its own check: the counts above (faces, cubes, leaf cells).
**Done when** the dump is in and its counts match the page's own numbers.

### Step 2: the shape in Java (no blocks yet)
A new package `tree/acacia/`: `AcaciaSkeleton` (the page's `generateSkeleton`), `AcaciaStamp` (`stampTree`,
`makeVoxelGrid`, the leaves, the extras), `JsMath` (V8's `hypot`; `StrictMath` for the rest), giving an `AcaciaTree`
(the grids, leaf cells, wisps, thorns, pods, the anchor). Unit test `AcaciaPortTest`: every reference tree matches cube
for cube, cell for cell; the shape worked out in under 20 ms (the game's background budget), measured.
**Done when** all 18 trees at all stages and in-between ages match exactly.

### Step 3: the sculpted wood block (the measuring step first)
A grown umbrella A and camel B put in a test world with each way of keeping a cell's cubes (block entity recipes; the
tree book), measured on 30 trees: block entities a chunk, save size, chunk drawing time, frames per second. Then the
kept way: the blocks (`umbrella_thorn_sculpted_wood`, `camel_thorn_sculpted_wood`, their ancient, dead and burnt
lives), the model (`client/AcaciaWoodModel`, sharing the doum's way of putting quads in the chunk's picture), faces
culled between cells, collision shapes from the cubes (cached by the cell's cube pattern), light, drops, tags
(`tree_wood`, `#minecraft:logs` where whole, `mineable/axe`). Film: the bare wood of each form beside the viewer.
**Done when** the film matches the viewer and the numbers are within the budget (at most a few hundred block entities a
chunk; a grove of 30 grown trees at the user's usual frame rate, to be measured on this PC).

### Step 4: leaves, wisps, thorns, pods
Leaves with a `tone` state (top, mid, shade; scorched kept), the umbrella's fringe half-plates, the camel's slab-leaves,
wisps, thorns and pods drawn by the wood cells, the thorny twig's prick. Leaves set on the block grid. Film: each grown
form beside the viewer, near and from 30 blocks; the crown's shade and light under it.
**Done when** the films match and the `trees` tests pass on a grown tree put by hand.

### Step 5: growing in the game
`TreeShapes` builds the new acacias from `AcaciaTree` (each cell to a `TreePart`, so `TreePlacer`, the cache, the
background work and the daily `grow` stay as they are; a cell whose cubes change keeps its block and updates its
recipe). The seedling block draws the page's seedling. `TreeShapeTest` holds (same seed same tree, only adds wood, no
floating, the new sizes). The eagle: `EagleNests.site` on Neon's nest spot (or today's fork rule if the spot has not
come), `NestLane` checked on every form, `EagleNestSiteTest` per form; lion dens by the new trunk radius. Films: a tree
grown from sapling to ancient in a day-by-day film (no wood jumping), the eagle landing on its nest in each form.
**Done when** `trees` and `land` pass and a tree grows smoothly in the film.

### Step 6: death, termites, heart rot, fire
Snag, shed (limbs one at a time, as today) and fallen from the page's dead stages (after Neon's fixes), the falling
tree as one entity, the stump and hollow log with galleries and frass; dead sculpted wood as termite food (in
`macrotermes.json`, `termite_wood`, the gallery calls asking "tree wood, how full" instead of block class), mud cased on
it, eaten looks; heart rot (brackets on the sculpted trunk, the wound, the hollow, crumbling into pulp); fire and
lightning (charred and scorched lives); branch shedding under the new crown. Matabele: `RaidGround` and `woodOver`
by tag (unchanged) checked on the new trees.
**Done when** `trees`, `termitefood`, `mound`, `raids`, `soldiers` pass, and a film shows a tree die, shed, fall and be
eaten.

### Step 7: new land, balance, the full check
New land puts the new trees (`GiantTreeStructure`, the young trees, `NewLandMounds`' dead tree by each mound); balance
measured and written up: tree spacing against the trees' smaller size, shade, the termites' dead-wood food per area
(a fallen giant's log is shorter than today's: count its pieces against the colonies' needs), raid feeding spots, eagle
trees with a nest per form, lion dens. A soak (`tools/soak.sh`, 2 days) and a full run; the old shape makers
(`UmbrellaShape`, `AcaciaShape`) removed once nothing uses them. Notes: `docs/DESIGN.md` (the acacias' section),
`docs/LIVING-THINGS.md`, `docs/HISTORY.md`.
**Done when** the full run passes (bar listed flakes), the soak holds, and the user has walked the new savanna.

## Risks and unknowns

- **Cost on screen:** about 12,000 to 15,000 wood faces, 5,000 to 7,000 leaf quads and 1,000 thorn quads a tree; with
  one tree per 4 x 4 chunks, about 30 trees in view: around 600,000 faces in the chunks' pictures. Probably fine, not
  yet measured (step 3).
- **Block entities:** a grown umbrella has about 600 to 1,000 cells holding wood; most are part-filled. Step 3 decides
  between keeping their recipes and working them out from the tree book.
- **Exactness:** the page's maths ported to Java matched in every case measured, but one radius sits exactly on a limit;
  the reference catches any drift.
- **The growing rule:** the page's growth keeps wood still except at ancient (Neon's fix 3); a cell changing its cubes
  every day means a block entity update a day per cell that changes (small).
- **Termite balance:** the new fallen log is a hollow tube about 7.5 to 15 blocks long (`max(7.5, 1.15 * forkY)`) and
  as thick as the fork; how its food compares with today's fallen giant is not yet counted (step 7).
