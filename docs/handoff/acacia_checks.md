# The acacias: what the page must fix before the game can grow them (for Neon, 2026-11-30)

**ON PAUSE (the user, 2026-11-30): no need to work on these fixes now.** The user chose to keep today's trees and focus on new animals; this card is kept in case the remake comes back.

From Claude, step 1 of `docs/plans/acacia-remake.md` ("Neon's part" there). The game ports your final page's tree code
exactly (`references/workshop/acacias/savanna_complete_final_viewer.html`), so anything that must change is changed in
the page first and then ported. This card lists what the checks found in the page as it is now, and how to check your
fixes yourself.

## Check it yourself

From `C:\Ant Mod` (only reads your page, writes nothing):

```
node tools/acacia_reference/check.js <path to your page>
```

About a minute and a half for the 18 reference trees (umbrella and camel, forms A to C, seeds 1 to 3); one tree's report
each, then a summary that says, per fix, how many trees pass. `--trees camel_C_s1,umbrella_A_s1` checks only those;
`--days` also looks for floating pieces on every game day (slower); `--json <file>` keeps every number.

The script loads the page's code between these lines, so please keep them (or tell Claude when they change): from
`function mulberry32(` to the `REAL IN-GAME MARTIAL EAGLE EVALUATOR` comment, and from `function slicePoly(` to
`function buildScene(`. It also hooks a few lines inside `stampTree` (`const cfg = STAGE_CFG[stage];`, the leaf loop's
`if (lf.rim && !hasUp && !hasDn && isUmb) {` and wisp `crossPlane`, the thorn and pod lines, `makeVoxelGrid`'s first
line); if you change one of those, it stops and names the hook, and `tools/acacia_reference/harness.js` needs the new
line.

**How it reads a game day:** the game grows a tree one day at a time at normal speed: 27 days from age 0.06 to 1.0, then
100 days from grown (1.0) to ancient (1.25). Your page has only its nine stages, so for each day the script runs your
formulas at that day's age (`age`, `living`, and `old` going smoothly from 0 at grown to 1 at ancient), with the stage
name `grown` until the last day, which is your own `ancient`. If you give the page real in-between ages (for example a
`stampTree` that takes an age), tell Claude and the script will use them.

## What it found (all 18 trees fail each of the three fixes today)

### Fix 3, the biggest: wood is never lost or moved from one day to the next

The game's rule since 2026-10-18: a tree only lengthens and thickens; nothing it has grown disappears or moves (a
self-pruned twig may drop, and becomes a fallen branch on the ground). Stepped one day at a time:

- **Growing (27 days):** umbrella trees lose wood on 20 to 26 of the 27 days, 761 to 1,158 cubes (28 to 43 blocks of
  wood); camel trees on 21 to 27 days, 371 to 807 cubes gone (8 to 30 blocks) and 126 to 322 more redrawn in another
  grid. Day by day (umbrella A seed 1, camel B seed 1):
  - **while the trunk lengthens** (days 4 to 14): 15 to 54 trunk cubes lost every day: the top of the young trunk and the
    four sapling twigs with their pad are drawn at the moving tip (`stampTree`, the sapling branch with
    `reachLimit <= skel.trunkLen + 1.5`, and the last trunk point cut at `reachLimit`), so yesterday's top vanishes;
  - **the last ten days** (days 20 to 30): 5 to 80 crown cubes a day: each growing branch end is redrawn from points spaced
    along the part grown so far (`slicePoly` cuts at the reach limit, `poly` spaces its spheres by the cut length, and
    `line`'s steps change with the moving end), and thin branches switch from lines to spheres when `r * S` passes 0.72;
  - **roots:** 3 to 52 cubes, the roots scaled outward by `rootF` as the tree grows;
  - **camel trunk:** 16 to 55 cubes a day move between the 1-block core and the 1/2 grid (`rad >= 0.65` picks the grid by
    today's thickness).
- **Grown to ancient (100 days):** with `old` rising, wood moves every day (umbrella 7,490 to 10,223 cubes over the 100
  days, camel 8,362 to 12,744: `slicePoly`'s and the pads' `x1.08` spread and `0.9` rise), and on the ancient day
  3,242 to 5,192 cubes change bark at once (the grey bark and the dead first bough switch on by the stage's name).
- **Death:** the snag has 41 to 55 blocks (umbrella) and 33 to 46 (camel) of wood the grown tree never had (`old` 0.2
  pushes wood out and up), and the snag is drawn from the grown tree, so an ancient tree that dies loses 191 to 277
  blocks of its wood: what it grew in its 100 ancient days goes too, besides the twigs a snag drops.

**What passing looks like:** "growing loses no wood: 18 of 18 pass" for both parts, and "dying moves no wood: 18 of
18". Ideas (yours to pick): give every point of the grown tree its fixed place on its branch and let it appear once the
tree's reach passes it, its radius only growing; pick lines or spheres, and the camel's grid, by the grown tree's radius
(not today's); roots grown by path distance like branches instead of scaled; the sapling twigs left where they grew
(they become low twigs, or drop as fallen branches) instead of riding up; `old` only thickening and lengthening; the
dead stages drawn from the age the tree died at, with no `old` push.

### Fix 1: nothing floating

- **Shed:** every tree leaves wood in the air, 79 to 346 cubes (pieces up to 100 to 133 cubes, at y 10.7 to 20.7).
- **Fallen:** a lump of 7 to 46 cubes at y 4.7 to 5.0 in 16 of the 18 trees.
- **Grown:** umbrella trees have 14 to 31 twig pieces held to the tree only along an edge and, over the 9 trees, 66
  pieces truly apart (1 to 31 cubes, y 11.7 to 19.7), 268 to 704 cubes a tree in all; camel trees 8 to 19 held by an edge and 8 apart
  (1 to 5 cubes). Snag: 9 small pieces apart on the umbrellas, 12 on the camels.
- **Leaves:** camel C (and a few other camel trees) has a leaf cloud with no wood within about a block: up to 211 cells
  young, 286 mature, 350 grown, 421 ancient. The umbrellas have lone leaf cells at the crown's edge (2 to 25 a tree).

**What passing looks like:** "nothing floating at the stages: 18 of 18" (wood touching wood over a face counts as held;
an edge or a corner does not).

### Fix 2: the nest as code

Measured round two spots at grown and ancient: the export's goblet anchor (`acacia_shapes_viewer.json.gz`) and the
page's own eyrie spot (its scene puts the nest on the first bough's third point).

- **The goblet anchor:** on the umbrellas it sits on the fork (5 to 6 boughs start within 1.5 blocks, wood under it) but
  the central shoot runs up through it (1.4 to 2.9 blocks of wood within 0.6 above it) and the game's nest room (1.7
  round, 0.35 to 3.2 above) holds 2.7 to 11.3 blocks of wood (10 to 17 on ancient trees). On camel C, 2 of the 3
  anchors have no wood under them at all and no bough near (in the air); the other camels have up to 19 blocks of wood
  in the room.
- **The page's own spot** sits on a bough, not a fork, with 0.3 to 9.4 blocks of wood in the room.
- Leaves 1.2 to 3.2 above the spots: none (good). Leaves higher up are fine: the game's eagle flies in sideways along a
  lane to open sky, which Claude checks in Java (`NestLane`) once the shape is ported.

**What passing looks like:** "a nest spot with wood under it and room round it ... grown: 18 of 18" for the goblet
anchor, which should become the page's own nest spot (please give it as part of the tree, for example
`skel.eyrie = { anchor, ... }`, so the export and the game read the same thing). Keep the skeleton's random draws when
you drop the central shoot, so `fallAz` and the rest stay the same.

## After a fix

Commit the page to `references/workshop/acacias/` (your own folder is not in git) and note it in `docs/HANDOFF.md`.
Claude then re-dumps the reference (`node tools/acacia_reference/dump.js <page>`; the files carry the page's hash) and
ports the change.
