# The martial eagle's nest and egg (planning, started 2026-11-29)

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
