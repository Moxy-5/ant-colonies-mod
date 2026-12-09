# Tree holes (planned 2026-12-09; the look made, waiting for the user's OK)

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

## Next, once the user OKs the look (not planned in detail yet)

1. The block in the game: `tree_hole` lower and upper, the bark from the trunk it replaced (every acacia bark age,
   dead and charred bark, the baobab's), turned to face out.
2. Where holes come from: old trees only, from causes the trees already have (heart rot opening the core, a broken
   bough's stub rotting in); new land lays old trees with theirs. How many: my pick, measured against the trees'
   spacing so moths find one within reach.
3. The bees: wild hives and swarms take empty holes first (hanging combs the rarer kind). Neon's bee hollow does not
   keep the hole's lip: ask Neon (or make it here) for a version with the bees' glue wall inside the old lip.
4. The moth: to a free hole at dawn, crawls in out of sight, bursts out squeaking when a player comes near; bark as
   now when no hole is within reach. One tenant a hole.
