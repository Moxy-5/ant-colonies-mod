# Tree holes (planned 2026-12-09; the hole's look approved by the user, "that looks perfect")

## Why

- **The bees:** the user designed the wild hives to live in tree holes, but never sees one. A hive goes into a hollow
  only in a baobab or an ancient acacia, and those are rare: the bees' stage 7 flight over about 204,000 square blocks
  of new land laid 10 hanging combs and 1 hollow (`docs/plans/honey-bees-game.md`, "Stage 7, as built").
- **The moth:** the death's-head hawk moth clings to bark by day, and the user found it "doesn't blend in" and that a
  player cannot tell it is resting. The user's own picture: it goes "somewhere dark like in a tree". Real hawk moths
  rest in foliage or on bark; some moths do shelter in tree holes. Fun first: a hole it crawls into at dawn, and bursts
  out of squeaking when a player comes near, reads well in play.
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

## Next: into the game (the look approved; not planned in detail yet)

1. The block in the game: `tree_hole` lower and upper, the bark from the trunk it replaced (every acacia bark age,
   dead and charred bark, the baobab's), turned to face out.
2. Where holes come from: old trees only, from causes the trees already have (heart rot opening the core, a broken
   bough's stub rotting in); new land lays old trees with theirs. How many: my pick, measured against the trees'
   spacing so moths find one within reach.
3. The bees: wild hives and swarms take empty holes first (hanging combs the rarer kind); a hive in a hole is the
   hole with Neon's combs inside (above), at every comb stage, raided and abandoned too.
4. The moth: to a free hole at dawn, crawls in out of sight, bursts out squeaking when a player comes near; bark as
   now when no hole is within reach. One tenant a hole.
