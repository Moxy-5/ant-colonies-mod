# Tree holes (planned 2026-12-09; the hole's look approved by the user, "that looks perfect")

## Why

- **The bees:** the user designed the wild hives to live in tree holes, but never sees one. A hive goes into a hollow
  only in a baobab or an ancient acacia, and those are rare: the bees' stage 7 flight over about 204,000 square blocks
  of new land laid 10 hanging combs and 1 hollow (`docs/plans/honey-bees-game.md`, "Stage 7, as built").
- **The moth:** the death's-head hawk moth clings to bark by day, and the user found it "doesn't blend in" and that a
  player cannot tell it is resting. The user's own picture: it goes "somewhere dark like in a tree". Real hawk moths
  rest in foliage or on bark; some moths do shelter in tree holes. Fun first: a hole it crawls into at dawn, and bursts
  out of squeaking when a player comes near, reads well in play.
- **The ecosystem in a tree (the user, 2026-12-09):** "the idea behind having the insects live in the tree is when a
  player cuts them down they feel bad there destroying the ecosystem lol". An old tree is a home: cutting it down
  takes the bees' hive and the moth's roost with it.
- **Later animals:** hornbills (on `docs/LIVING-THINGS.md`), owls, bats, genets all nest in real tree holes.
- The new acacias have no hollows ("lets just turn off the hollowing for now", the user, 2026-12-01): their trunks are
  too thin to carve a real hollow inside. A hole as its own block needs no carving.

## The look (built 2026-12-09, `claude/tree-hole-look`; the user: "Yes, make the page")

`python tools/tree_hole.py` writes `references/tree_hole_look.html` (the artifact "Tree Hole Look"): the hole in the
game's own ancient umbrella and camel thorns (the trunk rings' dump) and a baobab (`TreeShapeExport`, saved in
`references/tree_hole/baobabs.json`), cameras from the ground, close, from the side, peering in and the whole tree,
and Neon's closed bee hollow in the same two blocks. Every number is my pick, fun first, inspired by real holes:

- **Two blocks tall, facing out** (the bee hollow's two blocks, so a swarm can move in and turn it into the bee hollow).
- **An almond opening** 8 px wide, 18 tall, rounded at the foot, pointed at the top (a rot hole where a branch broke
  off follows the grain).
- **A rolled lip** of healing bark, smoother and paler than the bark (its own paint for each tree), 1.5 px proud at
  the rim and 0.75 on its outer roll; 2 px wide at the sides, 1 at the top and bottom (healing wood grows fastest at a
  wound's sides).
- **Depth:** bark 2.5 px thick, the tunnel through it lined with rotten heartwood, then a chamber the bee hollow's size
  painted darker toward the back (the game lights a block's inside as brightly as its outside).
- **Under it:** a streak with three beads, amber gum on an acacia (acacias ooze gum from a wound; a dark wet streak was
  invisible on their dark bark), dark wet sap on a baobab.
- **Crumbs** of rotten wood on the sill.
- **The bark** is the trunk's own (a texture variable `bark` the game fills from the trunk block it sits in).
- The models are in the game's format (two blocks, south-facing, cutout): 84 + 85 elements, 425 faces in all.

## A hive in the hole (the user's call, 2026-12-09)

The user, on the first page's "Bees moved in" (Neon's closed bee hollow, its narrow slit in bark): "why when the bees move
in it closes to a small hole I feel like it doesnt make sense for bees to make wood themselves and I think it will look
really good with just the hive in the hole". (Neon's slit stands for bee glue, a resin bees gather from plants, but it
is drawn in bark, so it reads as wood.) So a hive in a tree hole leaves the hole as it is and hangs its combs inside:

- **Neon's own combs** (`cavity_beehive_acacia_<stage>`: every part but its bark, walls and cut rim) hang in the hole's
  chamber, edge on to the opening, as Neon made them (its chamber is the hole's: walls 2.58 px against 2.5); the bee
  glue they hang from raised 0.4 px to the hole's ceiling. Through the opening you see the honey, brood and pollen.
- **No crumbs** on the sill with a hive in it (bees carry rubbish out); the gum stays (it is the tree's).
- **The page** (`tools/tree_hole.py`): Empty hole, Young hive (Neon's stage 3), Mature hive (stage 6), Old empty comb
  (abandoned), and six worker bees placed by hand on the sill, the lip and the comb edges (the game's own bees will
  sit and fly there in the game step). Hole with a hive: 104 + 112 elements (mature).
- **In the game (my pick, for the game step):** this replaces the closed bee hollow's look; the rest of the hive's
  rules stay. Shears cannot reach the combs through the hole (too deep); breaking the lip opens it wide as today
  (Neon's opened hollow), then the harvest is as now. The guard bees' slots move from Neon's wax apron to the sill
  and the lip.

## The plan into the game (2026-12-09; the user: "yes lets plan it", "make sure the bees guard the open hole")

A first step that fixes a bug on its own, then five steps and a check, each built and tested on its own branch, offline
first where it has a look. Every number is my pick unless said; the user is asked only where marked. Mapped from the
code first (the bees' hollow and the trees, two readers), then checked by a critic against the code (2026-12-09); the
line numbers below are from that day.

### How it fits what is there

- **One hole block.** A hole is two blocks, `tree_hole` (lower and upper, facing out), in place of two trunk blocks.
  It is a hole, not a hive: the bees' hollow (`CavityHiveBlock`) stays the hive, and its closed look becomes this hole
  with combs inside (step 3). A swarm moving in swaps the hole's two blocks for the hollow's; bees leaving leave an old
  empty comb in it (a home for the next swarm), as now. (Weighed and left: the empty hole as a comb-less stage of the
  hollow. Fewer swaps, but the hive code would carry a hive with no bees, and later tenants, owls and hornbills, would
  live in a "hive".)
- **The holes' own list, kept by the block itself.** A saved list of every empty hole (`tree/TreeHoles`: where, which
  way), written by the block when it is put and when it goes (as the hive book is by the hive's blocks, `HiveBook`
  lines 93-124), so it can never drift from the world: a player breaking one, a blast, `/setblock`, a swarm moving in.
  New land's holes join it when their tree joins the tree book (chunks being made run no block code). The tree's own
  record keeps only how many holes it has opened. The bees and the moth ask this list; nothing searches the world.
- **Where a hole can go is one pure rule,** `TreeHoles.sites(shape, kind, age, seed)`: the same answer in new land,
  in the daily update, from the command and in tests. It is the bees' hollow rule of today (`WildHives.hollows`, lines
  367-404, 83-85: whole wood under, over and on both sides of both blocks, 6 open cells in front so a hole never faces
  into another trunk or a baobab's hollow core), at the heights below. The bees' hollows use it too, so the two rules
  become one.
- **Holes at all heights, 4 blocks up and over (the user's call, 2026-12-09: "Lets just have the holes vary ... just
  make it so the minimum height is 4 blocks and up"):** a hole's lower block 4 or more above the tree's foot, picked
  among the places that fit by the tree's own dice, so holes vary from tree to tree; a tree with no place that fits
  tries again at its next daily update (its trunk grows). (I had picked eye level so a player could look in and the
  moth's and bees' alarms would reach the ground; the user: it does not matter, the point is that a tree is a home.)
- **The tree draws round it.** Growth never touches a block that is not the tree's own (`TreePlacer.grow`, lines
  992-994 and 1257-1259), so a hole lives through growth, death and fire as it is. What is new: an empty hole whose
  front the trunk's next shape fills (the trunk thickens about a third from grown to ancient, `AcaciaTree.girthAt`)
  heals over (trunk back in) and the tree opens one anew where a place fits; a hive's hole keeps its front clear (bees
  keep their door open).
- **The bark and the paint come from the trunk.** The bees' hollow already draws its bark from the trunk block above or
  below it in its drawing code (`client/bee/HiveWallModel.trunkBark`, lines 127-136; no saved data). That finder moves
  into one shared place, `client/TrunkLook`, which also picks the hole's paint (umbrella thorn, camel thorn, baobab,
  dead silver or charred black) from the trunk block, reading one trunk block for both halves so they never disagree
  (a lightning scar chars only one column). A hole goes silver when its tree dies and black when it burns, with no
  rule of its own.
- **Every placing of a hole hushes the trunk's cut marks** (`TrunkCuts.hush`): taking trunk away marks the trunk round
  it cut (`AcaciaTrunkBlock.onRemove`, line 129) and would show rings round every hole.

### Step 0: a hive falls with its tree (BUGS 626, on its own; the user: "start step 0")

- **One rule where a tree's blocks are taken away:** a hollow (and later a hole) standing in a cell the tree had as
  standing trunk goes when the tree's next shape no longer has trunk there. In sight that is the fall's letting go
  (`TreeFall.letGo`); out of sight the daily placing (`Forest.place`, line 1274); the baobab's slump and heap the same.
  This also catches the wild hollows old worlds already have, which no list knows.
- **The bees first:** a hive there leaves whole as from a fire near (`HiveSwarming`'s leaving: the swarm flies to a
  new home, the comb's record cleared with its blocks).
- **Tests** (`trees`, `bees`): a hollow in a felled tree goes with it and its swarm leaves (the old code leaves it in
  the air); the same out of sight.
- **As built (2026-12-09, `claude/tree-hole-look`):** one judge, `TreePlacer.housedIn` (a hollow standing where the
  tree's shape had wood), asked by the three places that take a tree's wood away (`TreeFall.letGo` in sight,
  `TreePlacer.grow` out of sight and when what comes is not standing wood, `TreePlacer.remove`); `TreePlacer.houseGone`
  hands it to `HiveSwarming.felled`: the colony leaves whole straight to a new home (`Why.FELLED`: no cluster on a tree
  coming down), the comb goes with the wood. The tree holes of step 1 on will join the same judge. Tests
  `WildHiveTests.aHollowGoesWithItsTreeWhenItFallsOutOfSight`, `aHollowGoesWithItsTreeAsItFallsInSight` (`bees`; both
  fail with the fix off).

### Step 1: the hole as a block

- **Offline first:** `python tools/tree_hole.py game` writes the game's files from the page's geometry: the two models
  (`tree_hole_lower`, `tree_hole_upper`, cutout), the block states, and one paint sheet a look (`tree_hole_umbrella`,
  `_camel`, `_baobab`, `_dead`, `_charred`, every part of the paint on one small picture so a look swaps as one). The
  page gains the dead and charred looks (my picks: the lip silver-grey as dead bark; black with a brown inside when
  burnt), checked there first.
- **`block/hole/TreeHoleBlock`:** facing and half; the halves go together; no saved data of its own; a full block to
  walk into and for routes; lets light through, so its inside is drawn lit. **Not** in the `tree_wood` tag (a bracket
  fungus would grow in its mouth, `BracketFungusBlock.holdsOn` line 145, and the moth would cling to its front); the
  ground finder names it as tree instead. Breaking it gives nothing.
- **Swapping a hole for a hollow and back** goes through one helper that sets both halves without the halves' pairing
  check firing in between (each half drops to air when its partner is not its own kind, `HiveBlock.updateShape` lines
  96-111), so no half is ever lost.
- **`tree/TreeHoles`** (the list), **`client/TrunkLook`** (above; `HiveWallModel` reads it).
- **Command:** `/antcolonies trees hole [facing] [force]` puts one in the trunk looked at where the rule fits.
- **Tests** (`trees`): the halves go together; the swap keeps both halves; the list follows placing and breaking; no
  cut marks round a hole; a JUnit check that every state has a model and every paint a sheet.
- **How the user will test:** look at an old acacia's trunk, `/antcolonies trees hole`; the same on a camel thorn, a
  baobab, a dead tree (`/antcolonies trees kill`) and a burnt one.
- **As built (2026-12-09, `claude/tree-hole-block`; the user: "When your done with step 0 you can go to step 1"):**
  - **The files:** `python tools/tree_hole.py game` writes the two models from the page's own geometry (84 + 85
    elements, 425 faces, cut out), the block states (facing and half, the front south and turned) and the paint as
    **one folder a look** (`textures/block/tree_hole/<look>/<part>.png`, 12 parts; `umbrella`, `camel`, `baobab`,
    `dead`, `charred`), not one sheet (changed from the plan, my pick: the drawing swaps a look's folder as one by
    name, so the models stay the page's own, no picture places moved and nothing bleeding at a sheet's tile edges).
  - **The page** has a row "The tree: Living, Dead, Burnt" (a baobab has no dead: it falls to fibre). Dead: the lip
    weathered silver-grey with the dead bark, the gum faded; burnt: the lip and its gum black as the bark, the inside
    scorched brown under a black rim, ash on the sill, a soot streak (my picks, checked on the page; the burnt inside
    lightened once, as it first read as a black blot).
  - **The block:** `block/hole/TreeHoleBlock` (`registry/TreeHoleBlocks`, `antcolonies:tree_hole`; an axe's, the trunk's
    hardness, nothing dropped, no item); `TreeHoleBlock.setPair` puts both halves at once, the pairing checks after.
  - **The list and the rule:** `tree/TreeHoles` (the list kept by the block; the rule `fits(Cells, ...)`, which
    `WildHives.hollows` now reads too, its `FRONT` of 6 moved there, so the two rules are one; `put` hushes the cut
    marks; `goes` takes a hole away with its wood; `near` for steps 4 and 5).
  - **The drawing:** `client/TrunkLook` (the trunk read once for both halves: its bark and its look; the face swap moved
    there from `client/bee/HiveWallModel`, whose hollows now read one trunk block for both halves too) and
    `client/TreeHoleModel`.
  - **Where a hole counts as tree:** the raids' ground finder (`RaidGround`), a fallen log's rest (`TreePlacer.isTreeOwn`)
    and a limb's fall (`Forest.openBetween`). Step 0's judge takes a hole with its wood (`TreePlacer.housedIn`,
    `houseGone` hands it to `TreeHoles.goes`).
  - **Command:** `/antcolonies trees hole [facing] [force]`: the block looked at as the hole's upper block, else as its
    lower; facing out of the side looked at unless given.
  - **Tests:** `TreeHoleTests` (`trees`, 5: put whole, listed, nothing cut; the halves go together; the swap with a
    bee hollow both ways; gone with its tree out of sight, kept while it stands dead; gone as it falls in sight) and
    `TreeHoleModelsTest` (JUnit: every state's line and turn, every picture, every look's 12 parts).

### Step 2: holes in the trees

- **When:** a living new acacia whose heart rot reaches its hollow stage (day 16, `HeartRot.HOLLOW_FROM`) opens one
  hole (real: a rot hole opens where the rotten core meets a wound); a camel thorn, with its thick trunk, a second
  after a while. A living baobab once its core is hollow (age 1.1 on) has 1 to 3. Dead standing trees keep theirs.
  The broken boughs' stubs are at the fork in limb cubes, so they give none.
- **New land:** the tree's holes are laid with it, before its wild hive is rolled (`GiantTreePiece` lines 226-236), the
  rot roll worked out from the tree's seed as the tree book will roll it later (`HeartRot.newLand`: its dice come from
  the seed alone), so the hive can take a hole. A dead standing tree of new land has one one time in 2 (snags are full
  of holes); a fallen one none.
- **Old worlds:** trees already past day 16 open theirs only out of sight, as growth catches up (`Forest`, line 889),
  not all at once in front of a player.
- **The search for a place** is kept per shape age, so a rotted tree with no place does not search again every day.
- **Command:** `/antcolonies trees holes`: the holes near, and who is in them.
- **Balance, measured in a JUnit beside `AcaciaBalanceTest` (targets first, numbers after):** over a square kilometre
  of new land after the wild hives took theirs, (a) a free hole within the moth's reach of 2 random spots in 3, (b)
  most wild hives in holes, (c) about as many hives as today. My estimate from the maps (about 95 grown, 16 ancient and
  43 dead acacias and 17 baobabs a square kilometre; big trees 70 to 83 blocks apart): about 50 trees with holes,
  which only gives a hole within 64 blocks about half the time, before the bees take any. So the numbers to set by the
  measuring are: holes a camel thorn and a baobab, the dead trees' share, and the hives' share of holes (step 4).
- **Tests** (`trees`): a rotting tree opens its hole on day 16 and keeps it through 30 days of growth; an empty hole
  the trunk grows over heals and one opens anew; a dead tree keeps it silver; a fall takes it; new land's old trees
  hold holes where the pure rule says.

- **As built (2026-12-09, `claude/tree-hole-trees`; the user: "perfect start step 2"):**
  - **Where:** `TreeHoles.places(shape)`: every place the shared rule fits in a tree's shape, the lower block 4 or more
    up, no top, kept per shape (a tree with no place searches again only when its shape changes, `Forest.Tree.holeSearched`,
    not saved). The bees' hollows read the same list (`WildHives.hollows` gone: one height rule).
  - **How many:** `TreeHoles.wanted`: a living new acacia 1 from rot day 16, a camel thorn 2 from rot day 32 (my pick);
    a grown baobab 1 to 3 by its seed (changed from age 1.1 after measuring, below); dead trees open none (they keep
    theirs). The tree's record keeps `holes`, how many it has opened (saved). The tree's own dice pick among the free
    places (`TreeHoles.next`; two holes never touch, side, corner, over or under: first kept more than 2 apart, which left no
    camel thorn room for a second, its trunk about 3 wide).
  - **Opening:** in the book's daily update a living tree whose shape is up to date (or has just been brought up to
    date, so the rot's day 16 shape and its hole come the same day) and out of every player's sight, due more than it
    has, opens its next place where the world still fits and no hole or hollow touches it (`TreeHoles.free`, `open`).
    An old world's trees past day 16 open theirs the same way, out of sight.
  - **Healing dropped (changed from the plan, my pick, fewer rules):** nothing the tree grows goes into the 2 cells
    straight out from a hole's or a hollow's mouth (`TreePlacer.beforeAMouth`), so a mouth is never grown over and the
    trunk thickens round it (as real healing bark rolls round an old wound). One rule for holes and hives, no
    heal-and-reopen.
  - **New land:** `TreeHoles.lay` in `GiantTreePiece.putDown`, before the hive: the count from the tree's seed (heart
    rot's new-land dice as one pure `HeartRot.newLandRotDays`), a dead standing tree one (changed from one in 2 after
    measuring), a log none; the holes go on a saved waiting list (`TreeHoles.second`, as `HiveBook.laid`) and onto the
    list once their land is ready; the tree's record takes the count when it joins the book. A new-land hive's hollow
    goes into the tree's first hole when it has one (a tree with a hole is a hollow's tree at any age), else anywhere
    the rule fits as before (`WildHives.planned`), so the two never meet.
  - **Command:** `/antcolonies trees holes` (the holes near, all "empty" until steps 4 and 5; the nearest big tree's
    holes opened and due); `/antcolonies trees holes open` opens a due hole now, in sight, for testing.
  - **Balance (`TreeHoleBalanceTest`, `build/tree_hole_balance.txt` in the JUnit game folder):** with the plan's numbers
    only 9% of new land's big trees had a hole (a free hole within 64 blocks of 13% of spots): an umbrella thorn's thin
    trunk has room for one only when ancient, and a baobab waited for 1.1. With every grown baobab 1 to 3 and every
    dead standing tree one (my picks): 17% of big trees (most camel thorns and baobabs, 18 of 315 umbrella thorns),
    0.23 holes a big tree, the lower block 6.3 up on average, 31 free holes a square km, a free hole within 64 blocks of
    33% of spots and within 112 of 71%: **the moth's reach for step 5 is 112**. Hives: 130 of 500 big trees, 30
    hollows, 24 in the tree's hole (b, most hives in holes, is step 4's to set); as many hives as before (c).
  - **Tests** (`TreeHoleTests`, `trees`): `aRottingTreeOpensItsHoleOnDay16AndKeepsIt` (not on day 15; where the pure rule
    picks; the camel thorn's second on rot day 32; 30 days of growth on both there, their mouths clear),
    `theTreeGrowsNothingOverAHolesMouth`,
    `newLandLaysATreesHolesWhereThePureRuleSays` (the camel thorn's holes laid and listed, a baobab's 1 to 3 apart, a
    snag's one, a log's none, the hive in the first hole, the book's count), `aTreeOpensItsHoleOnlyOutOfSight`;
    `TreeGrowthTests`' count of a tree's blocks takes a hole as the tree's (a baobab grown up opens one).
  - **The full run** (due after steps 0 to 2; 6 servers, 41 minutes; BUGS 627): 20 required tests failed beside others,
    none the step's doing (each a listed flake with the same message, or new flakes 628 to 632 in code it did not touch;
    the one in its own code, `aNewAcaciaDiesWithersShedsAndLies`, passed alone 3 of 3 and in both `trees` runs).

### Step 3: the hive in the hole, and its guards

- **The hollow's closed look is the hole with the combs inside,** at every stage (1, 3, 5, 6, 7, raided, abandoned),
  acacia and baobab: written by `tools/tree_hole.py game` from Neon's opened models' combs, as on the page. Broken into
  (opened), it is Neon's as today. Neon's closed models stay unused; a note for Neon in `docs/HANDOFF.md`.
- **The guards on the open hole (the user's ask):** new places for the bees on a closed hollow, worked out by the tool
  from the hole's shape (`beehive/hole_slots.json`; Neon's `curtain_slots.json` untouched): standing on the sill facing
  out, on the lip round the opening, a few just inside the mouth; as many a stage as Neon's apron has today (7, 11,
  12, 12, 25, 8, none abandoned). At stage 7, about to swarm, the extra bees hang as a beard on the bark under the
  hole (real: a crowded hive's bees beard out of the door before swarming). Three to six more on the comb edges seen
  through the mouth. Shown on the page from the same file first.
- **One answer for "where the bees sit on a hollow":** `HiveSlots.apron(stage, opened)` gives the hole's places when
  closed and Neon's apron when opened, and every user goes through it: `HiveSlots.cavity`, `HiveSlots.launchers`
  (line 182), `HoneyBeeEntity.hiveSlot` (line 445) and the moth's `hiveLanding` (line 1513). So the baked wall, the
  crawlers, the live guards (2, on the sill, fanning at the mouth 11:00 to 16:00), the warning (20 off the sill and
  lip) and the eruption all use the hole. `HiveDefence.middle` moves to the mouth's middle when closed.
- **Tests** (`bees`): the guards sit on the sill and lip; the closed slot counts (`HiveModelsTest`); the defence starts
  at the mouth; the harvest, smoke and queen tests as they are.
- **As built (2026-12-09, `claude/tree-hole-hive`; the user: "start step 3"):**
  - **The models:** `python tools/tree_hole.py game` writes `cavity_beehive_<wood>_hole_<stage>_<half>` for both woods
    and all 7 stages (the hole without crumbs and Neon's opened combs, the acacia's carrying the umbrella thorn's bark
    and paint, the baobab's its own), rewrites the `opened=false` lines of Neon's two state files in place (run it after
    Neon's `beehive_export.py`, noted in `docs/HANDOFF.md`) and points the items at the mature hole's upper block.
  - **The drawing:** one place dresses a hole for its trunk, `client/TrunkLook.dress` (its bark for the trunk's, its
    paint for the trunk look's: dead silver, burnt black), used by the empty hole (`TreeHoleModel`) and the hollow
    (`HiveWallModel`), so a hive in a dead or burnt tree's hole goes silver or black with it.
  - **The bees' places** (`beehive/hole_slots.json`, from the same tool; shown on the page, its new "About to swarm"
    button): 12 places round the hole (2 guards on the sill looking out, 7 on the lip's crest, one climbing onto the
    sill, 3 just inside the mouth), a beard of 13 on the bark under the hole at stage 7 (two layers, beside and over
    the gum), and Neon's own comb bees nearest the mouth and in line with it. **Fewer than planned (my pick, by the
    page):** a bee is about 4 px long, so Neon's apron counts (7 to 12) round an opening 8 px wide hid the combs: a
    stage takes 4, 6, 7, 8, 8 and 6 of the 12 (stage 1 to raided; none abandoned) and 1 to 3 comb bees (a mature hive 11
    in all, about to swarm 24). Launch order: beard, lip, sill, mouth, combs (the mouth's and the combs' are kept when
    smoked).
  - **One answer for where the bees sit** (`bee/HiveSlots`): `cavity(stage, opened)` (the wall, the crawlers) is the
    hole's when closed; `perches(stage, opened, guard)` for the real bees (a guard on the sill, others the sill or the
    lip; opened, Neon's apron); `launchers` pour out of the hole (closed) or over the apron (opened); `wayIn` for the
    moth's honey raid (closed: lands on the sill's front, crawls up onto it and in at the door; its look in the hole is
    step 5's); `mouth()` and `place` for `HiveDefence.middle`, now the opening's middle on the bark when closed.
  - **Kept as it was:** shears reach only an opened hollow's combs (`HiveHarvest.reachable`), so a closed one is broken
    into first, as planned; smoke, the queen and swarming untouched.
  - **Tests:** `HiveModelsTest.aClosedHollowsBeesSitRoundItsHole` (JUnit: counts a stage, the sill, the lip, the beard,
    inside, launch order, the state lines, the mouth, the way in); `HoneyBeeTests.aHollowsGuardsStandOnItsHolesSillAndItsBeesGoWithIt`
    (was `...SitOnItsApron...`: each guard within 0.15 of a sill place); `HiveDefenceTests.aClosedHollowsAlarmIsFeltFromItsHolesMouth`
    (the middle on the bark, the swarm's size, a player 2.2 blocks in front warned); the moth's
    `aMothStungToDeathInAHollowFallsOutAndLies` passes on the new way in. `bees` on 4 servers (the user's ask): all
    passed but `breakingIntoAHollowShowsItsQueen` (BUGS 611, failed alone 1 of 3, as before).

### Step 4: the bees move into holes

- **Homes:** a swarm takes an empty old comb first, then an empty tree hole, then a limb (real: scout bees choose a
  closed cavity, one with old comb most of all). Its new home must still be 100 blocks from every living hive and at
  most 120 from its old one (`HiveHomes`, lines 30 and 112), so about half find a hole; the rest hang from a limb.
  Moving in swaps the hole for the hollow at the young stage (step 1's helper); the calm swarm flies to the mouth
  (`HiveSwarming.landingPoint`, `found`).
- **New land:** a tree with a free hole gets its wild hive try in the hole, a tree with none a hanging comb, the odds
  of each set by step 2's measuring so most hives are in holes and enough holes stay free for moths
  (`WildHiveBalanceTest`).
- **Tests** (`bees`): a swarm moves into an empty hole and both halves are the hollow; old comb beats a hole beats a
  limb.

#### Step 4, as built (2026-12-09, `claude/tree-hole-swarms-a58bf1`)

- **The homes** (`bee/HiveHomes.home`): the nearest empty old comb in reach, else the nearest empty tree hole in reach
  (from the holes' own list, `TreeHoles.near`, never a world search; a hole up to 40 blocks over or under counts by its
  distance across, `HOLE_ABOVE`, my pick), else a limb as before; each still 40 to 120 across from its old hive and 100
  from every living hive. `HiveHomes.emptyHole` (a hole's upper block on the list) and `hollowIn` (the young hollow a
  swarm makes of it: a baobab's in a baobab's trunk, else an acacia's, facing out as the hole did, `stage_1` with no
  comb) are the one answer for both.
- **Moving in** (`bee/HiveSwarming.found`): the hole's two blocks swapped for the hollow's in one go
  (`TreeHoleBlock.setPair`), so the hole leaves the list by itself (`TreeHoleBlock.onRemove`); the page starts with no
  comb and the swarm's bees. Seen, the swarm comes down at the hole's mouth on the bark (`HiveSwarming.landingPoint`:
  `HiveSlots.mouth()` placed for the hollow it will be), lands with the wall thinned, then full; unseen, by the sums at
  once. Leaving bees still leave the hollow as an empty old comb (step 0's rule: a later swarm takes it first).
- **The trunk reader shared** (`tree/TreeHoles.trunk`): which trunk a hole or a hollow sits in (the block over it, else
  two under), used by the drawing (`client/TrunkLook.of`) and by `hollowIn`.
- **New land, the hive's hollow only in the tree's first hole** (it was anywhere the hollow rule fitted, so a tree could
  have both a hole and a hollow beside it): `WildHives.site(..., holes)` takes the first of `TreeHoles.newLand`'s places
  as the hollow's only place, and puts it into the hole's blocks (`WildHives.put`: each half full wood or the tree's
  own hole half, swapped with `setPair`); a tree with no hole gets a hanging comb or nothing. `GiantTreePiece` and
  `HiveCommands.wild` pass the tree's holes (`TreeHoles.listed`, the places with an empty hole on the list, for a tree
  already standing).
- **The odds, measured** (`TreeHoleBalanceTest.land`: 16.8 square km of new land's big trees, 2,916 trees at 171 a
  square km on a jittered grid, the hives kept 100 apart in a random order, a hive taken away leaving its hole free, 3,000
  random spots): **my picks** `WildHives.HOLE_ONE_IN = 1` (every big living tree with a hole tries a hive in it),
  `ONE_IN = 5` (one with none hangs a comb one time in 5; stage 7's was 2 for every tree), the fig's `FIG_ONE_IN = 2`
  kept. Measured, old odds against new: living wild hives in holes 24% to **59%**; living hives 26.6 to **23.0** a square
  km (one every 208 blocks, 14% fewer); empty old combs 137 to 108; free holes 38.3 to **29.0** a square km; a free hole
  within 64 / 96 / 112 / 128 blocks of 33/59/70/80% of spots to **28/50/61/70%**. Tried and dropped: hanging 1 in 4 (56%
  in holes) or 1 in 6 (64%, 22.4 a square km); a second hole in every baobab (free holes 40 a square km but within 112
  only 66%: a baobab's holes stand together, and what counts is how many trees have a free hole, not how many holes).
- **What fits and what does not:** most hives are in holes (target b) and about as many hives as before (c, 14% fewer).
  The moth's target (a) does not fit at step 2's reach of 112: a free hole within 112 of 61% of spots, under 2 in 3,
  because every hole tree now tries a hive first; **at 128 it is 70%**. My pick for step 5: the moth's reach 128 (a moth
  flies that in under 20 s). The other way, fewer hives in holes, goes against target (b).
- **A fix found on the way:** a new-land hollow too near a living hive (`HiveBook.takeIn`) was taken away as a comb is,
  leaving two blocks of air in the trunk; it now leaves its tree hole empty, on the list (`TreeHoles.put`), a home for a
  later swarm or a moth.
- **Old comb cut out of a hollow leaves the hole** (the user's call, 2026-12-09: "Yes, leave a hole"): shears on an empty
  or raided hollow's old wax (`HiveHarvest.cutDown`) now leave an empty tree hole facing as the hollow did, through the
  same swap (`TreeHoles.put`: both halves at once, the trunk round it given no cut marks), back on the holes' list, a
  home for a later swarm or a moth; with no trunk holding it (a hollow put down in the open), air as before. It filled
  the two blocks with the trunk's wood before. Test: `HiveHarvestTests.anAbandonedHiveGivesWaxAndStaysCalm` (the hole
  both halves facing south, listed, no page or old comb left, the trunk over and under it untouched, the home finder
  takes it).
- **Commands:** `/antcolonies trees holes` also lists the hollows within 64 blocks (bees and their comb, or an empty old
  comb); `/antcolonies hive wild` puts a tree's hive in its hole, and says when one too near was taken away and its hole
  left empty.
- **Tests:** `HiveSwarmTests.aSwarmMovesIntoAnEmptyTreeHole` (seen: the home finder takes the hole, the swarm comes down
  at its mouth on the north face, both halves become the young acacia hollow, off the list, the page with the swarm's
  6,600 bees and no comb) and `anOldCombBeatsATreeHoleBeatsALimb` (an old comb 20 across beats a hole 17 across, which
  beats a crown's free limb; unseen, a baobab's hole becomes a baobab's hollow); their hive in the arena's middle,
  searching 12 to 22 out, so no neighbouring arena's hole or comb is in reach. `WildHiveTests.oneTooNearALivingHiveIsTakenAway`
  now also takes away a hollow too near and checks its hole is left empty and listed. JUnit: `TreeHoleBalanceTest`
  (a new-land hollow only in its tree's first hole; the land's numbers above, asserted: over half in holes, over 20 a
  square km, a free hole within 128 of 65% and within 112 of 55% of spots), `WildHiveBalanceTest` with the holes.
  On 4 servers (the user's ask): `bees` 54 of 54 and `trees` 47 of 47 passed, no flakes.
- **BUGS 611 found and fixed on the way** (the `bees` run after the cut-out change: `aSwarmMovesIntoAnEmptyTreeHole`,
  `aClosedHollowsAlarmIsFeltFromItsHolesMouth` and `breakingIntoAHollowShowsItsQueen` failed, arenas 9 to 12 million
  blocks out): a hive's places (the mouth, the bees' spots, the queen's perch) were added to its block position in float
  sums, which round to whole blocks that far out; now in double, checked offline 12 million blocks out
  (`HiveModelsTest`).
- **No film** (the user's standing rule); the swarm flying into a hole can be filmed with `tools/film/hive_swarm_frames.film`'s
  set-up once the user says.

### Step 5: the moth in the holes

- **Its day roost:** at 4:30 to the nearest free hole within its reach (112, set by step 2's measuring: a free hole within
  112 blocks of 2 spots in 3; bark stays 32; **step 4 measured 61% at 112 and 70% at 128 once the hives take their holes:
  my pick 128**, step 4's "as built"), else bark as now. It lands on the sill, crawls in on Neon's walk and sits just inside on the chamber's side
  wall, head up, in the dark: **a player who looks in sees it** (my pick: the user wants a player to know it is
  resting), drawn a little dimmer there (tried on the page first with Neon's model in the hole).
- **Day moths too:** one the world's spawner puts on bark by day, with a free hole within 16 blocks, is set in the hole
  instead (otherwise most moths a player meets by day would still be on bark, the user's first complaint).
- **One moth a hole** (the moth's own `taken` check, no tenant saved); never a hole with bees.
- **Getting in and out never sticks:** its flights pass through a hole as through a hive (`HoverFlight.fits`, line 222,
  lets only hives through today, so a moth would hover stuck inside the trunk); the in-hole perch's way out is at the
  sill, so every way of leaving (dusk, a player, a hit, the hole taken away under it) crawls out and takes off there;
  loaded again in a hole that is still there it sits in it, else outside.
- **Disturbed:** a player's eyes within 1.5 blocks of the mouth (0.8 crouching): it squeaks where it sits, wings up,
  then crawls out onto the sill and flies off.
- **Its honey raid into a hollow:** lands on the sill and crawls in through the mouth.
- **Moths far from players** may vanish (insects go past 64 blocks from every player, `PreyInsect.KEEP_NEAR`); no harm,
  as nobody sees it, and moths near a player take the holes near the player.
- **Tests** (`land`): to a free hole at dawn and inside; spawned by day into a hole; two never share one; none in a
  hive; a player near makes it squeak and leave; the hole broken under it; with no hole, bark as before; the raid and
  the sting to death updated (`aMothStungToDeathInAHollowFallsOutAndLies`). A film scene written; it waits for the
  user's go.

#### Step 5, as built (2026-12-09, `claude/tree-hole-moth-bbc3a9`)

- **Tried on the page first** (`python tools/tree_hole.py`, `references/tree_hole_look.html`, the moth row and the new
  "From afar" view): Neon's moth in the hole, landed on the lip, walking in over the sill, resting, wings up. **My pick:
  it rests on the chamber's back wall, head up, its back (the skull) to the opening**, not on a side wall as planned: on a
  side wall it hid behind the opening's edge from every view. Drawn **5 light levels darker** there (my pick; the page
  shows it as Minecraft's light curve does, 0.56 of its light): a player at the mouth sees it plainly, from the ground 4
  blocks under a hole it is out of sight, from 10 blocks off a speck in the dark. Its places are written by the page's
  tool into the hole's slot file (`tools/tree_hole.py game`, `beehive/hole_slots.json`, `moth`: `step` on the lip's front,
  `sill`, `inside` at the sill's inner edge, `roost`; read by `HiveSlots.mothPlace`).
- **Its day roost** (`DeathsHeadHawkMothEntity`, the part "its day roost in a tree hole"): at its morning (4:30 on) it
  flies to the nearest free hole within **128** blocks (`REACH_HOLE`, step 4's measuring), from the holes' own list
  (`TreeHoles.near`, never a world search), else bark within 32 as before; **a moth already resting on bark at dawn goes
  to a free hole too** (my pick: else the moths resting by night stayed on bark all day). It lands on the lip's front,
  walks over the sill and in on Neon's `walk`, flutters up into the dark (`takeoff`, `hover_fly`, 12 ticks, `land`) and
  rests on the back wall; the walks and flutters are one shared "way" (`Leg`s), the honey raids' crawls now on it too.
- **Day moths:** one the world's spawner puts down by day with a free hole within **16** blocks is set straight in it
  (`intoHole`).
- **One a hole, never with bees:** a hole is taken by a moth flying to it, on its way in or out, or in it (one pass over
  the level's moths, nothing saved); a hollow with bees is off the holes' list. Arriving at a hole taken a moment before
  (or gone), it looks again from the lip and passes that hole over till the night.
- **Getting in and out never sticks:** `HoverFlight.fits` lets flights through a tree hole as through a hive. Every way
  out goes over the sill: off the back wall, a flutter round to the sill's inner edge, down, out on the walk, and off
  from the sill's front as from any perch: at its dusk, a player looking in, a hit, bees moving into its hole (then it
  looks for another roost). **The hole broken or filled under it** (on its roost or on its way): a squeak and off at once,
  out of the front (set in front of the hole first if a block now fills where it sat). Saved in a hole (or on its way),
  it is loaded back on its roost if the hole is still there and free, else in front of it.
- **Disturbed:** a player's eyes within 1.5 blocks of the hole's mouth (0.8 crouching): its wings up and the squeak where
  it sits, then out over the sill and off; by day to another free hole or bark within 32 blocks at least 6 from the
  danger (my pick: 32 as for bark), else 6 to 12 blocks away and then to a roost. A hit on its way in: a squeak, and
  it comes straight back out. A player on the ground under a hole 3 or more up is never near enough.
- **Its honey raid into a closed hollow** goes the same way: lands on the lip, over the sill, in at the mouth (gone in);
  out head first onto the sill and off; stung to death in there its body falls out of the mouth, clear of the bark
  (first set only 0.3 out, it caught on the trunk under the hollow: found by the old test, fixed).
- **Drawn dimmer** (`DeathsHeadHawkMothEntity.holeDim`, the renderer's sky and block light): none at the sill, all 5
  levels from 0.6 blocks behind the bark.
- **Tests** (`land`, `DeathsHeadHawkMothTests`): `aMothRoostsInAFreeTreeHoleAtDawn` (and a player below leaves it be),
  `aDayMothTheWorldPutsNearAFreeHoleIsSetInIt` (a second clings to bark), `twoMothsNeverShareAHoleAndNeitherGoesIntoAHollow`,
  `aMothInAHoleSqueaksAtAPlayerLookingInAndLeaves`, `aMothFliesOffWhenItsHoleIsBrokenOrFilled`,
  `aMothSavedInAHoleIsBackInItWhenLoaded`, `aMothRaidsAHollowInAndOutThroughItsHole`; the older moth tests look for no
  holes (every test's holes are on one list: `setHoleReachForTests`). Film `tools/film/moth_tree_hole_frames.film`
  written (the flight in, the walk in, looking in close and from afar, the hit and the way out), waiting for the user's go.
- **Tests run** (4 servers): the moth's 17 tests all pass (the stung test's body caught on the trunk at first: fixed); `land` and `bees` (16 minutes): every moth and bee test passes; 5 required and 1 optional failed, each listed before in `docs/BUGS.md` on code the step did not touch (the eagles into the arena's barrier, BUGS 539; the newborn piglet's size, 574; the cow round a bush, 593; the dragonfly's chase, 621; the hippo's root step, 572, a flake), a line added to each.
- **Balance:** a hole holds one moth and a moth roosts once a day, so the holes never run out for the moths a player
  meets (up to 4 near a player, the night moths' cap); the bees take holes first (59% of wild hives in holes, step 4) and
  a moth never takes a bee's, so a woodland with few free holes puts its moths on bark, as before.

### Step 6: the check

A full run after step 2 (three steps) and at the end (and before any merge into `master`); a soak of a few days on new
land counting the holes, the hives in them and the moths in them; the film scenes listed, waiting for the user. In the
game, the hole's inside may come out darker than on the page (the game's soft shadows in corners); looked at in step 1.

#### Step 6, as built (2026-12-09 and 10, `claude/tree-hole-check`; the user: "start step 6")

- **The full run** (4 servers, 57 minutes): 15 required tests failed of 788, and 2 optional; none from the tree holes.
  13 passed alone 3 of 3; the four that failed alone are listed bugs in code the tree holes never touch (the eagles into
  the arena's barrier, BUGS 539; the dragonfly's chase, 621; the cow round a bush, 593; a raid's halt, 635, the raid limit
  of 3 broken in a third test). Two tree tests among the flakes, written down: `aRottingTreeOpensItsHoleOnDay16AndKeepsIt`
  (637: its hole a block lower than the test works out from the pure shape; the game picks from the world's free places)
  and `aNewAcaciaGrowsFromASeedlingADayAtATime` (638). The summary is BUGS 634.
- **The soak on new land** (`tools/hole_soak.sh [servers] [days]`, savanna's `watch/HoleSoak`, a new tool): a headless
  server makes a new world, holds 25 by 25 chunks of new savanna round the spawn (or the first of 4 places 640 blocks
  apart east of it with 4 or more trees holding a hole or a hive in a hollow), runs it flat out with no player, puts moths
  down by their own spawn rule (19:00 up to the night moths' cap scaled to the patch, 8; 10:00 two on tree bark) and
  counts at 12:00, at 16:00 after letting the land go for a game hour at 14:00, and at 01:00, checking the holes' list
  and the hive book against the blocks. Its notes: `run-hole-soak/<n>/hole-soak.txt`, `hole-soak-looks.txt`, the
  report `run-hole-soak/hole-soak-report.txt`.
- **First soak** (2 worlds, seeds 8675309 and 20261105, 4 game days each, 38 minutes): 49 to 79 trees in each patch, 6
  and 7 with holes, 4 to 6 empty holes, 4 and 5 hives (0 and 1 in holes); the holes' list and the hive book matched the
  blocks at every count (0 stale), never two moths in one hole, never a moth in a hole with no hole, no moth in a hole at
  night, every moth in a hole back in it after the land went and came back (10 and 10, 10 and 11); 7 to 12 ms a tick.
  **Two things to look at:** at noon only 10 of 31 and 10 of 36 moths were in holes (32% and 28%), and 9 of 16 and 10 of
  14 moths on bark had a free hole within the moth's 128 (45 to 123 blocks off); and a few moths hovered in place at
  every count (`HOLD`). No day moth was put down within 16 of a free hole, so that rule was never met.
- **Second soak, measuring why** (2 game days, the moth answering `roostWhyForTests` and `stateForTests` for each):
  the four moths on bark with a free hole in reach (52 to 126 blocks) each had that hole as its first free one and
  tried it, but **no flight there could be planned**: its long flight's one straight cruise 3 blocks over the ground runs
  into the crowns, and the route search (4,000 cells) gives up long before 50 blocks of woodland. So the moth's reach of
  128 is about 40 to 50 in woodland: **BUGS 639**, its fix (over the treetops, down outside the crown, in under it) waiting
  for the user's yes. The hovering moth stood just past the held land's edge, where nothing beyond is loaded for its
  flights: the soak's own edge, not a game bug (a player's land reaches far past the 64 blocks a moth is kept within).
  With every hole within a flight taken, the moths filled them (one world: 3 holes, 3 moths). Everything else held as in
  the first soak; 5 to 8 ms a tick.
- **The moth's tests again** (after `fly`'s route making moved into `planFlight` and `cruiseWay` for the measuring, no
  change in what it does): all 17 pass (4 servers).
- **Films waiting for the user's go:** `tools/film/hive_hole_swarm_frames.film` (step 4, a swarm moving into a hole),
  `tools/film/moth_tree_hole_frames.film` (step 5, the moth in and out of a hole) and, new, `tools/film/tree_hole_look.film`
  (the hole's look in the game, never filmed: five empty holes, one a look, and three closed hollows, from three sides at
  noon, looked into close and from 10 blocks, again at 17:30 and by a torch at night; the plan's step 1 asked whether the
  game's soft corner shadows make the inside darker than the page).

### My picks and additions, in one list (the user may say no to any)

- (The user's call, not mine: holes at varied heights, 4 blocks up and over.)
- The dead (silver) and charred (black) looks.
- Holes open only from heart rot's hollow stage on acacias (a second in a camel thorn), 1 to 3 in an old baobab, one
  in 2 dead standing trees of new land; an empty hole the trunk grows over heals and opens anew.
- The stage 7 beard of bees under the hole; a few bees seen on the comb edges.
- A swarm's homes in order: old comb, empty hole, limb; new land's wild hives mostly in holes (every big living tree
  with a hole tries a hive in it, one with none a hanging comb one time in 5; a hole up to 40 over or under a swarm's
  hive counts by its distance across).
- The moth: a reach of 128 for a hole (was about 64; step 4's measuring), day moths put straight into one within 16,
  seen sitting inside on the back wall (not a side wall: hidden there), 5 light levels dimmer; disturbed by day, another
  hole or bark within 32.
- Breaking a hole gives nothing.

### Not in this plan

Other tenants (hornbills, owls, bats, genets: later animals), honey badgers breaking into hives, wax moths eating an old
comb away, holes in the figs or the doum palms (not in the tree book).

## Bee glue at the door (2026-12-10; the user's pick: "the glue rim"; in the game)

The user asked whether real bees cover the opening of an open tree hole. Real honey bees like a small door low on the
hollow (Seeley and Morse: an entrance of 12.5 cm² chosen over 75 cm²; wild nests in hollow trees mostly 10 to 40 cm²)
and narrow a wide one with propolis, bee glue (plant resin worked with a little wax, dark red-brown and glossy), built
in from the edges; never a cover over the comb itself. Caucasian bees nearly shut theirs; a Cape bee cliff nest was
found shut but for a few holes one bee wide. For the savanna's own bee (*A. m. scutellata*) no report of walling a door
was found, only that it gathers much propolis (a Kenyan study). Unconfirmed: Huber (1814) is remembered as telling of
bees walling their doors against the death's-head hawk moth; two searches found no source. Neon's first closed hollow
(the slit the user turned down, "A hive in the hole" above) stood for this glue but was painted as bark.

The page (`python tools/tree_hole.py`, `GLUE_DOORS`; the artifact "Tree Hole Look", the row "The door") shows a hive's
door three ways: open (before), a **glue rim** (my pick, the user's: the opening narrowed to a door 36 of its 110 px at its foot,
the comb seen through it, the glue sloping from 0.3 px behind the bark's face at the lip to 1.1 px at the door) or a
**glue wall** (shut but for four holes one bee wide, the comb hidden). The glue's paint is the mahogany of Neon's comb
collar (`beehive_propolis_collar`), smoother than wood, a lighter polished ring where the bees walk, amber at its thin
edges at the door; charred black on a burnt tree. The empty hole has none (it is the bees' work); an old empty comb
keeps it.

**In the game (2026-12-10, `claude/glue-rim`):** `python tools/tree_hole.py game` puts the rim (`HIVE_DOOR`) in every
closed hive's hole models, every stage (a swarm gathers resin from its first days), and writes the glue's three paints
(`glue`, `glue_worn`, `glue_side`) into each look's folder, so `client/TrunkLook.dress` swaps them with the trunk's
look as it does the hole's own paint (charred on a burnt tree). No Java changes: the rim leaves the sill, the door
(where crawlers go in) and the moth's way in (step, sill, inside) as they were, all in the rim's door. The bee places
(`hole_slots.json`): the comb bees are now those seen through the door, then (a young hive's combs hang above it)
those behind the glue, so every stage keeps its count; the outside bees are as before (no stage uses the two places
on the mouth's walls, which would stand on the glue). The page's glue mover had also pulled comb bees onto the glue;
only a bee within the glue's depth moves now. The moth on the lip is about as wide as the rim's door (the page): on
its honey raid it squeezes in; its walk through is seen only in a film (waits for the user's go).

**The moth and bee holes (the user, 2026-12-10: "make sure the moth has a detection of not to enter a tree hole
occupied by bees"):** its day roost already never takes one, three ways: a hollow with bees is off the holes' list it
picks from (`freeHoles`, tested by `twoMothsNeverShareAHoleAndNeitherGoesIntoAHollow`), it looks again on landing at
the lip (`atHole`), and bees moving in while it sleeps send it out over the sill (`holeKind` 2, now tested by
`aMothInAHoleWalksOutWhenBeesMoveIn`). Its night honey raid (prey batch 2 step 4) goes into a calm hive on purpose,
a hollow's through its hole (squeezing through the rim's door): kept, the user's call (2026-12-10, "Keep the raids").
