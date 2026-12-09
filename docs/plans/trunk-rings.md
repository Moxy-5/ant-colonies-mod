# One ring across the trunk (the user, 2026-12-09: "Im now ready to add this to the game")

The new acacias' trunks show one pattern of growth rings across the whole trunk wherever wood is cut away: bark only
on the outside, rings on every cut side, as on the approved preview (`tools/trunk_rings_viewer.py`, the page
`references/trunk_rings_viewer.html`, commit `8b4e80b9`; the idea from a Hytale picture the user saw). Real: a trunk
has one middle (the pith) and its rings are layers under the bark, so a cut shows rings centred on the trunk's middle
whatever block it is in, uneven (wet and dry years), the outer ones following the bark, pale sapwood round a dark red
heart that forms only as the tree ages; a cut along the trunk shows the same rings as long stripes.

## The design (my picks, from the preview's report the user said "sounds great" to)

1. **A side remembers a cut when it happens.** The preview's rule: a trunk block's side shows wood only if trunk wood
   of the same tree grew on the other side and is gone. Judged by the tree's plan alone it goes wrong (a trunk grown
   flat against a termite mound would show 6 to 9 bare sides when the mound is dug away). So the game marks a side at
   the moment the wood beside it goes (a player's chop, a blast, termites eating a dead block, the stump's top when the
   tree falls). Untouched trees carry nothing: no cost for the forest.
2. **Stored only on cut blocks.** The trunk and dead trunk blocks get a `cut` setting (48 and 32 states a kind); a cut
   block has a small block entity (`AcaciaTrunkBlockEntity`, about 100 bytes): which sides are cut and which of them
   weathered, the trunk's middle line through the block (from the tree book's own curve, `AcaciaSkeleton`; the
   slice's middle for a trunk the book does not know), the ring count and heartwood share (the tree's size and age, as
   the preview), and the slice's outline as it grew (its trunk cells at this height), kept so later chops never move
   the rings and a mound's dent stays bark.
3. **Drawn once into the chunk's picture** (as the limb blocks): a cut side's 16 x 16 pixels each get their ring
   colour (the preview's rule ported to Java, `tree/acacia/TrunkRings`, one copy shared with an offline picture check),
   a row's pixels of one colour joined into one face, the bark rim drawn from the bark texture itself. Uncut sides are
   the trunk's own model, so an untouched trunk draws as today. No cost per frame.
4. **Growth keeps it.** A cut trunk keeps its cut through bark changes, charring, rot marks and death (the block entity
   goes over from the living trunk to the dead trunk). **Chops stay open** (no healing): a gap the tree had is grown
   again only where the wood beside it shows bark toward it (a mound dug away), never where it shows a cut. Real
   trees do not refill a cut; they only roll a callus round its edge over years.
5. **Dead wood:** a player's chop into dead wood is fresh brown inside with the drying cracks; a break nobody made
   (the stump's top after the fall, termites, a blast) is weathered silver. Charred wood shows a black rim and
   normal wood inside, as real burnt trunks.

## Steps

1. **The cut memory** (server): the `cut` setting, the block entity, the sides marked as wood goes, the ring data
   from the tree book, growth keeping cuts and leaving chops open. Tests in `trees` (`TrunkRingsTests`).
2. **The drawing** (client): `TrunkRings` (the preview's colours), the cut trunk's model wrapped round each cut state's
   own model, a white texture for the coloured faces. Offline check: the test writes the cut sides of the preview's
   views as pictures beside the preview's own (`references/trunk_rings/`); faces a cut side measured.
3. **Lying wood:** a fallen log's broken ends and stubs, chops into a lying log (the rings square to the log), the
   dead logs lying round new land.

No films until the user says so (2026-12-09): the scenes are written, and wait.

## Step 3, lying wood (the user, 2026-12-09: "start step 3")

What steps 1 and 2 left: a fallen new acacia's log shows bark on its broken ends, and a chop into it draws rings as if
the log stood up (the slice's middle, straight up). The approved preview's fallen umbrella thorn shows the stump's top,
the log's foot and the stubs' tips as weathered ends, the rings square to each piece of wood.

1. **One middle line a piece of lying wood, decided when it is laid.** A fallen new acacia's wood is the page's pieces
   (the stump, the log, the two stubs, each a straight line with a radius at each end; `AcaciaTree.fallen`, now one
   place for the shape maker and the rings). A lying block's rings: its piece (the nearest, as the preview), the line,
   the piece's ring count (its widest reach, as a trunk), the heartwood by the age it died at.
2. **The broken ends come with the shape** (the preview's rule): the stump's top, the log's foot (the side facing back
   to the stump, within 1.3 of its start) and the stubs' tips, weathered. The fallen shape carries them
   (`TreePlacer.Placed.laid`, a cell's cut sides and rings, as the limb blocks carry their cubes), so every way a fallen
   tree is put (landing in play, out of sight, new land, the command) puts them. As a log lands, removing the standing
   wood cuts nothing (the shape says what broke; a log laid where the standing trunk stood takes no cut from it).
3. **A lying block's slice is the wood round it in three dimensions** (8 x 8 x 8 blocks, the as-grown wood), the bark
   measured square to the line within its cross-section (the preview's lying `barkDist`); a side is bark unless the
   wood beyond it is the piece's own end (a broken end) or a cut. The log's underside is bark too (my pick: the preview
   left it out as the ground under a standing trunk; a log lying on the ground keeps its bark all round).
4. **A later cut keeps the line.** Cutting a lying block, the blocks beside it take the line remembered by the nearest
   cut block of the same piece along the wood (its ends have one from the start), so the rings join across blocks.
   Wood with no line remembered (dead logs lying under living trees in new land, a log laid before this step) takes the
   main way of its connected wood: lying if it runs more across than up, else as before; dead logs under living trees
   get their broken end (the end toward the tree) when laid.
5. **Only wood of the same block cuts its neighbour** (living trunk beside living trunk, dead beside dead): a dead log
   touching a living trunk never cuts it.

### Step 3, as built (2026-12-09, `claude/trunk-rings-logs`)

- **The pieces:** `AcaciaTree.fallen(skeleton, age)` (`Fallen`: the stump's height and radii, the lying `Piece`s) is the
  one place the fallen tree's maths lives; `AcaciaTree.make`, `LyingWood` and `AcaciaTrunkDumpTest` all read it (the
  dump's pieces equal the preview's to the last digit).
- **The rings of lying wood** (`AcaciaTrunkBlockEntity.Rings`, its lying form): the line (a point on it, its way), how
  far the piece runs along it each way across the ground (`a0`, `a1`), its radius and an 8 x 8 x 8 box of the wood round
  the block (`Rings.box`, 512 bits; a standing trunk's keeps its 16 x 16 slice). `TrunkRings.face` measures the bark
  square to the line in the block's cross-section (`skin3`, `barkDist3`) for lying rings.
- **One end rule:** a side of a lying block is a broken end where the wood beyond it would lie past its piece's end
  (`LyingWood.Line.pastStart`, `pastEnd`: more than 0.35 of a block past `a0` or `a1` across the ground); `skin3` leaves
  out the same sides as bark. (The plan's "within 1.3 of its start" disagreed with the bark's rule at the log's edge
  and drew a broken side all bark; the offline test caught it.) The log's foot breaks past its start, a stub's tip
  past its end, the log's top runs on into its stubs.
- **Laid with the shape:** `LyingWood.fallen` gives every block of a fallen new acacia's log and stubs what it is laid
  with (`AcaciaTrunkBlockEntity.Laid`: its broken sides and rings, or `Laid.LYING`: lying wood with no broken end) and
  the stump's top blocks (cut on top with the standing trunk's rings: top blocks within its radius and a third of a
  block of its middle). `AcaciaPlacer.placed`'s fallen shape carries them (`TreePlacer.Placed.laid`, kept by `rest` and
  `charred`); `TreePlacer.place` and `grow` put them (`putLaid`). As a log lands (`grow` with `keepCuts` off) wood
  going cuts nothing (`TrunkCuts.hush`), a lying block takes no cut from what stood there (an uncut trunk block put
  over a cut one drops its block entity, `AcaciaTrunkBlock.onRemove`) and its laid ends are put fresh.
- **Dead logs of new land:** `TreePlacer.litter` lays a new acacia's dead trunk pieces (the giant limbs under old trees)
  with `LyingWood.litter`: each piece of 3 or more blocks (touching at a side, an edge or a corner: a limb drawn on a
  slant steps diagonally) its line from the way it runs (`LyingWood.line`: the main
  way of its blocks if it runs at least half again as far that way as any other and lies more across than up), its end
  nearer the tree's foot broken (my pick: where it broke off).
- **A later cut** (`TrunkCuts.lying`, for dead trunk no standing tree in the book holds: a fallen tree's stump is held,
  its log is not): the line of the nearest cut block of lying rings joined to it within 12 blocks (600 at most) whose
  piece reaches within its radius and a block, else the way its joined wood runs, else standing rings as before; moved
  up or down by whole blocks onto the wood there (`settled`: a fallen log lies in slices a block long, each settled onto
  the ground under it, so a line from one slice may be a block off in the next); the box: the wood joined to it, the
  block just gone and what the cut blocks of the same line remember.
- **Lying rings are told by their radius** (`Rings.lying()`: only lying rings carry one), not by how flat their line is,
  so the save, the drawing and the dead-log rule (up to 0.7 up) never disagree. A ring point is summed with its block's
  number in double (`Line.of`): the game tests sit 12 million blocks out, where a float holds only whole numbers, and a
  chop there took rings 0.31 of a block off the log's line.
- **Same block only** (`TrunkCuts.woodGone`): a neighbour is cut only if it is the same block as the wood that went; each
  neighbour asks the book for its own tree.
- **Checks:** `TrunkRingsTest.fallenLogsShowTheirBrokenEnds` draws the preview's two fallen trees' stump tops, log
  feet, stub tips and a saw cut through the log's middle with the game's code (`references/trunk_rings/game/*_fallen_*`,
  `fallen_report.txt`): every broken side shows wood, the lying ends' rings lie along the ground, they come back the same
  from a save; `deadLogsOfNewLandBreakTowardTheirTree`: 40 fallen limbs of both kinds laid lying, each broken toward its
  tree. Game tests (`trees`, all 38 pass; BUGS 624 a flake of `aGrownTreeCutThroughAtTheFootFalls` once beside others):
  `aFallenAcaciaLiesWithItsBrokenEnds` (a camel thorn falls out of sight: its ends as its shape lays them, the stump's top
  standing rings, no other log block cut; a player's chop into the log takes the log's line from its foot) and
  `deadWoodNobodyOwnsTakesItsWayFromItsWood` (a hand-laid log's chop lies along it, a post's stands, a living trunk
  beside a dead log's end is not cut).
- **Left:** on uneven ground a fallen log's blocks keep the rings laid in its shape before it settled, so where two
  slices settle a block apart the rings step with the wood (as the log itself does); a dead log of new land on uneven
  ground the same.

