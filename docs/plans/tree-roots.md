# Roots under our trees

The user's idea, 2026-12-23: "we could just make these types of roots when you dig under any tree ... it could [be] called rooted
dirt ... and once you break it the root appears"; "Only our savanna trees though ... i want it to look just how it is in game" (the
thin roots over the driver ant queen).

## What it is

- **Rooted soil** (`savanna_rooted_dirt`, which looks as Minecraft's rooted dirt does, and `rooted_red_earth`) lies round and below the
  trunk of every tree of ours: `tree/RootedGround`, called where trees are put down (`TreePlacer.place` and `growing`,
  `FloodplainTreePiece.putDown` for the fig and the doum palm, and the two commands for these). Blocks of our own, so nothing changes in
  Minecraft's own places.
- **Thin roots** (`tree_roots`, `block/TreeRootsBlock`) come out in the emptied spot a tick after the soil went, if soil or the tree's
  wood is right over it, and go with it. A player's digging, a blast, and the driver ants' cubes (`cubes/DugAway`, told by `CutSoils` at
  the last cube) count. Termites, Matabele ants and commands (`/setblock`, `/fill`) take soil away without a root coming: a root in a
  gallery is a cell that is not dug, to `Nest.isDugOut`, and would stop it. One walks through them; one blow takes them; shears bring the item.
- Drawn by `client/curtain/TreeRootsRenderer` with the curtain's own roots and code (`HangingRoots`, `curtain.json`): 2 to 4 of them,
  picked, turned and moved by the spot, swaying. With solid ground under the spot they are shorter.
- **In a driver ants' room** the two middle upper cells show the curtain's very own roots in their places, cell by cell as they dig; the
  outer cells' roots with their neighbours' (`Where..._WIDE`), since soil stays under the roof there. When the curtain is there it draws
  them itself and the block is silent. `DriverHome.begin` roots those two cells for sure, so a nest under a tree older than this has them too.

## Claude's picks

- The ground's top block is never changed (nothing to see from above), except right under the wood.
- Reach: the trunk's radius and 2.2 to 3.6 blocks; depth: 3 blocks and the trunk's radius, 6 at most; dense at the trunk, thinning out.
- Dead and fallen trees that still stand on their foot have it too.
- None within 13 blocks of a living termite or Matabele colony's middle, whoever digs there.
- Farther than 14 blocks off the roots hang still, farther than 20 they lose their side twigs, past 32 they are not drawn. Measured:
  0.03 ms a frame for a spot near by.
- Land already made gets none; a tree that grows there, or grows thicker, roots its soil then.

Pictures and film: `Blockbench/Driver-ant-films/films/tree_roots_in_game.mp4` (`tools/tree_roots_film.py`).

Tests: category `treeroots` (`gametest/TreeRootsTests`), and the roots in the first room in `DriverNestTests`. Films: `tools/film/tree_roots_*.film`.

Known: termites and Matabele ants carry a dug block as it is, so a pellet from under a tree is rooted soil on their heap
(`DigGoal`, which turns only turf and Minecraft's rooted dirt into dirt; it was not to be touched here).
