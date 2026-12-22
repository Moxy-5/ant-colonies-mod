# The martial eagle's nest and egg (planning, started 2026-11-29)

**2026-11-30 evening: the rest of its life planned from Neon's new clips** (the user: "Neon is finished", "no code yet
lets just plan"). The plan is "Its life, from Neon's clips" and "Steps" below; the older sections are kept for their
reasons, and "Its life (my picks ...)" is replaced by the new one.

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

## Neon's nest life work, checked (2026-11-30 evening; `neon/studio` at `6e9aca03`, not merged yet)

**What came** (`docs/handoff/martial_eagle.md`, `docs/handoff/martial_eagle_nest_and_chicks.md` on `neon/studio`):
- **14 new eagle clips** (42 in all): sitting on the egg (`nest_sit_down`, `nest_incubate` looping, `nest_egg_turn`,
  `nest_stand_up`); food (`fly_carry_flap`, `glide_carry`, `land_carry` dropping it at tick 15, `nest_feed_chick`
  tearing at 11 and passing at 36); sticks (`stick_gather` grabbing at 20, `fly_carry_stick`, `nest_place_stick`
  placing at 38); dead grass (`grass_gather` plucking at 26, `fly_carry_grass`, `nest_place_grass` placing at 24).
- **The pale young eagle, stage 3:** `textures/entity/martial_eagle_juvenile.png` on the adult's model (so every clip
  works), drawn 0.42 (the adults 0.50 and 0.55).
- **The nest built stick by stick:** 32 models `eagle_eyrie_build_1..32`, each the one before plus one load; the
  blockstate now `build=1..32` (the old `stage` models kept as builds 6, 15, 28 and 32); the carried grass model
  `eagle_grass_tuft`; a build list `nest/eagle_eyrie_build_plan.json` (each step's load, its spot, a landing spot and
  side).

**What the check found:**
1. **The small ground sticks are not in the game:** `eagle_stick` (fork, thorn, green sprig, scatter; four facings) has
   its models and blockstate since the morning's merge, but no block is registered and none lie in the world.
2. **Neon's branch is older than this afternoon's work:** it was made before the nest fix (BUGS 534) and the load fixes
   (BUGS 531), so merging clashes in 7 files: the four `eagle_eyrie_stage_*` models, `body_plans/martial_eagle.json`,
   `tools/martial_eagle_anims.py`, `tools/martial_eagle_chick_export.js`. Neon's checks passed on its own branch, which
   lacks the game reading in `body_plan.py check` (BUGS 531), so the check must be run again after the merge.
3. **The nest's look changes:** Neon's 32-step nest is a new nest, not the round woven basket in the game now (ported
   from Neon's viewer, BUGS 534): crooked sticks with forks and thorns, 76 pieces lined (build 28) and 101 old (32),
   against today's 403 and 533. It is written by `tools/eagle_nest_and_branches_export.js`, the exporter BUGS 534 put
   aside (Neon never saw that note). The models are sound for Minecraft (every turn on one axis at a 22.5 degree step,
   every piece within -16 to 32 px). No viewer page came with it and it has not been seen in the game, so the film in
   step 1 is how the user checks that the game shows what they approved.
4. **Landing sides:** the build list lands her on a different side for each step (`approach_yaw` all eight ways,
   `perch_pos` up to 0.6 blocks past the middle cell), but in the game a nest under a crown has one way in (`NestLane`).
5. **Cup heights differ:** Neon's floors (from `perch_pos`: build 28 at 13.8 px, build 32 at 17.8 px) against today's
   12 and 16 px; the egg's `low` models (`tools/eagle_egg_low.py`) are drawn for today's cups.
6. Step 27 (down feathers) is listed as a stick trip, step 28 (green sprigs) as a green stick.

## Its life, from Neon's clips (planned 2026-11-30 evening; my picks unless marked; animals fun first)

- **The nest, built stick by stick:** `eagle_eyrie` takes `build` 1 to 32 in place of `stage`; its floor (where she,
  the egg and the chick stand) measured from each build's cup, and the egg drawn down into each. Ready to lay in at
  build 28 (lined). New land as now (two in three lined, one in three old), and one eagle tree in four has a nest half
  built (build 4 to 24), so a player can find a pair building (otherwise building is seen only after a nest is
  broken). `/antcolonies trees eyrie <build>`.
- **She always lands on her own side** (her way in, as today) and turns to face the step's spot before the place
  clip; the build list's `perch_pos` and `approach_yaw` are not used (finding 4).
- **The loads:** while the nest is under 28 both birds build, each fetching the next step's load: sticks for steps 1 to
  24 and 28 to 31 (step 28 a green sprig), dead grass for 25, 26 and 32. Step 27, the down feathers, takes no trip: she
  adds it after preening on the nest (`perch_preen`). Before each egg she brings one fresh load of dead grass (relining:
  nothing new is drawn), and the male brings the nest's next step if it is under 32, so a nest grows deeper over the
  years (four breedings from lined to old).
- **The ground sticks:** `eagle_stick` registered: a loose thing on the ground (no collision, breaks at once, needs
  ground under it, drops a stick), its four looks and four facings. They lie under and round grown umbrella and camel
  thorns: laid with the land (3 to 6 a tree) and shed by `BranchShedding` (one shedding system: each day a grown acacia
  may drop a stick, up to 6 round it). **Termites eat them** as small food (real Macrotermes forage dead twigs), each as
  much as a dry grass tuft, so the raids' feeding spots stay as they are (checked by the `termitefood` tests).
- **Dead grass:** she plucks a dry tuft (`dry_grass` or `tall_dry_grass` at `growth=dry`). The tuft is cut back to green
  and dries again by itself (about 3 days), so nothing is lost for good; the termites lose a few tufts a breeding.
- **A trip:** she picks a stick or tuft with open sky over it (she drops straight down to it, as on a hare) within 48
  blocks of home; a planned flight there (round her tree she flies planned flights only, BUGS 533), `land_flare`, the
  gather clip (the stick or tuft goes at the grab or pluck tick), `takeoff`, home with it in her beak (`fly_carry_stick`
  or `fly_carry_grass`), in by her way in, the place clip, the build going up at the place tick. By day only. About 30
  to 60 s a trip, so with both building a nest goes up from nothing in about 15 minutes (the old plan's "about a day").
  No load in reach: she perches and looks again later.
- **What she carries is drawn:** a small layer on the eagle's renderer draws a block model at a bone: the stick (the
  step's own look: fork, thorn or green sprig) or the grass tuft in the beak.
- **A broken nest:** a player breaking it gets sticks; the pair builds again in the same cell from build 1 if it is
  free, with wood under it and the way in still clear; if not, they stay as a pair with no nest.
- **Sitting on the egg:** she sits on it (`nest_sit_down`, `nest_incubate` looping, `nest_egg_turn` every 1 to 3
  minutes, `nest_stand_up` when she leaves) and roosts on it at night. She leaves it only to hunt when hungry and to
  fetch the relining. She does not sit over the chick (the hatchling would poke through her); she stands beside it as
  today.
- **Food for the chick:** while a chick is in the nest, the male carries every hare he takes home in his talons
  (`fly_carry_flap`, `glide_carry`, the hare drawn limp in his feet), and `land_carry` drops it on the nest at tick 15.
  She feeds the chick from it (`nest_feed_chick` three times, the chick begging); what is left is gone after. The
  chick grows on its days whether fed or not: hares come out only from 17:00 and the eagles roost from 18:30, so he
  hunts in two short windows a day (17:00 to 18:30, 6:30 to 7:00), and a failed hunt must not starve a chick. Balance:
  about 2 more hares a day per nest with a chick, for 6 days in 20, against the hares' spawn group (cap 8): checked in
  a soak.
- **The pale young eagle, stage 3:** a fledged chick becomes a young eagle, the adult's model in the juvenile coat, drawn
  0.42. It stays round its nest tree 3 days (real ones stay weeks): it roosts on the nest, perches on the crown by day,
  and makes short practice flights and soars. It does not hunt or breed (its parents feed it unseen). Then it flies
  off for good (today's fledging flight, gone once nobody is near). She lays again only once it has gone. One the player
  named keeps its name and never leaves (a lead keeps it only while it is tied): after the 3 days it only gives up the nest, and lives on
  round the old tree with a perch of its own (`MartialEagleEntity.settle`).

## Its life (the first ideas, 2026-11-29; replaced by "Its life, from Neon's clips")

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

Done another way (2026-11-30): the look by Neon, the nest in today's trees with a pair, the egg and the chick
(`claude/eagle-nest`). The new steps (2026-11-30 evening), on one new branch on top of the newest work:

1. **Neon's work in, and the look checked** (built 2026-11-30 night, `claude/eagle-nest-life`; the look waits for the
   user): merge `neon/studio`, keeping Neon's clips and 32 nest models with our
   load fixes (BUGS 531; the body plan and the two tools merged by hand); `python tools/body_plan.py check`,
   `clip_check.py martial_eagle` on the 14 new clips; the nest block to `build` 1 to 32, its floors measured, the egg
   placed in each cup. Film Neon's 32 steps in the game from three sides beside today's basket, and a lined and an old
   nest in a real tree with an egg. **The user confirms the look** before anything is built on it. If the basket is
   kept instead, its sticks are split into 32 loads in the viewer's order (a port job, no new look).
2. **The pale young eagle** (stage 3): needs nothing else, so it goes early. Built 2026-11-30 night (teen 20 days at
   0.84 size, 3 days round its nest tree, then away; my picks).
3. **Sitting on the egg.** Built 2026-11-30 night (lands beside it, shuffles over it as she sits, turns it every 1 to 3
   minutes, always stands up before she goes, stands over a pipping egg).
4. **The ground sticks:** the block, laid with the land, shed by `BranchShedding`, food for the termites (`termitefood`
   tests). Built 2026-11-30 night (`claude/eagle-sticks`: `block/EagleStickBlock`, `tree/GroundSticks`, the drop in
   `Forest`'s daily shedding, the laying in `GiantTreePiece`; 3 to 6 laid out to 1.25 times the crown's reach, a drop
   a day at a chance of 0.5 to 1 by the tree's age up to 6 round it, falling through the crown to the ground; as much
   termite food as a dry tuft, not rich).
5. **Building:** the trips for sticks and dead grass, the carried looks, half-built nests in new land, relining, the
   next step each breeding, a broken nest built again. Built 2026-11-30 night (`claude/eagle-sticks`, in
   `EagleMind`'s building part). Changed from the plan: she looks for loads out to her own range (64 blocks, not 48);
   the two birds claim different steps; she waits off the nest (30 s at most, then drops the load) while her mate
   is on it; she lays only once she has relined and he has brought his top-up; she stands beside a stick's middle,
   square onto it, and carries it across her beak as it lay (filmed: walked up its length she stood on its end); the
   load is drawn at half its ground size (at full size the stick block hid her head).
6. **Food for the chick:** the male carrying hares home, her feeding the chick. Built 2026-12-01
   (`claude/eagle-chick-food-b61303`, `EagleMind`'s food part). Changed from the plan: he brings 2 hares a day (then
   hunts for himself) and is not fed by them; she eats from each as she feeds (fed for the day); she calls and gets off
   the nest while he brings one in (two eagles and a chick do not fit in the cup) and comes back to feed; an eagle never
   lands on its mate; the hare is drawn by its own renderer at his feet, its body's middle under them.
7. **Checks:** `land` and `termitefood` tests, every new clip filmed frame by frame in the game (the animation rule), a
   soak for the hares. A full run after steps 3 and 6. Done 2026-12-01: the film `tools/film/eagle_chick_food_frames.film`;
   the hare soak as a game test (`EagleNestTests.stressEagleHares`, run only when named): 1 hare in 8 days, far under the
   guess of 2 more a day, so the hares are safe, but the eagles hardly ever hunt (BUGS 538, fixed 2026-12-21).
