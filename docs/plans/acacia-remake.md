# The acacias remade: Neon's umbrella thorn and camel thorn in the game (plan, 2026-11-30; V2 2026-12-01)

**Back on, built on Neon's V2 (the user, 2026-12-01: "Yes", after Claude's review of V2).** Paused on 2026-11-30 (the
user: "the systems that are built around the trees is alot"); Neon then remade the trees (V2: whole-block trunks, 4 px
limbs, `references/workshop/acacias/acacia_9_stages_viewer.html`), which removes most of what made them heavy for the game.
**Read "V2 (2026-12-01)" just below first: where it differs from the rest of this plan (written for the first remake),
it wins.**

## V2 (2026-12-01): what changes

Neon's V2 (handoff `docs/handoff/savanna_acacias.md` on `neon/studio`): umbrella and camel thorn, forms A and B each (C
dropped), the nine stages; the trunk, roots, stump and fallen log of whole blocks, only the limbs of 4 px cubes, leaves
hiding the sides they share. Reviewed and measured 2026-12-01 with a new check that runs the page's own code
(`node tools/acacia_reference/v2/check.js [page]`; the old `check.js` reads only the first remake's page):
- **Light:** 4,544 to 6,039 faces a grown tree in the page (5,024 to 6,295 ancient). Today's acacias, counted the same way
  from `build/tree_shapes.json`, are 20,000 to 36,000 grown and 32,000 to 43,000 ancient (their leaves draw every side).
  The page's count needs the game's leaves to hide the sides they share with another leaf (+7,000 to 10,000 faces
  otherwise), and limb blocks hiding faces against their neighbours' cubes (25 to 35% more limb faces if each sees only
  its own).
- **The insects' footing (old step 5) mostly goes:** the trunk, stump and log are whole blocks, so termites climb and walk
  them with today's legs, and mud plates, the eating stages, the dead-wood call, heart-rot marks, felling and the eagle's
  nest finder (`EagleNests.site`, it found a nest cell on all 12 trees) work on them unchanged. Left for the legs: the
  eagle perching on a limb's real top (`EagleMind.findPerch`).
- **Stored cubes only for limb blocks:** 243 to 349 a tree (the first remake 730 to 1,070), one 64-bit number of cubes
  and a bark tile each (two tiles in 0 to 28 blocks a tree). 96 grown trees hold 13,439 different limb blocks and the
  count keeps climbing, so a kit of ready-made pieces (Neon's option 1) cannot keep the look: the limb block is drawn
  from its stored cubes (Neon's option 2; pick 3 below, for limb blocks only). The new block must not count as whole
  wood for `EagleNests.fullWood` (it reads `tree_wood` and `#logs`), or the nest finder would climb the limbs.
- **The fall:** the crown is shed before the fall and the trunk is plain blocks, so the falling tree's block displays
  can show it (pick 8's single entity is not needed); only the short limb stubs are 4 px.
- **What the page still needs (Neon's card `docs/handoff/acacia_checks.md`):** (1) the shape as one function of age,
  `treeShape`, apart from the drawing; (2) growing only adding wood, every day; (3) the dead tree drawn from the age it
  died at; (4) nothing floating face to face; (5) the nest anchor where the game puts the nest; (6) models and paint;
  (7) the export's face table. Each cause in 2 and 3 was found by switching it off in a copy of the page. The page takes
  210 to 510 ms a tree; the port must come under the game's 18 ms without changing a cube (the check proves it).
- **The user's calls, before step 9 as before:** termite food, as a dead V2 tree holds a tenth (umbrella) to a sixth
  (camel) of today's dead wood (snag 118 to 130 and 162 to 175 blocks against 1,090 to 1,470 and 895 to 1,010; fallen
  84 to 98 and 106 to 119 against 610 to 930 and 420 to 510); and hollows, as the umbrella trunk is 4 to 6 blocks a
  layer above its foot where `TreeShapes.hollowOut` wants 9 and a radius of 1.9.
- **The user's answers (2026-12-01, "I just want them in game first and lets just turn off the hollowing for now"):**
  termite food waits till the user has seen the new trees in the game (till then a dead block feeds as today's does,
  per block); **hollows are off for the new acacias for now** (no termite or heart-rot hollow carved in them; the
  rest of heart rot and termite feeding as today). Neon's page fixes are in (2026-12-01, `neon/studio` `1cc18c19`, taken
  onto `claude/acacia-port`): the check passes 12 of 12 trees on fixes 1 to 5, every game day. Neon also repainted
  today's four heart-rot marks (`*_wood_spores`, `*_wood_wound`) to sit on V2's bark; kept (my pick: today's trees
  are being replaced; till then their rot patches are a little darker).

**The steps for V2** (they replace "Steps" below; the old step numbers in brackets):
1. *(old 1, done)* The first remake's reference and checks (`claude/acacia-step1`; its tools and its 5.1 MB reference
   removed 2026-12-01, kept in git on that branch; `tools/acacia_reference/MathCheck.java` stays); **for V2 done 2026-12-01**
   (`claude/acacia-v2`): `tools/acacia_reference/v2/` (`harness.js`, `check.js`), the page kept in
   `references/workshop/acacias/`, Neon's card.
2. **Neon's page fixes** (the card). Claude starts nothing that depends on the shape till `treeShape` is in, and
   re-runs the check when Neon says it passes.
3. **Done 2026-12-01 (`claude/acacia-port`):** `AcaciaTree`, `AcaciaSkeleton`, `JsMath`; 1,956 page shapes matched cube
   for cube by `AcaciaPortTest`; 4.8 ms a grown tree (8.1 at most). *(old 2)* The shape in Java: `tree/acacia/` ported from `treeShape` line for line, a dump of the page (every
   reference tree, every game day, as `dump.js` did) and a test matching it cube for cube; the speed under 18 ms.
4. **Done 2026-12-01 (`claude/acacia-blocks`):** the blocks (`registry/AcaciaBlocks`, per kind `<kind>_trunk` with its
   bark as a property, dead looks included, `_limb`, `_canopy`, `_root`, `_wisp`; the umbrella's rim, the thorns, the
   pods), the limb block drawn from its stored cubes (`tree/acacia/LimbCubes`, `block/AcaciaLimbBlockEntity`,
   `client/AcaciaLimbModel`: the page's merge, faces hidden against its neighbours' cubes, collision from its cubes, a
   leaf sharing its cell drawn with it, a buried limb drawn as the leaf only), leaves hiding shared sides and drawn
   from both sides as the page draws them (its cut-out pass has no face culling; without it the crowns looked thin),
   `tree/acacia/AcaciaPlacer`, and the test commands `/antcolonies trees acacia <umbrella|camel> <A|B> <stage> [seed]`,
   `... acacia clear`, `... acacia grove <new|old> [count]` and `... acacia weigh` (`tree/acacia/AcaciaGrove`).
   Checked: `LimbCubesTest`; `AcaciaFacesTest` (the 24 reference trees grown and ancient draw 7,000 to 9,500 faces,
   leaves both ways, a little under the page's own count of the same); `AcaciaNestSiteTest` (the nest finder finds a
   nest with a way in on all 12 trees grown and ancient); films `tools/film/acacia_v2_blocks.film` and
   `acacia_v2_vs_page.film` (the game beside the viewer from the viewer's own cameras: the same tree). **Measured**
   (`tools/film/acacia_grove.film`, 30 grown trees 64 apart, the same kinds, seeds and camera both ways, 12 chunks' draw
   distance): a frame drawn in 0.80 ms in the middle against today's 0.84 (0.86 against 0.90 and 0.88 against 0.94 in two
   runs before; the slow 1 frame in 20 swaps sides between runs, so it is this PC's noise); saved 10.7 KB a tree against
   today's 22.2, sent 6.5 KB a tree zipped against 12.8 (Neon's crowns touch 198 chunks, today's 480); 277 block
   entities a tree (today's none; at most 151 in a chunk), none drawn each frame; a tree shaped in 10 ms and placed in
   11 ms on the game's thread. Every number meets "The goal". Not measured here: stutter as chunks with trees come into
   view, and new land's speed (step 8, flying through it); the drawing card's time on its own (the frame meter times the
   game's side). Left for later steps: burnt looks (with fire, step 7: new tiles in the same blocks), items and drops.
   *(As planned:)* The blocks: the limb block (living, dead, burnt per kind; its stored cubes; drawn merged with faces
   hidden against its neighbours if affordable; collision from its cubes; a limb running through a leaf cell drawn with
   the leaf round it), the root steps, the rim plate, the wisps, leaves hiding shared sides, the bark rib as a log side;
   the new acacias as their own tree kinds, put only by a test command. Measured against today's trees: faces, frames
   over a grove of 30, block entities, save size.
5. **Built 2026-12-01 (`claude/acacia-grow`):** the new acacias are tree kinds of their own, `umbrella_thorn_v2` and
   `camel_thorn_v2` (`tree_kind/*_v2.json`: form `umbrella_v2` / `camel_v2`, shapes A and B mixed by seed as today's
   kinds mix theirs, today's seedling block, lifespans as today's, the trunk's radius measured from the new trunks:
   umbrella 1.5 to 1.9, camel 1.9 to 2.7; `TreeKind.isAcaciaV2`, `hollowsOut`). `TreePlacer.placed` makes their shapes
   from the port (`AcaciaPlacer.placed`: below 0.06 the seedling, else the page's tree of the game seed's form and
   page seed); `Placed` carries the limb blocks' cubes (`cubes`), which `place` and `grow` put into the block entities
   (a limb block whose block stays the same and whose cubes grew changes only its cubes); a cell two parts share keeps
   the first (trunk, roots, limbs, leaves, hanging; none share a trunk cell on the 12 trees); a limb block that goes is
   shed as today's twigs are (a fallen branch), and growing wood takes the place of a fallen branch or stick lying where
   it grows (found by the game test: a sapling's pruned twig fell beside its stem and left a hole in the thickening
   trunk; today's trees too). A day's growth placed in 36 ms at worst (today's young tree 29); its shape is worked out
   off the game's thread (232 ms the first, cold; 4.8 warm). The test command's living stages (and `seedling`, an age 0 to 1.25)
   go into the tree book (a seed of that page tree that lives to be grown: 4 seedlings in 5 die in the book);
   dead stages stay plain blocks. **Held for step 6:** `Forest.kill` and `fellNow` leave a new acacia standing (old age,
   fire, lightning, a storm, the kill and fell commands; a grown one cut through at the foot stands as it is, its fall
   waits); little ones still die as today's (seedlings and young, fire). **Hollows off** (the user's call): no termite
   or heart-rot hollow, so no rot, brackets or storm-snapping either (`HeartRot.canRot`). They drop sticks and fallen
   branches as today's acacias. **The eagle:** the canopy and rim are `tree_leaves` (the nest's bowl kept clear as the
   tree grows); a limb block is solid (`forceSolidOn`: the height maps stop on it, so it can be a perch top, and water
   no longer washes it away); a bare limb block is wood to the perch finder, a leafy one leaves; it stands on the
   middle of the highest box of a part-filled block (`EagleMind.spot`); the nest finder flies through what has no
   collision (the hanging thorns and wisps), as the eagle's way in does in the world. Lion dens come with new land
   (step 8). **Checked:** `AcaciaGrowthTest` (the 12 trees at every shape age the book uses, 0.06 to 1.25 by 0.01: no
   wood lost from one age to the next but what the page drops, 23 to 116 cubes a life; nothing floating at the stage
   ages; the book's kinds are the page's trees); `AcaciaNestSiteTest` on the placed shape (all 12 grown and ancient
   trees; mature: all 6 umbrellas, 2 of 6 camel thorns); game tests `NewAcaciaTests` (`trees`); the film
   `tools/film/acacia_v2_growing.film` (a seedling to ancient, 130 days).
   *(As planned:)* Growing in the game: `Placed` carrying the limb blocks' cubes; grow, blend, place and fill-down using them;
   the eagle's nest by `EagleNests.site` (per form, `EagleNestSiteTest`) and its perches on the limbs; lion dens.
   **Found in step 4 (2026-12-01, `AcaciaNestSiteTest`):** on the placed blocks the finder finds a nest with a way in on
   all 12 trees grown and ancient, but on 4 of the 6 camel thorns at mature (0.74) none: the way-in rule (`NestLane`)
   takes a limb block as a whole block in the way, and the young camel's crown sits low round its fork. New land lays a
   nest in any living giant tree whatever its age (`EagleNests.lay`), so such a tree simply gets none, as today's trees
   do when no fork fits; to look at when growing comes in (fewer eagle trees among young camel thorns, or the way-in
   rule reading a limb block's cubes). The page's own nest spot is on one of the finder's cells (Neon's
   fix 5); the finder picks the one with the nearest way out, often a block aside.
6. **Built 2026-12-01 (`claude/acacia-death`):** *(old 8)* Death and the fall from the page's dead stages (drawn from
   the age it died at); the stubs in the fall. A new acacia dies as today's trees do (`Forest.kill` and `fellNow` no longer
   skip it: old age, fire, lightning, a cut trunk, the kill and fell commands), with today's dead days
   (`TreeLife.deadStages`). `AcaciaPlacer.placed(kind, seed, age, stage, step)`: the death day (`LIVING`, steps 1 to 8)
   withers the living shape (`withering`: each leaf dries to the new `dry` tone, `AcaciaLeavesBlock.Tone.DRY` and
   `AcaciaLimbBlock.Leaf.DRY` / `DRY_RIM`, drawn with Neon's `*_leaves_scorched` and `umbrella_thorn_leaves_fringe_scorched`,
   then drops four tenths of the day later; wisps, thorns and pods go as theirs dries; the wood untouched); `SNAG` and
   `MUD` the page's snag; `SHED` the page's shedding with `shedT` = step / 8 (`TreePlacer.stepOf` keys the steps of a new
   acacia's death day and shedding, its `MUD` one shape); `FALLEN` the page's stump, log and stubs, told how they lie
   (`AcaciaPlacer.lie`: the stump within the page's `rcStump` and the root steps fixed, its ground blocks holding; the log
   and stubs in slices of a block along `fallAz`, so `TreePlacer.rest` lays them on uneven land; `AcaciaTree.fallAz` and
   `stumpReach`, set by the port's own fallen code). `Forest.place`: a dead new acacia's broken boughs (its limb blocks
   gone, joined corner to corner) each drop a fallen branch under their middle (`boughsDown`), and hit what is under them
   as today's limbs do; the stubs it breaks in the crash lie as fallen branches where they hit (`TreeFall.dropStubs`); the daily log look knows the trunk block (`Forest.isLog`). `TreeFall` draws a limb block as the
   boxes of its cubes (`AcaciaLimbBlockEntity.shapeOf`, as its collision), each a display of its bark's trunk block
   (`AcaciaPlacer.barkBlock`) scaled to the box; a whole block counts as hidden only behind whole blocks. The test
   command's dead stages (`snag`, `shed`, `fallen`) go into the tree book too and go on through their stages.
   **Measured** (`AcaciaDeathTest`, the 12 trees dead at 0.45, 0.74, 1.0 and 1.25): the snag has exactly the living tree's
   wood (0 cubes lost or gained); the 8 shedding steps only take wood away, all of it the page's dropped boughs, nothing
   floating; the shed snag keeps 81 to 186 limb blocks of stubs (1,051 to 4,036 cubes), the fallen log 20 to 132 blocks;
   half through the death day about a sixth of the leaves are green and the rest dry or gone, none left at its end.
   Left for step 7: burnt looks (a tree killed by fire stands silver), termites and heart rot on the dead wood.
7. *(old 9, smaller)* Termites, heart rot and fire on the whole-block trunk (mostly today's code; food and hollows by
   the user's calls); the Matabele's `RaidGround` and `woodOver` on the new trees. **Done 2026-12-01
   (`claude/acacia-termites`), in four parts:**
   - **A, a dead trunk block of its own** (my pick, the reason: every system tells dead wood from living by its block, as
     today's trees have the bleached logs: the termites' food list, `termite_wood` for their mud plates and works, the
     dead-wood call; one trunk block for both with a bark setting would let mud climb living trunks):
     `<kind>_dead_trunk` (`block/AcaciaDeadTrunkBlock`, a kind of `AcaciaTrunkBlock`, so whatever asks for a new acacia's
     trunk finds both): bark `silver` or `peel` (the page's peeling tile and the rib columns of a snag), `charred`, and
     the four `eaten` stages (`DeadWoodBlock.EATEN`, Neon's `acacia_dead_*_eaten_1..3`); the living trunk lost its dead
     barks (`AcaciaPlacer.trunk`). Food as today's dead trunk blocks (32 pieces a block, the user's call: the amount waits
     till they have seen the trees; `macrotermes.json`, not when charred, as today's charred logs), in `termite_wood`,
     `tree_wood` and `matabele_nest_logs`, found by the dead-wood call; the dead limbs are not food yet (a few small
     blocks high on a snag; none in a log).
   - **B, fire:** one `charred` setting shared by the new trunk, dead trunk, limbs and root steps
     (`AcaciaTrunkBlock.CHARRED`): a fire beside it chars it in place (`TreePlacer.burnt`, now the one judge `TreeFire`
     asks for every tree; Neon's `*_bark_charred`, `*_bark_dead_charred`; a limb block draws all its cubes in them), the
     scar staying as the tree grows and dies; a tree killed by fire stands and lies black (`TreePlacer.charred(Placed)`).
     Dead wood the termites started is under their mud and does not char (my pick). Leaves (and a limb block's leaf) take
     today's `scorched` setting (`TreeLeavesBlock.SCORCHED`, drawn in the dry paint, their tone kept): they no longer burn
     and green again over the days (`TreeLeavesBlock.regreen`); a dying tree's dry leaves burn like Minecraft's. The new
     blocks feed a fire as today's trees' (`AcaciaBlocks.setFlammable`: wood and green leaves catch but never burn away;
     wisps, thorns and pods burn).
   - **C, heart rot without the hollow** (the user's call, hollows off): `HeartRot.canRot` takes the new acacias; the
     rot gets in through wounds as today, brackets come out on the bark and dust it with spores, the wound shows low on
     the trunk (the trunk's `rot` setting, Neon's repainted `*_wood_spores` and `*_wood_wound`; `RotMarks` reads it), the
     tree ages faster, a core rotted 16 days weakens it as a hollow one (fire, lightning, storms, more shedding) and a
     tree that dies of it ends as pulp; its shape stays whole and it never snaps (`HeartRot.snapped` only where hollows
     are drawn). The command calls that stage "rotten core (no hollow drawn)". The marks go as the tree dies (the dead
     trunk takes none).
   - **D, the raids:** the dead trunk joins `tree_wood`. Found on the way: the new acacias' leaves were not in
     `minecraft:leaves` and their limb blocks not in `tree_wood`, so the shared ground finder (`GroundTop`) took a new
     crown's top for the ground and a scout would have climbed it (BUGS 185's fault again); both added (the eagles'
     wood and nest checks keep their own limb rules).
8. *(old 10)* New land, balance (spacing, shade, food per area, raid feeding spots, eagle trees, lion dens), a soak, a
   full run, the old shape makers removed, the user told to make a new world.
   **Built 2026-12-01 (`claude/acacia-newland-e77ca3`); see "Step 8, as built" just below.**

### Step 8, as built (2026-12-01)

**New land makes only the new acacias.** `GiantTreeStructure.KINDS` and the tree book's sprouting kinds (`Forest.KINDS`)
are `umbrella_thorn_v2`, `camel_thorn_v2`, `baobab` (weights 6, 3, 1 and 6, 3, 0.25 as before); the trees on and by
termite mounds (`NewLandMounds`), the umbrella and camel thorn seedling blocks a player plants (`Forest.seedlingKind`),
the sticks (`GroundSticks.drops`) and the eyrie command too. The dead wood new land lays under a living tree
(`TreePlacer.litter(v, kind)`) is laid in the tree's own dead trunk block (`AcaciaPlacer.deadTrunk`; my pick, it looks
like their own fallen logs), its fallen giant limb about half the trunk's thickness (`Litter.limb`, was 2 to 3 blocks
across whatever the tree). A shed or fallen new acacia lies among the boughs it broke off: a fallen branch of 2 blocks
under each bough's middle, the boughs grouped as play groups them when they break off (`GiantTreePiece.brokenBoughs`,
`Litter.boughsDown`, `Forest.boughs`; my pick, found by the full run's slope test: new land had laid none; the stubs a
fall breaks are left out). Lion dens and eagles now ask for big trees (age 0.45 on): the young trees are back (below).

**The old makers are gone** (pick 10, new worlds only): `UmbrellaShape`, `AcaciaShape`, `DeadWood`, the hollow carving in
`TreeShapes` (now the baobab's alone), `TreeKind.isUmbrella` and the fields only they read (the V2 kind files shrank to
their trunk radius), the limb looks and growing pieces of `TreeDraw` that only they drew, `grove old` and the old
kinds' files. Kept: the old blocks (registered, so saves and recipes load), the tree book's hollow marks
(`TreeKind.hollowsOut` is now false for every kind: the socket for the new acacias' hollows when the user turns them on).
**Old-kind trees:** an old world's tree book leaves out every record of `umbrella_thorn` or `camel_thorn` with one log
line (`Forest.retired`); a chunk's record of one is skipped, and an old world's tree structure not yet put down puts
nothing (`GiantTreePiece.putDown`). Their blocks stay where they stand, frozen. Tests moved to the new trees; the ones
only today's trees could pass went: `TreeHollowTest`, `TreeFallTest` (the old heavier-side fall; the new trees fall by
the page's own `fallAz`), the old sizes and dead-wood checks in `TreeShapeTest`, `termitesHollowAGrownTreeAndAgeIt`, the
hollow and snap halves of the heart rot test (all kept in git at `78be698c`).

**BUGS 540, found on the way and fixed:** new land had had no young trees since 2026-10-25 (their exclusion zone of 2
chunks round every big tree's place covered every place they could go). It is 1 chunk now: about 1.75 young tries a
4 by 4 chunk square, 2 chunks or more from a big tree's place. With young trees back, eagles and their nests are laid
only at big trees still standing (review R13-13's first half) and lion dens only by big trees.

**Balance** (`AcaciaBalanceTest`, writes `build/minecraft-junit/build/acacia_balance.txt`; 40 trees of each kind and
stage at new land's own ages; today's measured by the same test at `78be698c`, where both kinds were in the game):

| a living big tree (ages 0.6 to 1.25) | today's umbrella | today's camel | new umbrella | new camel |
| --- | --- | --- | --- | --- |
| blocks | 3,377 | 3,252 | 1,501 | 1,920 |
| shade (columns under its crown) | 941 (254 to 1,761) | 805 (384 to 1,451) | 496 (262 to 819) | 468 (285 to 605) |
| crown reach, height | 22.4, 25.1 | 18.5, 22.2 | 17.2, 17.3 | 14.2, 18.1 |
| a nest found in its fork | 38 of 40 | 35 of 40 | 40 of 40 | 30 of 40 |
| lion den spot in its shade, on its roots | 36%, 6% | 75%, 4% | 91%, 0% | 98%, 0% |
| dead wood laid round it (termite pieces) | 245 | 156 | 187 | 293 |

| a dead big tree: termite food (the dead-wood call's blocks) | snag | weathered | shed | fallen |
| --- | --- | --- | --- | --- |
| today's umbrella | 24,500 (745) | 26,200 (796) | 19,100 (570) | 20,100 (603) |
| today's camel | 19,100 (585) | 15,100 (456) | 12,500 (370) | 12,100 (363) |
| new umbrella | 1,580 (49; 33 to 69) | 1,600 (50) | 1,560 (49) | 1,450 (45; 28 to 72) |
| new camel | 2,560 (80; 57 to 123) | 2,530 (79) | 2,520 (79) | 2,670 (83; 47 to 127) |

A shed or fallen new acacia of new land also has its broken boughs laid round it: about 80 pieces (umbrella) and 84 to 86
(camel), about 5 fallen branches.

- **Spacing:** kept, one big tree a 4 by 4 chunk square (64 blocks on average, at least about 17 apart). The new crowns
  reach 14 to 17 blocks against 18 to 22, so they touch even less often than today's; nothing crowds. Young trees stand
  16 or more blocks from a big tree's foot, so one may stand under a big crown's outer edge (real young acacias do).
- **Shade:** about half of today's a tree (shade cover of living big trees about 8% of the savanna against about 14%;
  real savannas run from under 10% on open plains to 40% in woodland). Whether the savanna needs more trees for the
  look (spacing 3, about 1.8 times the big trees) is the user's call once they have walked it; my pick, wait for that.
- **Termite food per area:** at 32 pieces a dead trunk block (the user's call till they have seen the trees; dead limbs
  are not food) a dead new umbrella thorn feeds about a fourteenth of today's, a camel thorn about a sixth. With 28% of
  big trees dead and the dead wood laid round the living, new land's dead wood feeds about 690 pieces a big tree's square
  against 5,700 today (an eighth); the young trees fallen in the grass add about 50. A mound's own dead tree holds about
  1,900 pieces against about 19,000. Grass, fallen branches and sticks are unchanged, so mounds lean more on grass and
  fallen branches; the soak below shows what that does to the colonies.
- **The dead-wood call and raid feeding spots:** every new dead tree is still heard (20 blocks or more: the smallest
  umbrella snag has 28), but none is "big" (100) but a few camel thorns, so it is heard 16 to 18 blocks out instead of 20,
  and a feeding spot under one is eaten out about 8 to 14 times sooner. Dead trees are as many as before, so there are
  as many feeding spots for the Matabele to raid, each lasting less.
- **Eagle trees:** a nest fits in every umbrella and three camel thorns in four (the young camel's crown sits low round
  its fork, `AcaciaNestSiteTest`); with two umbrellas in three that is about 92% of eagle trees with a nest, the same as
  today's (also about 92%). A camel thorn with none has a lone eagle, as before.
- **Lion dens:** a den by a tree is in its shade 91 to 98% of the time (36 to 75% before: today's high flat umbrella
  crown left many dens in the sun), never on its roots.

**The goal's numbers again, over real new land** (`tools/flight.sh 8675309 150`: 150 s east at creative flying speed,
view 12, the same seed and route; first the new trees with the young trees still off, so like with like, then with them):

| | today's trees | new trees | new trees and young trees |
| --- | --- | --- | --- |
| trees put in the tree book | 51 big | 56 big | 56 big, 74 young |
| a tree planned (world builder threads) | 6.9 ms (longest 201) | 6.8 ms (longest 293) | 6.8 ms (longest 492) |
| a tree put down, chunk by chunk | 4.15 ms (longest 846) | 0.67 ms (longest 25) | 0.56 ms (longest 11) |
| land heights worked out | 18,644 | 15,082 | 16,108 |
| server tick, average and worst | 3.9 ms, 127 | 3.9 ms, 111 | 4.0 ms, 149 |
| land in view made (stalls) | 89% (0) | 89% (0) | 86% (0) |
| region files on disk | 41.85 MB | 41.82 MB | 41.38 MB |

New land is no slower (the tree pieces put down six times quicker; planning the same); a chunk with trees is no bigger
on disk. The longest single plans (293 and 492 ms, one each) are a new tree's first shape worked out cold (the port's
232 ms first call, step 5) on a builder thread, never the game's own; no tick stalled. **The grove again** (steps 1 to 7
finished, `tools/film/acacia_grove.film`, 30 grown trees, 12 chunks' view; the old grove filmed before the old makers
went): frames drawn in 0.84 ms in the middle against today's 0.87 (the slow 1 in 20: 1.23 against 1.73 ms; the slowest
13 against 34 ms); saved 10.9 KB a tree against 22.2; sent 6.5 KB a tree zipped against 12.8; 277 block entities a
tree. Every number meets "The goal".

**The full run and the soak.** The full run (4 servers, 529 tests): 511 passed; of the 18 failed, 6 passed alone 3 of 3
(flakes on their entries) and 12 failed alone. Six were tree tests still checking today's trees, moved to the new
trees' truths (the logs measured against their own shape, a dead tree's limb blocks its wood, dried and scorched new
leaves brown; the slope tests found new land's missing boughs, above); one was the scout test's scene, whose feeding
logs were oak (no termite food) and are now dead wood; their rerun found BUGS 546 (lightning on a new acacia lit no
fire where its root steps stood; the fire now goes out to the first open ground, up to 4 blocks); then all of them and
`trees,worldgen` passed (one seedling test once beside others, BUGS 547). The other five failing alone are not this
step (BUGS 539's eagle test, now into the arena's barrier; the otters' duets, BUGS 523 and 537; 481; 492). The 2-day
soak (6 servers, `docs/soaks/2026-12-02-acacia-newland-6x2.txt`): no hang or crash, every raid ended, the termite
colonies hold or grow as on today's trees (by day 2: 221, 151, 192, 207 against 221, 149, 185, 190 on the same seeds),
the Matabele hold; 4 rules broken, none from the trees (BUGS 548, a soldier with no route home from open ground, seen
before too; 361's stuck raiders). Two days is short for the leaner dead wood: a longer soak would show it.

**Below: the plan as written for the first remake (2026-11-30).** Its goals ("The goal"), what the game has today, and
picks 1, 2, 4, 6, 7, 9 to 11 still hold; picks 3, 5 and 8 shrink as above.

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
534: never a second hand-made copy). Then the block that draws the wood and its measuring, the insects' footing on it
(early: termites on dead wood are the heart of the mod), the leaves, growing, dying, termites and heart rot, new land.
Ten steps. Until the last step the new trees come only from a test command; new land keeps today's trees.

**Neon's part:** fix a few things in the viewer before growing, the dead stages and the nest spot are ported
(wood lost and moved from day to day, floating pieces, the nest spot that exists only on paper), and paint the looks
the game needs that the viewer does not have (termite-eaten and mud-cased dead wood, burnt bark, heart-rot marks). The
list is under "Neon's part". The biggest: as Neon's page grows a tree day by day it loses and moves wood (the game's
rule since 2026-10-18 is that wood never moves); that must be fixed in the page before step 7 (growing).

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

The ways to get there, all keeping the approved look exactly (weighed 2026-11-30 with
`node tools/acacia_reference/weigh.js <page>` over the 18 reference trees, grown and ancient):
- **Leaves hide the sides they share with another leaf,** as Neon's page does (today's `TreeLeavesBlock` draws every
  side): a tree's leaves 3,800 to 7,000 faces instead of 13,900 to 30,100. The biggest saving.
- **Wood faces merged inside each block:** faces on the same side, in the same layer, with the same bark tile become
  one, drawn with a texture made by a tool from Neon's (the cube's patch repeated, at a size that holds it exactly), so
  a merged face shows the same pixels. With the next, wood faces fall to about 65% of the page's on the umbrella
  (7,350 to 9,600 grown, 9,600 to 12,300 ancient) and 52 to 60% on the camel (7,000 to 8,800 grown, 9,800 to 12,500
  ancient). Only the game's own soft shading inside a block could differ, by a hair.
- **Faces pressed against another grid's wood never drawn** (the camel's twigs against thicker wood; the page draws
  them): 8 to 15% of the camel's faces.
- **Recipes packed:** a bit per cube place and 2 bits of tile a cube, 5.5 to 14.5 KB a tree instead of 18 to 52 KB.
- **Each tree worked out once and kept,** whole wood blocks plain blocks with no data box.
- **The data boxes:** a grown tree has 730 to 1,070 blocks part wood (970 to 1,370 ancient) and only 17 to 52 all
  wood; 73 to 86% of the recipes are one of a kind, so sharing them saves little. Built as data boxes (pick 3), with
  the drawing and collision reading a cell's recipe through one seam, so that if step 4's numbers are over budget the
  recipe can instead be worked out from the tree's own record (seed, form, age) on both sides, a data box kept only
  where termites, rot or fire changed the cubes (then the screen side must have the tree worked out before its land is
  drawn, or it shows a moment late).
- **Not used: the finest twigs as flat strips** (dropped 2026-11-30): up close and edge-on they would look flat, and a
  strip has no body, so the eagle, which perches on the highest bare branch end near its trunk (`EagleMind.findPerch`,
  a wood top preferred to leaves), would lose its perches. The twigs stay cubes.
Measured in step 4 against the old trees, and again over the whole savanna in step 10.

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
5. **Insects walk the new wood through a neutral framework socket, the smallest change that works:** insects still
   walk only through cells with nothing in them (`LevelCellMap.isOpen` unchanged); a part-filled block reports, side by
   side, whether it holds a foot there and how deep its real surface sits, so the body settles onto the bark and not
   onto the cell's face (a termite worker is 0.15 blocks long; the bark can sit up to 2/3 of a block in). It widens what
   the framework already has: `ClimbShape` (a narrow column's width at a height) and the soil ramps' `slopeHeight`.
   **Hollows clear whole cells,** so insects can walk inside them; the cubes shape their walls. Termite mud and bracket
   fungus are drawn on the cell (in its recipe) instead of as blocks at its edge; the eagle stands on the cubes' real
   top, on a perch and at the nest.
6. **Termite food by wood volume:** a dead cell gives 32 pieces times its wood (in blocks), through a neutral food
   socket; the dead-wood call counts wood volume, not blocks. **Measured in step 1 (2026-11-30), the number not yet
   settled:** a new dead tree holds far less wood than today's "Huge" ones (half as tall, half the trunk). Today
   (`TreeShapes`, 9 seeds, dead at ancient age as most are): umbrella snag 1,179 to 1,678 dead wood blocks (food 35,500
   to 50,500), fallen 618 to 954 (19,200 to 30,000); camel snag 810 to 1,147 (25,700 to 36,500), fallen 386 to 516
   (12,100 to 16,300). The page now (dead stages drawn from grown): umbrella snag 201 to 262 blocks of wood (food 6,400
   to 8,400 at 32 a block), fallen 73 to 93 (2,300 to 3,000); camel snag 358 to 451 (11,500 to 14,400), fallen 130 to
   186 (4,200 to 6,000). So at 32 a block a dead umbrella gives about a sixth to a tenth of today's food, a camel about
   a third to a half; counting part-filled cells as whole blocks would give two to three and a half times the
   volume's food. The
   numbers move once Neon's fix 3 draws the dead from the age the tree died at (an ancient tree has 349 to 646 blocks of
   wood living). **A call for the user before step 9** (it changes how fast mounds grow and where Matabele raid): my
   pick, keep a dead tree's food about today's by raising the pieces a block of wood gives, one number for both kinds,
   set from the measures after fix 3 and checked in step 10's soak; the other way is to let termites have less wood and
   lean more on grass.
7. **Leaf tone worked out when the chunk is drawn** from the neighbouring cells (as the page does, 1246-1248), not
   stored; scorched kept as today. A leaf hides its sides against another leaf, as the page does ("The goal"). Wisps as plain blocks (crossed planes in four model files turned 0, 22.5, 45, 67.5
   degrees, picked at random by the blockstate with the four quarter turns: 16 turns, no code); camel leaves as
   slab-leaves; a cell holding thorny twigs pricks as `thorny_twig` does.
8. **The fall** drawn as one entity from the shed tree's recipe instead of 2,500 BlockDisplays (they cannot draw a
   block whose look is in its block entity).
9. **Drops:** a cell at least a third wood drops a log of its kind, less drops sticks; planks as today.
10. **New worlds only:** the old shape makers (`UmbrellaShape`, `AcaciaShape`) go once the new trees work (`Forest`
    works shapes out every day, so keeping old trees would keep them forever; test worlds are throwaway). Old blocks
    stay registered so recipes and saves load. **Until step 10 the new acacias are their own tree kinds, put only by a
    test command;** new land, the young trees and `NewLandMounds` keep today's trees, and today's trees keep growing
    by today's makers. Otherwise from the growing step on, new land would get trees termites cannot climb, falls that
    draw nothing and dead wood that is no food, and old trees would grow into a mix of both shapes. Step 10 switches new
    land over; the user then makes a new world.
11. **One judge of the nest spot:** the port's nest spot (from Neon's goblet code), checked by `NestLane`.

**For the user to know (no question unless you object; corrected 2026-11-30):** the size picked on 2026-10-18
(`docs/DESIGN.md`, "Huge") was trunks 4 to 5 thick, about 30 to 40 tall, crowns 40 to 50 wide. Neon's approved trees
keep about that crown (the umbrella 38 to 45 across, the camel 28 to 39) but are about half as tall (umbrella 18 to 22,
camel 19 to 25 to the leaf tops) with about half the trunk (the umbrella 3 to 4 across at the flared foot, 2.3 to 2.9
above it; the camel about 4 to 4.5). The plan follows Neon's approved sizes. A thinner trunk means smaller hollows and
less dead wood for termites, so step 1's wood volumes settle the food numbers.

## Neon's part (also in `docs/HANDOFF.md`)

To fix in the viewer (then Claude ports the change; the reference shows exactly what moved). **Fix 3 blocks step 7
(growing), and fix 2 the eagle's nest in it; fix 1 blocks step 8 (death); the rest blocks only the step that uses
it.** Step 1 gives Neon its checks as a script to run on its own page (`node tools/acacia_reference/check.js <page>`:
wood lost or moved day by day, anything floating, the nest anchor on a fork with room round it), so Neon can try
without waiting on Claude. **If fix 3 still fails the check after two tries,** it comes back to the user with a new
approach and a recommendation (the two-fails rule), for example Claude writing the growth in the port and the page
taking the same change.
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
8. **Inventory looks** for new blocks that drop as themselves (sculpted wood, slab-leaves, wisps). (The merged faces'
   textures, the cube's patch repeated, are made by Claude's tool from Neon's; nothing to paint.)
9. **Keep committing the viewer** to `references/workshop/acacias/` when it changes (its own folder is not in git).

## Steps (revised after the review: ten smaller steps)

Each step builds with `./gradlew build`, runs the game tests it touches, and is filmed against Neon's viewer where it
changes a look. A full run after steps 3, 6 and 9 and at the end.

### Step 1: the reference and its checks
`tools/acacia_reference/dump.js` runs the page's code for umbrella and camel, forms A to C, seeds 1 to 3, and writes to
`savanna/src/test/resources/acacia_reference/*.json.gz`: **at the nine stages in full** (every wood cube with its grid,
place and tile, leaf cell with tone, rim and fringe, wisp, thorn and pod, and the skeleton's numbers), and **for every
game day from 0.06 to 1.25 only what changed from the day before** (cubes added and cubes lost, with counts). Every
cube of every day in full would be about 23 million entries, 20 to 70 MB even packed, too big for git (GitHub refuses
files over 100 MB); after Neon's fix 3 a day only adds wood, so the changes are small. Its checks, as a script Neon runs
itself (`check.js`, "Neon's part"): cubes lost or moved from one day to the next (fix 3), floating wood and leaves
(fix 1), the nest anchor (fix 2), each dead cell's wood volume (the food numbers, pick 6). `weigh.js` (made
2026-11-30) weighs the trees as the game would hold them ("The goal").
**Done when** the dump is in, its counts match the page's own, and the faults and `check.js` are in Neon's hands.
**Done (2026-11-30, `claude/acacia-step1`):** `harness.js` now finds the page's code by markers (it loads Neon's edited
pages) and hooks the stage settings, leaf tones, wisps, thorns and pods; `tree.js` (shared: growing a stage or a game
day, the measures), `dump.js` (18 files, 5.1 MB, every file read back and matched: wood faces at every stage equal the
page's own, every day rebuilt from the changes, day 30 equal to the grown stage and day 130 to the ancient), `check.js`
(about 1.5 minutes). Findings, all 18 trees failing fixes 1 to 3: `docs/handoff/acacia_checks.md`, and the food
numbers under pick 6.

### Step 2: the shape in Java (no blocks yet)
A new package `tree/acacia/`: `AcaciaSkeleton` (`generateSkeleton`), `AcaciaStamp` (`stampTree`, `makeVoxelGrid`, the
leaves, the extras), `JsMath` (V8's `hypot`; `StrictMath` for the rest), giving an `AcaciaTree` (grids, leaf cells,
wisps, thorns, pods, the nest spot). `AcaciaPortTest`: every reference tree matches cube for cube, cell for cell, at the
nine stages and day by day. A sweep of a few hundred seeds a form: floating wood, leaf clouds, nest sites with a way in
(`NestLane`). Speed measured without the page's meshes against the game's 18 ms; the cache and background work kept.
**Done when** all reference trees match exactly and the sweep's faults are listed.

### Step 3: the sculpted wood block and its drawing
The blocks (living, dead, burnt per kind), the block entity recipe (packed, read through one seam: "The goal", the data
boxes), `client/AcaciaWoodModel` (wood solid, the shared leaf box cut out, faces hidden against the real neighbours and
against another grid's wood, faces merged inside the block with the repeated-patch textures, ancient grey as a tile),
drops, tags (`tree_wood`, `#minecraft:logs` where whole, `mineable/axe`). The new acacias as their own tree kinds
(pick 10). A grown tree put by a test command, with plain leaf blocks in its crown for now (hiding their shared sides).
Film: bare wood of each form beside the viewer.
**Done when** the film matches the viewer.

### Step 4: collision, light, the measuring
Collision from the cubes (kept per cell), light fixed, then measured against today's trees, leaves in on both sides
(new trees bare against today's in leaf would flatter the new ones): new land made while flying through it, a grove of
30 grown trees (frames per second, chunk drawing time), block entities a chunk, save and network size ("The goal").
**Done when** every number meets the goal (or the next way to lighten it, first the recipes worked out from the tree's
record, is built and measured again).

### Step 5: the insects on the new wood
Brought forward (2026-11-30): termites on dead wood are the heart of the mod, and this is the plan's biggest unknown,
so it is proven before the leaves and growing are built on the block. Read `docs/BUGS.md` first (the legs). The
framework's foothold socket (pick 5: species-neutral; insects in empty cells only, a part-filled block giving each
side's foothold and how deep its surface sits, widening `ClimbShape` and `slopeHeight`), the body settling on the real
bark, mud and fungus drawn on the cell, the eagle on the cubes' real top (perch and nest). Tested on the page's
current snag and fallen log put by the test command (Neon's dead-stage fixes change their shape later, not how the
legs read it). The guard films for walking and climbing (`python tools/guard_films.py run walk climb`).
**Done when** a termite climbs a standing dead acacia and walks along and inside a fallen log in a test, the `legs`
tests pass, and the guard films match or their changes are approved.

### Step 6: leaves, wisps, thorns, pods
Leaf tone at draw time, leaves hiding their shared sides, the umbrella's fringe, the camel's slab-leaves, wisps, thorns
and pods, the thorny prick. Film: each grown form beside the viewer, near and from 30 blocks.
**Done when** the films match.

### Step 7: growing in the game (needs Neon's fixes 3, and 2 for the nest)
`Placed` with a recipe per cell; `TreeShapes` builds the new acacia kinds (today's kinds untouched, pick 10); `grow`,
`blend`, `place`, the fill-down use the recipes; the seedling; `TreeShapeTest` holds (same seed same tree, only adds
wood, no floating, new sizes). The eagle's nest on the port's spot, `EagleNestSiteTest` per form; lion dens by the new
trunk.
**Done when** `trees` and `land` pass and a day-by-day film shows no wood jumping.

### Step 8: death and the fall
Snag, shed (one limb at a time) and fallen from the page's dead stages (after Neon's fixes 1 and 3), drawn from the age
the tree died at; the falling tree as one entity; the stump and log (hollow only by termites or rot).
**Done when** `trees` passes and a film shows a tree die, shed and fall.

### Step 9: termites and heart rot
Termite food by wood volume through the neutral socket, the dead-wood call counting volume, galleries, eaten looks,
the termite hollow and the heart-rot hollow carved in cubes (clearing whole cells, pick 5), brackets and the wound on
the cell, crumbling into pulp. Fire and lightning (burnt lives, scorched leaves). Matabele `RaidGround` and `woodOver`
checked on the new trees.
**Done when** `termitefood`, `mound`, `raids`, `soldiers` pass and a film shows a fallen log eaten.

### Step 10: new land, balance, the full check
New land puts the new trees (`GiantTreeStructure`, the young trees, `NewLandMounds`; till now only the test command);
the goal's numbers measured again over the whole savanna; balance written up (spacing against the smaller trees,
shade, termite food per area against today's, raid feeding spots, eagle trees per form, lion dens); a 2-day soak and a
full run; the old shape makers removed. Notes: `docs/DESIGN.md`, `docs/LIVING-THINGS.md`, `docs/HISTORY.md`. The user
told to make a new world.
**Done when** the full run passes (bar listed flakes), the soak holds, and the user has walked the new savanna.

## Risks and unknowns

- **The insects' footing** (step 5): the legs today see a part-filled cell as a wall; the socket must let termites
  climb and walk the new wood without floating off it. The biggest unknown, so it comes early.
- **Cost on screen:** weighed (2026-11-30), with the ways in "The goal": about 7,000 to 8,800 wood faces a grown tree
  (9,600 to 12,500 ancient), 3,800 to 7,000 leaf faces and about 700 to 1,350 thorn and pod faces; with one tree per
  4 x 4 chunks, about 30 trees in view: around 350,000 to 500,000 faces in the chunks' pictures. Probably fine; how it
  compares with today's trees is measured in step 4.
- **Block entities:** 730 to 1,070 a grown tree (970 to 1,370 ancient), most one of a kind; 30 trees in view hold
  about 30,000. Step 4 measures them; the fallback (recipes from the tree's record) needs no change to the look.
- **Exactness:** the page's maths ported to Java matched in every case measured, but one radius sits exactly on a limit;
  the reference catches any drift.
- **Speed:** the page's code takes 31 to 54 ms a tree in Node with its meshes; the game's budget is about 18 ms at most
  and worldgen calls `placed()` directly. Step 2 measures the port without meshes.
- **Neighbours at drawing:** that a model can read its neighbours' block entities while a chunk section is drawn is to be
  confirmed in step 3.
- **Shapes with no data box at hand:** worldgen and other threads ask a block's shape where its block entity cannot be
  read; every shape method answers something safe then (step 4).
- **The growing rule:** the page loses and moves wood day to day (Neon's fix 3, the biggest); a cell changing its cubes
  means a block entity update a day per cell that changes (small).
- **Termite balance:** the new fallen log is a hollow tube about 7.5 to 15 blocks long (`max(7.5, 1.15 * forkY)`) and
  as thick as the fork, the trunk about half as thick as the 2026-10-18 pick; counted in step 1 (pick 6): at 32 a
  block a dead umbrella gives a sixth to a tenth of today's food, a camel a third to a half. The user's call
  before step 9; fewer and smaller dead trees also mean fewer by-day feeding spots for the Matabele to raid.
