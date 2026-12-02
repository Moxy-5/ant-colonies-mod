# Raisin bush (Grewia flava, "velvet raisin"), the first berry plant (brief draft, 2026-12-02)

A savanna shrub with small berries that ripen on the bush and dry into raisins. Fun first, inspired by the real plant
(the CLAUDE.md rule for everything but the colony insects). Picked by the user 2026-12-02 from the berry-plant list
("lets design the raisin bush"). No inspiration picture yet: this brief is built from the real plant; a picture from
the user replaces it as the thing the shape is judged against.

## What the real one is like (what we copy)
- A many-stemmed shrub, 1 to 2 m, stems coming up together from one base and arching outward: an open, twiggy bush,
  not a solid ball of leaves. Grey-brown bark.
- Small oval leaves, grey-green and velvety on top, pale and felted underneath, so a bush flickers two greens.
- Bright yellow star flowers (five narrow petals) along the twigs before the fruit.
- Round berries the size of a pea, in twos and threes: green, then yellow-orange, then glossy red-brown when ripe; left
  on the bush they shrivel into dark wrinkled "raisins" that still hang on for weeks (the name).
- Bare grey twigs in the dry season; leafs out again with the rains.
- Grows in open sandy savanna in loose clumps, and very often on and round termite mounds (mound thickets).
- Eaten by baboons and monkeys, guineafowl and francolins, hornbills, jackals, tortoises; antelope browse the leaves;
  hares lie up under it.

## Size (my pick; the one big call for you)
- **Grown: about 1.6 blocks tall and 1.1 wide, a two-block plant** (like Minecraft's tall flowers: a lower and an upper
  block). Waist to chest high on the player; a sitting scrub hare (0.85) fits beside its stems in the shade; a baboon
  stands beside it to pick.
- Young bushes are one block (knee high), sprouts a third of a block.
- The other way: one block tall like a sweet berry bush. Simpler and cheaper, but too small for the hare to lie up
  under and reads as ground cover, not a shrub.

## How it is built (block models, my picks)
- **Real 3D boxes, not flat crossed pictures** (Minecraft's sweet berry bush is two crossed pictures): stems as 1-pixel
  stepped boxes, leaves as small flat clumps (2 to 4 pixels), berries as 1-pixel boxes that read round from every side.
- 16 pixels a block, as every Minecraft block. The crown may lean up to 2 pixels past its block's edges (allowed in a
  block model), so a clump of bushes joins up into a thicket.
- **Budget: at most about 48 boxes per block model** (two blocks: about 96 for a grown bush). Bushes come by the
  hundred in a savanna, and every box is drawn into the chunk; a vanilla sweet berry bush is 2 flat faces.
- Leaves use a cut-out texture (see-through gaps), the two greens of the real leaf on top and underside.

## Life stages (my picks; each its own model)
| Stage | Look | What happens |
|---|---|---|
| 0 sprout | a stem and four light leaves, 1/3 block | grows on |
| 1 young | three stems, knee high, one block | grows on |
| 2 grown | five arching stems, full grey-green crown, two blocks | the start of every fruiting round |
| 3 flowering | yellow stars scattered over the crown | bees and butterflies later |
| 4 green berries | pea-green berries in twos and threes | not ripe: nothing eats them |
| 5 ripe | glossy orange to red-brown berries | **pick them**; animals eat them |
| 6 raisins | dark shrivelled berries, a few dropped under the bush | **pick them** (dried); fallen ones eaten off the ground |
| 7 resting | leaves thinning and yellowing, bare twigs showing | back to grown |
| dead | grey bare twigs | dry plant matter: termite food, as the dead bush is |

- A round about 8 game days (my pick), every bush on its own timetable, so a clump shows several stages at once; ripe
  lasts about 1.5 days, raisins about 3. When seasons come (M9.5) the round follows the one shared season source
  (fruit in the wet season, resting in the dry), as the season rule says.

## Food (my picks)
- **Raisin berries** (ripe, stage 5): 2 hunger, quick to eat, like sweet berries.
- **Dried raisins** (stage 6): 3 hunger, a little longer-lasting (the real dried fruit is the better food).
- Right-click a ripe or raisin bush to pick it; it goes back to grown. Breaking it gives a few berries and,
  rarely, a seedling.
- Walking through it slows you a little; **no thorns, no damage** (unlike the sweet berry bush and our acacia twigs).

## Where it grows (for Claude's worldgen; my picks)
- Open savanna in loose clumps of 2 to 6 bushes, about one clump every 30 blocks.
- More round dead termite mounds and at the foot of living ones (never on the mound itself), and at the edges of giant
  tree crowns.
- Never on the floodplain's wet ground, river mud, sand bars or in pans.

## Who uses it (only animals on the master list)
- **Scrub hare (built):** lies up beside it by day (joins `#antcolonies:hare_cover`).
- **Macrotermes (built):** a dead raisin bush is dry plant matter, termite food.
- **Baboon (being modelled), helmeted guineafowl (planned), leopard tortoise (looks):** the first berry eaters: the
  baboon picks ripe berries standing; guineafowl and tortoise take fallen raisins off the ground.
- Later, when they come: jackal, bushbaby, hornbills, land snail (berries); chameleon and flower mantis (sit in it);
  elephant, giraffe and rhino (browse it).

## Raisin detail (the user, 2026-12-02: "make the raisins a lot more detailed to show they're raisins")
- What makes a raisin read as one next to a ripe berry: a crumpled outline (lumps, a sagging bottom, each one squashed
  a little differently), dark creases with lit ridges beside them, a puckered dark dimple round the stalk, a short dry
  stalk stub, a fleck of dusty sugar bloom, and no shine. The ripe berry is the opposite: round, smooth, a shine spot.
- Raisins and ripe berries grow to about 1.5 pixels (the first sketch had 1-pixel cubes), still in twos and threes.
- Two ways, in the viewer's Raisins tab:
  - **A, lumpy blocks (my pick):** half-pixel lumps and hair-thin dark crease boxes in plain colours, true to the
    pixel style; about 8 boxes a raisin, so the raisin stage carries fewer, bigger clusters (about 6 a block).
  - **B, wrinkle paint:** two boxes a raisin with a fine wrinkle texture (16 texels across a 1.5-pixel raisin, about
    10 times finer than the block grid): cheapest and most detailed close up, but sharper than every other block.
- Honest scale: a raisin is under a tenth of a block; the creases show within a few blocks, further off the dark
  crumpled clusters are what reads.

## Stages with you (the workshop's way)
1. **This brief** (size and stages): your OK.
2. Plain 3D shape of the grown bush (plain colours), judged against your picture if you make one.
3. Shape detail (stems, twigs, leaf clumps), then every stage's shape.
4. Paint (leaf greens, flowers, berry colours, bark).
5. The game files (block models, textures, item pictures), handed to Claude with `docs/handoff/raisin_bush.md`.
