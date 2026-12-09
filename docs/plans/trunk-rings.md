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
