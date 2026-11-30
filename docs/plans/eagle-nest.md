# The martial eagle's nest and egg (planning, started 2026-11-29)

**2026-11-30, the models: made from Neon's viewer by `tools/eagle_eyrie_model.py`** (BUGS 534: Neon's first export
did not match its viewer); film `tools/film/eagle_eyrie_looks.film`.

**2026-11-30: the look is made, by Neon** (`docs/handoff/martial_eagle_nest_and_chicks.md`, approved by the user,
merged on `claude/neon-merge`), so steps 1 and 2 below are done another way: the nest is one block, `eagle_eyrie`
(stages 0 to 3), whose model reaches a block past its cell on every side (up to 3 blocks across, 1.3 high; plain block
models, not the doum's baked recipe), so only its middle cell is solid and its light is that cell's. Also made: the egg
`eagle_egg` (`single`, `pair`, `pipping`, `hatched`; real martial eagles lay one, so `single`), four ground sticks
`eagle_stick`, and the chicks (`martial_eagle_hatchling` with `hatch`, `martial_eagle_brancher`; `idle`, `beg`,
`sleep`, `flap`). None of the blocks is registered yet. Neon placed the nest on the remade acacias' main fork (their
`eyrie_goblet`); the remade trees come later, so step 3 lays it in today's trees' forks. The ground sticks wait for step
5 (dead sticks on the ground are termite food in real life: small food if laid, so the raids' feeding spots hold).
Still to ask of Neon at step 4: the adult sitting on the egg, feeding the chick, carrying and placing a stick; the
pale juvenile.

The user, 2026-11-29: plan the eagle's nest and eggs; the nest must "look really good and detailed like a real eagle
nest of brown twigs and sticks" (the fallen branches are "really ugly", so the nest must not be built from their look).
Animals are fun first: every number here is my pick, inspired by the real martial eagle, no source checking. Follows
`docs/plans/martial-eagle-game.md` (its "Later" list: a pair at one tree, breeding, the pale juvenile, carrying a kill).

## The look (the user's priority)

- **What a real one looks like (from memory):** a big, bulky platform of sticks wedged in a fork of a tall tree; sticks
  crossing every way, their ends poking out past the rim; older grey sticks underneath, fresh brown ones on top; a
  shallow cup in the middle lined with green leafy sprigs; white droppings splashed down the limbs below; now and then a
  scrap of fur or bone. A pair uses it for years and it gets deeper every year.
- **Size at our scale:** the eagle stands 1.25 blocks perched (about 0.8 m), so 1 block is about 0.65 m: the nest is
  about 3 blocks across and 1 to 1.5 deep, deeper with the years. Sticks 1 to 2 pixels thick (finger to wrist), 10 to 40
  pixels long; the fallen branches (3 to 5 pixels) are logs at this scale.
- **How it is drawn (my pick):** the doum palm's way (`client/DoumModel`): a recipe of small boxes baked into the
  chunk's picture like any block, so hundreds of sticks cost nothing per frame (a chunk is drawn again only when a block
  in it changes). New: each stick tilts any way (the doum's boxes turn only round the up axis), so a stick weaver can lay
  them crossing at real angles. Flat light, as the doum.
- **Cut into block cells:** the nest is a few blocks (about 3 x 3 x 2); each block draws the sticks whose middle is in
  it (a stick may poke past its block, as the doum's crown does). A flat top at the cup, so the eagle and a player can
  stand in it.
- **Variants and stages:** a few nest shapes (my pick: 3, picked by the tree), each in stages: a few sticks across the
  fork, the platform, finished with the green lining; and an older, deeper look after a few breedings.
- **Made the workshop's way** (`docs/plans/model-workshop.md`): the user's inspiration picture
  (`references/inspiration/eagle_nest.png`), a measured one-page brief, then a viewer page with Compare and the user's OK
  at each stage: outline (size and shape in the fork), sticks (the weave), paint (bark colours, snapped ends, lining,
  droppings). No animation stage. Made by Claude (a world block like the doum's, not a rigged animal); the user may hand
  it to Neon instead.

## Settled 2026-11-30 (my picks; the user: "go to step 2", the nest, egg and chicks in today's trees)

- **Where:** each eagle tree that is a standing living tree gets a nest with the land, at its main fork: the trunk is
  followed up from its foot (its full wood blocks round its middle) to where it splits or ends; the nest goes in the
  lowest open cell on the trunk's top there (within a block of its middle) with wood under it, two cells over it free of
  wood, and a way in from the side (`worldgen/EagleNests`). Leaves in the bowl (the 3 x 3 cells round it, its own row and
  the two over it) go, and never grow back (`TreePlacer.grow`). Stage 2 (lined), one in three stage 3 (an old one, used
  for years). No such cell: a lone eagle and no nest, as before. Over 40 trees of each kind (seeds 1 to 10, four ages):
  umbrella thorn 35, camel thorn 37, baobab 30 have a nest place (`EagleNestSiteTest`).
- **The way in (`animal/NestLane`, the one rule the placing and the flying both read):** of the eight ways round the
  nest, the one with the nearest mouth along which the eagle's own box (0.7 wide, 1.1 high, sampled every quarter
  block) flies level through the two rows over the nest with nothing in its way (the nest's own row too for its last 1.6
  blocks, where it settles and springs off); the mouth is where the sky has been open over it for a block, and it must
  go on clear and open 5 blocks more. She comes home in two smooth planned flights: to a line-up point 5 blocks past the
  mouth, arriving along the way in, then level in under the crown to just off the cup, and settles beside its middle on
  that side (the egg's and the chick's place left free); with no smooth way to the line-up point she flies out past it
  over the crown and tries again. Off the nest she flies out the same way at the lane's height, then on along it,
  climbing only where nothing is over it or the next three blocks, till she is over the tree's top. A nest she finds
  no way into (grown over, built round) she gives up.
- **The pair:** a nest tree gets a male and a female (they know each other, saved); a tree with no nest one eagle.
- **The egg block** sits in the cell over the nest, drawn down into the cup (a lined nest's cup is 3.8 px under its
  block's top; an old one's 0.7 over it: the egg's `low` models for the first, written by `tools/eagle_egg_low.py`).
  The life kit's clutch (`EggClutchBlock`): 4 days, hatching only watched and with room; it shows its crack (`pipping`)
  its last fifth.
- **Laying:** the female, ready by the life file (breeds once every 20 days, one egg, any season the shared source
  gives), her mate alive and the nest empty, flies home by day and lays after 2 s on it. With an egg or a chick in it
  her perch is the nest (she stands beside the egg or chick, roosts there, comes straight home from soaring); a hare
  seen from the nest she still hunts; the male keeps the crown.
- **The chick** (`martial_eagle_chick`, its own life file): hatches playing Neon's `hatch` (its own egg bones), the egg
  block then shells. Young 3 days on the hatchling model, teen 3 days on the brancher model (the kit's sizes, the
  hatchling drawn 1.73 times so the two meet at the swap). Its clips each for its reason: `sleep` while the eagles roost
  and in the midday heat, `beg` for 8 s when a parent lands at the nest, `flap` (a brancher, wing exercise) in bouts by
  day, else `idle`. It never leaves the nest. Grown, it fledges: it becomes a martial eagle that takes off and flies far
  away for a range of its own (not kept: gone once no one is near, so eagles never pile up).
- **Waits for Neon** (requests on the board): sitting on the egg (`brood`), carrying a kill home and feeding the chick,
  carrying and placing a stick, the pale juvenile coat. Until then no food is carried: the chick grows on its days.

## Its life (my picks, to settle once the look is approved)

- **A pair at each eagle tree** (today one eagle): male and female (she about 10 percent bigger, as now). Balance: two
  eagles and a chick eat more hares; check against the hare's spawn group (cap 8) before building.
- **Sticks snapped off dead wood:** real eagles mostly break dead sticks off trees. It lands on dead wood (a bleached
  branch in a crown, a dead snag), tugs, a crack, and flies home with a stick in its feet. Nothing in the world is taken
  away, so the trees' code and the termites' food are not touched.
- **Before each breeding** both fix the nest up with fresh sticks and she lines it with green sprigs; the pair soar
  together, calling (courtship).
- **One egg** (real martial eagles lay one): white with rusty blotches, drawn in the cup. She sits; he hunts and carries
  food to her at the nest (the "carrying a kill up into its tree" from the eagle plan).
- **The chick:** white and downy, then brown-feathered, then flapping practice on the nest's rim, then its first flight;
  the pale juvenile stays near home a few days, then leaves for a tree of its own.
- **Timing, squeezed as the crocodile's:** about 1 day fixing up, 4 days on the egg, 6 days a chick, 3 days a juvenile
  at home. When to breed is asked of the shared season source (a fixed default until seasons come).
- **A broken nest:** a player breaking it gets sticks; the pair builds a new one.

## The Minecraft side

- **The site:** the giant tree's main fork under the crown, with a clear lane to fly in from the side (`EagleFlight`
  already checks a planned flight clear of blocks); check each giant tree kind's fork (umbrella thorn, camel thorn,
  baobab, fig).
- **Laid with the land:** new land's eagle trees get a finished nest (and the pair), as `worldgen/EagleHomes` lays the
  eagle now. Old test worlds need not keep loading.
- **Perch:** the eagle still perches and roosts on the crown's top; the sitting female is in the nest.

## The fallen branches (after the nest's look is approved)

The same stick weaver remakes them: crooked, forked, with twigs. Kept: the block `antcolonies:fallen_branch`, its 4
eaten stages and its "needs ground or mud under it" rule. The termite code then changes nothing: it only asks whether a
block is a fallen branch (its food list, `DeadWorks`, `MudCrustBlock`) and how far it is eaten; the branch's shape
(`PART`, `AXIS`) is read only by the tree and world-making code (`FallenBranchFeature`, `TreePlacer`,
`FallenTreeFeature`, `BranchShedding`). Three termite tests that place a branch by hand get a line changed. Balance:
keep about 24 food a branch, so the raids' feeding spots stay the same. Its own short plan.

## Steps

1. The user's inspiration picture and the measured brief.
2. The stick weaver and its viewer page: outline, sticks, paint, each with the user's OK.
3. The nest in the game: the sculpted block with tilted sticks, cut into cells, laid in the fork with the land; filmed
   from three sides.
4. The pair at each tree (and the requests to Neon in `docs/HANDOFF.md`: snapping and carrying a stick, placing it,
   sitting on the egg, carrying a kill, feeding the chick; the chick at two or three ages, begging, flapping).
5. Gathering sticks and building or fixing up the nest.
6. The egg and the sitting, the male's food deliveries.
7. The chick to its first flight, the pale juvenile.
8. Game tests (`land`) and frame films of every new clip.
