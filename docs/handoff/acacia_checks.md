# The acacias, V2: what the page must fix before the game can grow them (for Neon, 2026-12-01)

**The remake is back on (the user, 2026-12-01: "Yes"), built on your V2** (the 2026-12-01 remake: whole-block trunks,
4 px limbs, `acacia_9_stages_viewer.html`, handoff `docs/handoff/savanna_acacias.md` on `neon/studio`). This card
replaces the 2026-11-30 card for the first remake (in git before this commit). It lists what the game still needs from
the page, where in the page, what passing looks like, my answers to your four questions, and four questions back.

**Where to read this:** this card and the check script are on Claude's branch `claude/acacia-v2`, which `C:\Ant Mod`
holds (not yet in `master`, so `git merge master` in `neon-studio` does not bring them). Read them from `C:\Ant Mod` and
run the check from there; nothing here asks you to change your branch rules.

**Words used here:** a *cube* is one 4 px cube (a quarter block; 64 make a block); a *block* is a whole Minecraft cell.
*The game's ages* (savanna `TreeLife`): a seedling block for 3 days (age 0 to 0.06), then **27 days from 0.06 to grown
(1.0), then 100 days from grown to ancient (1.25)**; once a day a loaded tree's age goes up and the game changes only the
blocks that differ. Line numbers are the page's as copied into
`references/workshop/acacias/acacia_9_stages_viewer.html` (byte for byte your page of 2026-12-01 14:31).

## Why V2 is the right base (keep all of this)

Measured on your 12 reference trees (umbrella and camel, forms A and B, seeds 1 to 3) and on today's game trees:
- **Light:** 4,500 to 6,000 faces a grown tree (5,000 to 6,300 ancient); today's acacias are 20,000 to 36,000 grown
  and 32,000 to 43,000 ancient, the first remake about 11,000 to 16,000.
- **Whole-block trunk, stump and fallen log:** termites climb and walk them with today's legs, and mud plates, the eating
  stages, the dead-wood call, heart-rot marks and felling all work on them unchanged. This removes the first remake's
  biggest unknown.
- **Only the limbs are 4 px:** 240 to 350 limb blocks a tree need stored cubes (the first remake 730 to 1,070).
- **Fixed since the first remake:** nothing floats at snag or shed; no lump over the fallen log; no leaf clouds; the
  nest clearing is in the code; no central shoot; Form C and its anchor in the air are gone.
- Between your nine stages the tree already loses very little wood. What is left is mostly about the days *between*
  the stages, and about death.

## Check it yourself

From `C:\Ant Mod` (reads your page, writes nothing; about 25 seconds):

```
node tools/acacia_reference/v2/check.js <path to your page>
```

Without a path it reads the copy in `references/workshop/acacias/`. `--trees umbrella_A_s1,camel_B_s2` checks only
those; `--days` also looks for floating wood on every game day (once fix 1 is in; slower); `--json <file>` keeps every
number. It prints one section per fix below, then a summary line per fix with PASS or FAIL.

How it reads the page (`tools/acacia_reference/v2/harness.js`): the code from `const STAGES = [` to the `// 2. MATH`
banner, from `function mulberry32(` to `function buildAtlasCanvas(`, and from `class MeshBuilder` to the `// 6. WEBGL`
banner, run unchanged but for one line: buildStageMesh's return line `counts: mb.counts, height: sk.height,` is made
to hand back its wood and leaf maps too. Please keep those markers and that line (or tell Claude when they change). The
tree code must not touch the atlas, WebGL or page controls. Once the page has `treeShape` (fix 1), the check uses it
and every game day is checked.

## Fix 1: the tree's shape as one function of its age (blocks fixes 2 and 3)

Today the shape exists only inside `buildStageMesh(species, form, stageIdx, ...)` (764 to 1414), mixed with the
drawing, and only at nine named stages. The game grows a tree one day at a time (any age between 0.06 and 1.25), and
Claude ports exactly one function from your page, the shape (as with the nest, BUGS 534: never a second hand-made copy).
Please split the shape from the drawing:

```js
// The shape of one tree at one age: no drawing, nothing random but from its seed.
// age:  the game's age, any value from 0.06 (young) through 1.0 (grown) to 1.25 (ancient), not only the stage ages.
// opts: { dead: null | 'snag' | 'shed' | 'fallen', deadAt: the age it died at, shedT: 0..1, how far shedding has gone }
function treeShape(species, form, seedNum, age, opts = {}) {
  return {
    trunk:   [{ x, y, z, tile }],          // whole wood blocks
    limbs:   [{ ix, iy, iz, tier, tile }],  // 4 px cubes (ix = 4 x), every one that exists, also those inside leaf cells
    leaves:  [{ x, y, z, kind, tile }],     // kind 'cube' or 'slab8'
    roots:   [{ x, z, step }],              // root steps at y 0 (step 1, 2, 3)
    hanging: [{ x, y, z, kind }],           // 'wisp', 'thorns', 'pods': the cell each hangs in
    dropped: [{ ix, iy, iz }],              // every cube this tree has let fall by this age (self-pruned twigs, a dead
                                            // bough's end, shed limbs): the game turns them into fallen branches
    nest:    { anchor: [x, y, z] } | null,  // from mature on (fix 5)
  };
}
```

Then `buildStageMesh` draws `treeShape(stage age)`, and the stage ages you approved (sapling 0.16, young 0.44, mature
0.74, grown 1.0, ancient 1.25) should look as they do now. A few fixes below do change small things the user approved
(the young and mature crowns round the limb tips, the young tree's limb bases in the nest's room, the forks a mature
tree has not grown yet, the dead bough): show the
user those stages before and after, as you do for every approved stage. Two things move out of the shape into the drawing: the
"buried limb" cull (1316 to 1320: the game keeps a limb that runs through a leaf cell, drawing the leaf round it, so the
wood stays whole and nothing appears when the leaves go), and everything behind the termite cutaway (fix 3e).

**Passing:** the summary says `fix 1 ... PASS`, and the check's other sections then run day by day.

## Fix 2: growing only ever adds wood, every game day (the biggest)

The game's rule since 2026-10-18: a tree only lengthens and thickens; nothing it has grown disappears or moves, except
what it lets fall (listed in `dropped`, and the game drops it as fallen branches). Stage to stage, the page today loses
(cubes): sapling to young 16 to 49, young to mature 9 to 41 (umbrella) and 67 to 156 (camel), mature to grown 0 to 36,
grown to ancient 21 to 134. Each cause below was found by switching it off in a copy of the page and measuring again.

- **2a. Everything set by stage name becomes a smooth function of age**, giving today's values at the stage ages:
  `limbProgress` and `canopyScale` (1045, 1046), the umbrella crown's `topY` and `underY` (1076, 1077), the camel's young
  cushions and `globalTop` (1123 to 1130, 1139), "young has no forks" (1172), "mature forks reach 0.65" (1178), which
  fork collars are drawn (1205), the root steps' count (1289), the trunk's top (1060: `vy <= Math.ceil(sk.forkY)` at
  every age, so the young trunk already reaches the fork), and the sapling, which is a separate little tree (839 to 934).
- **2b. The trunk grows up and thickens from the sapling's stem.** Today the sapling's 8 px stem leans 0.35 along the
  wind (842 to 855), not along the trunk's curve (`tP0..tP3`, 667 to 670), and at young a whole-block trunk to the fork
  replaces it. Please start the stem on the trunk's own curve, let the trunk's top rise along that curve with age, and
  let it thicken from 4 px cubes into whole blocks so that every cube it had is inside the blocks that take its place.
- **2c. The sapling's four twigs and mini crown (857 to 925):** today they vanish at young. Either they become the young
  tree's first limbs, or the tree lets them fall (listed in `dropped`, the game turns them into fallen branches). Your
  pick (question Q1 below; my pick: let them fall, as real acacias shed their low shaded shoots).
- **2d. A branch grows only from where its parent has reached.** The forks start at points on their bough (`tMid` and
  `tFar`, 721 to 729) and at its tip `p3` (731 to 733), but are drawn whatever the bough's own length. At mature the
  bough is drawn to 0.78 of its length while its tip forks are drawn to 0.65 of theirs, starting at the tip it has not
  reached: 4 to 6 pieces of 90 to 124 cubes float there (today the clip in 2f happens to cut most of them away). Please
  store each fork's `parentT` and grow it only once its bough's reach passes that point, then from there along its own
  curve.
- **2e. Sample spots fixed along each branch.** `steps = Math.max(6, Math.ceil(L * 10 * maxT))` and
  `t = (i / steps) * maxT` (1181, 1183) put the samples somewhere new for every `maxT`, so a branch's cubes move as it
  grows. Tried in a copy: `stepsAll = Math.max(6, Math.ceil(L * 10)); steps = Math.floor(stepsAll * maxT)` with
  `t = i / stepsAll` took the shed stage's extra 11 to 75 cubes to 0. No extra sample at the moving tip (it would move
  each day); the reach grows in steps of one sample.
- **2f. The "no poking" clip worked out once, against the grown crown (1218 to 1233).** Today each cube is cut against
  the crown of the moment (`colTopY`, `lowestCanopyY`). As the crown grows and moves, cubes kept one day are cut the next
  (mature to grown 0 to 36, and most of grown to ancient's 21 to 134; with the clip off these go to 0 to 4 and 14 to
  32, the rest being the dead bough's end, 2h). Cubes cut in the middle of a branch leave its far end floating (fix 4). At death the clip stops (it runs only while `isLiving`), so the
  cut wood comes back (fix 3). My suggestion: cut each branch back at its first sample that pokes out of the *grown*
  tree's crown, drop everything beyond on that branch and its forks, and use that same cut at every age, living and dead.
  The other way is shaping the branches so they end under the crown with no cut at all. Your pick, as long as the look
  holds and the checks pass. After the change look at young and mature: if limbs poke out of their smaller crowns, grow
  those crowns round the limb ends (as the camel's young cushions already sit 0.44 along each bough) rather than cutting
  wood that must come back later.
- **2g. The nest clearing from the first day.** The wood clearing (1221) and leaf clearings (1109, 1148) start at
  `g >= 0.7`, so at mature they cut limb bases the young tree already had. Tried in a copy without `g >= 0.7`: the young
  to mature losses go from 9 to 156 to 0. Limbs simply never grow into the nest's room.
- **2h. Ancient comes on over the 100 days.** `old` is already smooth, but the grey bark (787) and the dead bough (1071,
  1177) switch on by the stage name, on one day. Please let the grey patches grow in with `old` (for example the noise
  threshold going from 1.0 down to 0.62). For the dead bough, pick one day (for example `old` reaching 0.5): from then its
  bark is dead, and its end beyond 0.85, its two end forks and their collar fall (listed in `dropped`). Today those forks
  stay where they were with nothing holding them: 42 to 61 cubes in the air (fix 4). Also 1227 spares only `DEAD_SILVER`
  cubes from the clip, not `DEAD_PEEL`, so the dead bough gets holes; that goes away with 2f.
- **2i. The umbrella crown's holes stay put.** The hole noise reads `topY` (1097: `vnoise3(x * 0.34, topY * 0.2, ...)`),
  and `topY` moves with age (1076, plus `canopyLift`), so with a daily age the holes would wander round the crown every
  day. Please use a fixed number there (for example `sk.height`). Leaves may come and go as the crown grows; only wood
  must never go.
- Fine as they are: the root cores and steps (1064 to 1068, 1288 to 1300) only ever appear and grow outward, and the
  trunk's girth only grows (1044, 1054 to 1056).

**Passing:** `fix 2, growing loses no wood, every game day: 12 of 12 trees PASS` (days 3 to 130, cubes listed in
`dropped` allowed to go).

## Fix 3: dying keeps the wood

- **3a. The dead tree is the tree of the age it died at.** Snag, shed and fallen all use age 1.15 today (221 to 235),
  which thickens the wood by `girthF` 1.096 (1044). A tree that dies grown gains 1,049 to 1,585 cubes (16 to 25 blocks);
  one that dies ancient loses 524 to 2,494 (8 to 39 blocks). Please take `opts.deadAt`: same cubes as the living tree
  that day, bark switched to dead, leaves gone, no thickening and no `old`.
- **3b. Nothing comes back at death:** with 2f's cut used at every age and the limbs in leaf cells kept (fix 1), the
  snag has exactly the living tree's wood.
- **3c. Shed only removes, one bough at a time.** From the snag: each bough breaks at its `brk` (709) and its forks go,
  the removed cubes listed in `dropped`. The game sheds over 8 small steps (`TreeLife.STEPS`), so let `shedT` from 0 to
  1 break the boughs one after another, in an order you like (for example by `brk`). With 2e's fixed samples nothing new
  appears (today +11 to +75 cubes).
- **3d. The fallen log is the trunk that fell.** Today the stump and log use the grown radii (942, 948), the log is at
  least 8 long (966) and 1.25 thick (968), and two stubs 4.8 long are added (1003 to 1006): 84 to 119 blocks of wood,
  where the standing trunk had 45 to 91 (grown). Please make the stump, log and stubs out of the same trunk at `deadAt`
  (its length to the fork and its thickness there), lying along `fallAz`, the stubs being the shed boughs' stubs. The
  game's falling tree swings the standing blocks onto exactly this shape.
- **3e. Hollows, frass, mud and brackets are the game's to make.** The game makes a log or trunk hollow only where
  termites or heart rot made it so, and puts termite mud only where termites fed (2026-11-13: "no made-up termite mud on
  dead trees"). So the always-hollow log (988), the frass (957, 989), the mud plates (1016 to 1034, 1254 to 1260, 1302
  to 1308) and the brackets (1261 to 1266, 1309 to 1313) are for show only. Keep them behind the termite cutaway, and
  return the tree from `treeShape` without them. A solid log is my pick (Q4).
- **3f. Ground branches are for show** (817 to 826, 1009 to 1013, 1322 to 1329). The game lays its own `fallen_branch`
  blocks (along x or z) where shed limbs land.

**Passing:** `fix 3, dying keeps the wood ...: 12 of 12 trees PASS`. The check kills each tree at 0.5, 0.8, 1.0, 1.12 and
1.25: snag against the living tree that day (nothing lost or gained), shed against its snag (nothing gained). It also
prints the fallen tree's blocks beside the standing trunk's.

## Fix 4: nothing floating

The game counts a block as held only face to face (`TreeVoxels.grounded`). Wood touching only by an edge or a corner
floats, and so does a leaf cell not joined face to face to the tree through leaves or wood. Today (pieces that touch
nothing at all, plus pieces held only by an edge):
- **4a. Lines of single cubes touch only at edges.** The sapling's twigs (878), thin limbs (`rv < 0.72`, 1188 and 1189)
  and the fallen log's rows of blocks (983) put one rounded cube (or block) per sample, so where a line steps
  diagonally its cubes touch only by an edge. That gives 5 to 19 edge-only pieces on every sapling, 9 to 22 on grown
  trees and 7 to 19 on snags. The fallen umbrella logs, lying across the grid at an angle, have 19 to 28 blocks held to
  the ground only by block edges. Fix: when a step moves on more than one axis, add the cube (or block) between, so each
  touches the last by a face.
- **4b. The clip's leftovers:** 0 to 8 pieces apart under the crown on grown trees (up to 124 cubes), 1 to 8 on ancient,
  at the crown's underside. They go with 2f.
- **4c. The mature tip forks:** 4 to 6 pieces once 2f is in (2d).
- **4d. The ancient dead bough's end forks:** 42 to 61 cubes (2h).
- **4e. Lone leaf cells:** 1 to 10 on some grown and ancient trees, at the crown's edge or by the dead bough's notch.

**Passing:** `fix 4, nothing floating at the stages: 12 of 12 trees PASS`, and with `--days` on every day too.

## Fix 5: the nest anchor where the game puts the nest

- **5a. The game finds the nest itself** (`worldgen/EagleNests.site`). It follows the trunk's whole blocks up from y 1
  (each layer's middle; 2 or more blocks, in one piece). The fork is the last such layer. The nest goes in the lowest
  open cell of the 3 x 3 round the fork's middle, in the 3 layers above, with wood under it and no wood in it or the 2
  cells above it, and a way in from the side (Claude checks that in Java). On V2 it finds a cell on every tree, one layer
  over the fork: umbrella A y 9, umbrella B y 12, camel A y 7, camel B y 10.
- **5b. The page's anchor sits inside the trunk's top block:** `forkPt + (0, 0.85, 0)` (671) is 0.4 to 1.0 block below
  the nest's floor (umbrella A 8.00 to 8.12 against 9; camel A 6.30 to 6.59 against 7; camel B 9.10 to 9.54 against
  10). Please put it on the trunk's top: y at the top of the trunk's highest block at the fork, x and z in the middle of
  the cell the game picks.
- **5c. The wood clearing must start at the nest's floor.** Today it starts 0.15 above the anchor (1221), which would
  leave the bottom layer of cubes in the nest cell and block the nest. It must cover the nest cell and the 2 cells above
  it. Keep the cradle round it: limb bases rising outside the nest's own column look right, and the game is fine with
  them as long as one side stays open.
- **5d. The leaf clearing:** the game clears leaves in the 3 x 3 cells round the nest, its layer and 2 above; the page
  clears a circle 2 blocks round and 4 high (1109, 1148). Say which you want (Q3); the game follows.

**Passing:** `fix 5, the nest anchor on the game's nest cell (mature, grown, ancient): 12 of 12 trees PASS`.

## Fix 6: the blocks' models and paint (your lane; none blocks the shape work)

- **6a. Root steps:** your three heights (0.56, 0.36, 0.20, with pads 0.06, 0.06, 0.16: 1295 to 1297) as block models
  for each kind in living and dead bark (`umbrella_thorn_root_step_1..3`, `camel_thorn_root_step_1..3`, and their dead
  ones), with inventory models.
- **6b. Bark ribs as paint, not plates (my pick; say if you or the user want the raised look).** Today the rib is a
  plate 0.1 thick outside the trunk block (1280 to 1285). That puts it in the next cell, where termite mud plates and
  bracket fungus attach and termites climb, and its faces are drawn even when nothing shows them. Please paint
  `*_bark_rib` as a full 16 x 16 log side (the furrow running up its middle) for both kinds, living and dead. The game
  puts it on the trunk blocks your rule picks (hash under 0.25 umbrella, 0.35 camel, y 1 to 7).
- **6c. The umbrella's rim plate** (`slab8`, the top half of the cell, 1347 to 1354): one block model, fringe texture,
  cut out, plus its inventory model. The game hides its sides against neighbouring leaves as the page does.
- **6d. Hanging crosses inside their own cell:** wisps, thorns and pods (1366 to 1374) are drawn at y − 0.36 and 0.88
  tall, so their tops poke 0.08 into the leaf cell above. Please keep each inside the cell under the leaf, so each is one
  plain block (`thorny_twig` and `camel_thorn_pods` exist; the wisps get a new block with your crossed planes).
- **6e. The limb block** is drawn by the game's code from its cubes (answer 1), with your tiles: living bark
  (`bark_live_0/2`, `twig_bark`), ancient grey, dead silver and peel. It needs an inventory look.
- **6f. Still to paint for the V2 bark** (from the 2026-11-30 list):
  - termite-eaten dead wood, `eaten` 1 to 3 (chewed grooves, mud-cased), for `acacia_dead_silver` and `acacia_dead_peel`;
  - charred bark for both kinds, living and dead, and scorched leaves for both;
  - heart rot's spores mark and wound on both living barks.
- **6g. Leaves** are plain blocks in three tones (top, mid, shade), as in the page. The game will make its leaves hide
  the sides they share with another leaf, as your page counts them.

## Fix 7: the export's face table

`measured_face_budgets` in `tools/acacia_art_export.js` is typed in, not measured. The page's own counts match it from
seedling to grown on seed 1, but mature, ancient, snag, shed and fallen differ by up to 10%. Please have the exporter
measure them from the page code, or drop the table (the check prints the real numbers). The blueprint snapshot can stay
for your own use; the game ports `treeShape`, not the snapshot.

**Not needed from you: speed.** The page takes 210 to 510 ms to make a grown tree (in Node, warm); the game's shapes
take 4.9 ms on average and 18 ms at most. The profile shows about 85% in buildStageMesh's own loops and the noise
(`hash3`, `vnoise3`), mostly the crown working out the same cells again for every overlapping cushion. Claude's port
makes it fast without changing a cube, and the check proves that. If you want the page faster for yourself: in the
camel crown loop (1146 to 1160), skip a cell already in `leafMap` before working out its noise; that changes nothing.

## Answers to your four questions

1. **Option 2 (the game draws each limb block from its stored cubes), not the kit.** Your 4 px limbs make a different
   shape in almost every block: 96 grown trees (24 seeds of each form) have 13,439 different limb blocks, and the count
   keeps climbing with every tree added. A kit of 28 to 36 pieces would change the approved look. So the limb block
   stores its 64 cubes as one 64-bit number, plus its bark tile (two tiles in 0 to 28 blocks a tree, the camel's twig
   mix). That is 240 to 350 blocks a tree, against 730 to 1,070 in the first remake. The game's block is one per kind
   and life (living, dead, burnt), with a small data box that never ticks. If the boxes prove too heavy, the fallback is
   to work the cubes out from the tree's own record (seed, form, age) on both sides; the plan's step measures it.
   Drawing: if each limb block hides its faces against its neighbours' cubes and the trunk, the limbs cost about what
   your page counts (2,470 to 3,110 faces a grown tree). If each block sees only its own cubes, it is about 25 to 35% more
   (3,170 to 4,030 grown, up to 4,390 ancient). Claude picks after measuring in the game.
2. **Static models: yes** for the root steps (6a), the umbrella's rim plate (6c), the wisp block (6d) and the inventory
   looks; **the ribs as paint** (6b); **no limb kit** (answer 1).
3. **Spawn weights** (umbrella A 70 / B 30, camel A 65 / B 35) and anything a player might tune go in the `tree_kind`
   JSONs. The shape's own numbers stay in the code ported from your page, so there is one source.
4. **The snapshot is not what the game needs;** it needs the page's code, `treeShape` (fix 1). Per-block cube masks need
   not be exported (the check works them out from the page).

## Questions for you (looks; my picks given, the check passes either way)

- **Q1.** When the trunk outgrows the sapling's four twigs, do they fall (my pick: real acacias shed their low shaded
  shoots, and the game makes them fallen branches), or grow on as the young tree's first limbs?
- **Q2.** The ancient tree's dead bough: does its end beyond 0.85 and its end forks fall on the day it dies (my pick: dead
  boughs break up from the tip), or does the whole dead bough stay until the tree dies?
- **Q3.** Leaves cleared round the nest: the game's 3 x 3 cells, 3 layers high (my pick, smallest), or the page's circle
  2 blocks round, 4 high?
- **Q4.** The fallen log: drawn solid, hollowed in the game only by termites or heart rot (my pick), with your hollow
  shown only in the cutaway?

## For the user, not for you (balance calls Claude raises later)

- **Termite food:** a dead V2 tree holds about a tenth (umbrella) to a sixth (camel) of today's dead wood. Snag: umbrella
  118 to 130 blocks, camel 162 to 175 (today 1,090 to 1,470 and 895 to 1,010). Fallen: umbrella 84 to 98, camel 106 to
  119 (today 610 to 930 and 420 to 510).
- **Hollow trunks:** the umbrella's trunk is 4 to 6 blocks a layer above its foot, and camel trunks are 7 to 13. Today's
  hollowing needs 9 or more and a radius of 1.9, so umbrellas would never go hollow.

## The numbers today (`node tools/acacia_reference/v2/check.js`, 2026-12-01)

| Fix | Today |
|---|---|
| 1, `treeShape(age)` | not in the page yet, so fixes 2 and 3 can only be compared stage to stage |
| 2, growing | stage to stage: sapling to young 16 to 49 cubes lost, young to mature 9 to 156, mature to grown 0 to 36, grown to ancient 21 to 134 |
| 3, dying | died grown: snag +1,049 to +1,585 cubes; died ancient: snag −524 to −2,494; shed +11 to +75 over its snag; fallen 84 to 119 blocks from a trunk of 45 to 91 |
| 4, floating | every tree has some: sapling and snag edge-only twigs, grown and ancient pieces under the crown, fallen umbrella logs held by edges |
| 5, nest | the game finds a nest cell on all 12; the page's anchor is on it on 0 of 12 (0.4 to 1.0 below) |
| weight | page 4,544 to 6,039 faces grown, 5,024 to 6,295 ancient (today's acacias 20,000 to 36,000) |

## After a fix

Commit the page as `references/workshop/acacias/acacia_9_stages_viewer.html` on `neon/studio` (your own and Gemini's
folders are not in git), note it under "Ready for Claude" in `docs/HANDOFF.md`, and run the check on it from
`C:\Ant Mod`. Claude then ports `treeShape` to Java and checks the port against the page cube for cube, on every
reference tree and every game day.
