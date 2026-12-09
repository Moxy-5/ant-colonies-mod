# The honey bees in the game: the plan in stages (started 2026-12-07, staged 2026-12-08)

For putting Neon's East African honey bee and its hives into the game (Neon's phase 4, Claude's lane). The user,
2026-12-08: "lets get started on adding the bees to the game ... check the neons handoff and fables work on the bees
... lets plan it out first in stages before we start"; tests on **4 servers** (`tools/run_game_tests.sh 4`), **6 from
stage 4 on** (the user, 2026-12-08: "Do any tests on 6 servers").

## Read first

- Neon's card `docs/handoff/east_african_honey_bee.md` and its plan `docs/plans/east-african-honey-bees.md`, both on
  `neon/studio` (not merged). **Take the bee files file by file** (`git checkout neon/studio -- <files>`), not the whole
  branch: `neon/studio` also holds the honey badger's first stage, the rhinoceros beetle and a remade sun beetle, none of
  them in this plan. The bee files touch nothing else (checked 2026-12-08): the clip file, the drone's and queen's
  models and pictures, the body plan, 3 block states, 50 block models, 3 item models, 15 block pictures, and Neon's four
  makers in `tools/` (`honey_bee_models.py`, `honey_bee_anims.py`, `beehive_models.py`, `beehive_export.py`). The three
  files already here (the worker's model and picture, `beehive/curtain_slots.json`) are the same as Neon's.
- Fable's work (2026-12-07, `claude/bee-cost`, in this line): `docs/research/bee-cost.md` (what the card's drawing
  costs, measured) and the drawing code below ("Ready in the code").

## How real (my reading of the user's own words; say if it is wrong)

Fable's first page said "a colony insect (strict realism)". The user's own words say otherwise twice: the living things
list (2026-11-16) has the honey bee "fun first, not a colony insect", and to Neon (2026-12-06) "realistic as
inspiration, not all in on realism, and really good in Minecraft". CLAUDE.md's rule keeps strict realism for the ants
and termites. So the bees are **fun first, inspired by the real bee**: real behaviours used where they make the game
better, numbers picked for play, no source checking. They do not use the framework's colony brain (that is for ants and
termites and far heavier than a hive needs); a hive is a small record of numbers (stage 2).

The real bee the game borrows from (*Apis mellifera scutellata*, well known): small colonies that swarm many times a
year and leave a home readily (absconding) when food runs out or they are disturbed; nests in tree hollows (baobabs
above all), termite mounds and the ground, and in the open under branches more often than European bees; famously
defensive, many guards out at once and a chase of hundreds of metres; smoke hides their alarm smell so they calm;
no flying at night or in rain; water carried home and wings fanned at the entrance to cool the comb; the death's head
hawkmoth walks in at night smelling like a bee and drinks honey; the greater honeyguide leads honey hunters to hives.

## The plan in stages

Each stage ends with something to see in the game, its tests in a new category `bees` (my pick, so runs stay short),
and a full run at stages 3 and 6 and before any merge into `master` (6 servers from stage 4 on). Every new clip use is checked offline
and filmed frame by frame (CLAUDE.md's rule); the cameras are read through before each first film.

### Stage 1: the hives as blocks (nothing alive yet)

- Neon's bee files taken (above); `ModelFilesTest` and `body_plan.py check` read them as the game will (Neon's exports
  stopped the mod loading twice before, BUGS 531 and 562).
- The three hive blocks: `hanging_beehive` (facing, upper and lower half, `stage_0` to `stage_7`, `raided`,
  `abandoned`), `cavity_beehive_acacia` and `cavity_beehive_baobab` (the same and `opened`), with Neon's models.
- **The bee wall baked into the block's picture** (`BeeWall.quads`, a model that adds the wall to Neon's comb), lit
  from the cell it hangs in (the bench's bees came out black), made when a chunk asks and only a few kept (a mature wall
  is 6.6 MB). A wall state on the block (`full`, `thinned`, `parted`) so the later stages swap it once, not bee by bee.
- `/antcolonies hive <hanging|acacia|baobab> <stage> [facing] [opened]` puts one where you look; a hanging hive only
  under a limb whose wood reaches the block's underside (Neon's collar meets it flush; a gap would show).
- Checked by eye in a film beside Neon's viewer: each stage from below and the side, the facing against `quarterTurns`,
  the cavity's bark beside the new acacias' and the baobab's own bark. **The wings shown both ways** (hard-edged
  cut-out, or see-through in the chunk's sorted layer): the user picks by eye.
- Measured: a frame with five mature hives in view; a hive's chunk part redrawn (Fable: 8.65 ms off the main thread).

### Stage 1, as built (2026-12-08, `claude/bees-blocks`)

- **Neon's files taken file by file** from `neon/studio` (87: the hive and bee models, state files, pictures, the slot
  file, the bee's clips and body plan, Neon's makers in `tools/`, the card and the brief). `body_plan.py check` now
  takes a family plan's two-bone legs (Neon's own rule for the bee, taken with it).
- **The blocks** (`block/hive/`, signed up in `registry/HiveBlocks`): `HiveBlock` (facing, half, the wall state),
  `HangingHiveBlock` (all ten stages; one block for `stage_0` to `stage_2`, two from `stage_3`), `CavityHiveBlock`
  (`stage_1`, `stage_3`, `stage_5` to `stage_7`, `raided`, `abandoned`, and `opened`; always two blocks), `HiveStage`,
  `HiveWall` (`full`, `thinned`, `parted`). The outline is read from Neon's model boxes as the state file turns them
  (`HiveModels`, the one reader of the state files). The two halves go together: break one and the other goes.
- **Where a comb hangs (my pick):** only under a block whose solid box reaches its underside at the middle (a log, a
  bottom slab, a fence, rock); never under leaves, air, a top slab or another hive. Take the wood away and the comb
  falls (it breaks; no drops yet, stage 5 brings honey and wax). The hanging hive's item puts a mature `stage_6`
  (`stage_2`, one block, where there is no room below); the hollows' items put a closed `stage_6` in two blocks.
- **The wall of bees baked into the block's picture** (`client/bee/HiveWallModel`, wrapping Neon's models): each block
  draws the bees whose slots lie in it, turned with its model (checked against Minecraft's own turn in
  `HiveModelsTest`), lit from its own cell (`noOcclusion`, so not black). Made when a chunk asks; the last 24 walls
  kept. `thinned` is the wall after its bees took off (`BeeWall.afterLaunch`), `parted` the smoked wall
  (`BeeWall.smoked`). A hollow shows its 12 guards on the apron closed, 122 bees opened (mature).
- **A hollow wears its trunk's bark (my pick, from the first film):** Neon's acacia bark was warmer and yellower than
  the new acacias' and showed as a patch, so the hollow's bark faces take the picture of the trunk block above or
  below it (umbrella thorn, camel thorn, baobab, any bark age); standing alone it keeps Neon's bark.
- **The commands:** `/antcolonies hive hanging <stage> [facing] [full|thinned|parted]` under the block looked at;
  `/antcolonies hive acacia|baobab <stage> [closed|opened] [facing] [wall]` in place of the block looked at and the one
  under it (the wings' look switch of the first build, `/antcolonies hive wings`, is gone with the user's pick).
- **Tests:** `HiveModelsTest` (every state has its one line in the state file, every model and picture there, the
  hanging hive's lower block from `stage_3` in the state file and the slot file alike, each block draws its share of
  the wall once, the wall and outline turn as Minecraft turns the comb); game tests `HiveTests` in the new category
  `bees` (four: hangs from wood and falls with it, only under wood that reaches the underside, the two halves go
  together, the command hangs one under the block looked at).
- **Filmed** (`tools/film/hive_look.film`, 36 hives: every hanging stage, the four facings, the three walls, the
  hollows open and closed in umbrella thorn, camel thorn and baobab; every shot both wing looks): the bees sit on the
  comb at every stage and facing, lit as the comb is. **Measured:** with up to about 20 hives in view the middle frame
  took 0.66 ms (1 frame in 20 over 1.28 ms): the baked walls cost nothing a frame, as Fable measured.
- **The wings see-through (the user's pick by eye, 2026-12-08: "See-through"):** in the chunk's sorted layer, a golden
  cluster with misty wings (hard-edged they showed as a silvery pattern of wing edges). The only look now; the switch
  and `HiveLooks` are out. It sorts about 900 wing faces a mature hive when the chunk is drawn; filmed again with no
  switch, the middle frame 0.73 ms.
- **Not done here:** Fable's "stamp only the faces that show" for the wall bees, and the redraw time of a hive's chunk
  part, are measured when the hive book starts changing walls (stage 2).

### Stage 2: the hive's life as numbers (the hive book)

- One saved record a hive (the tree book's way, `Forest`): its place and kind, stage, bees, honey, brood, wax, mood,
  its flower spots and its last visit. Worked on every few seconds while its chunk is loaded; caught up by sums when the
  player comes back, nothing at all while away.
- **Food from the real flowers:** the hive reads the open flowers and flowering bushes within its reach from their
  own `nectar` (Neon's woodland plants, the lilies, the raisin bush, the lotus, the horned melon), refreshed once a day.
  Balance (from the woodland's counts): within 32 blocks a woodland hive has about 14 open flowers and 3 bushes in
  flower, within 64 about 55. **My pick: a 48-block reach**, so a hive in the woodland is fed and one on bare grass is
  hungry; the numbers fixed against the counts here.
- **Growing:** a fed hive climbs a stage every 1 to 2 days (my pick: founding swarm to mature in about 10 to 14 game
  days, far faster than real, so the player sees it); a hungry one stops, then shrinks, then leaves (absconding, stage 6).
- The season from the shared source only (`Seasons.now`; today always the rains, so nothing waits); the dry season's
  leaving and swarming waits there for the seasons.
- `/antcolonies hive info` and a day skip for tests; the block's stage follows the numbers.

### Stage 2, as built (2026-12-08, `claude/bees-book`)

- **The hive book** (`bee/HiveBook`, saved with the world as `antcolonies_hives`): a page a hive (`bee/Hive`: its upper
  block, bees, honey, comb built and the next comb's share, flower points, the 16 nearest plants in flower, the day of
  its last look, its clock). A hive put down (its item, the command, `/setblock`) gets a page with its stage's numbers
  (its comb nine tenths full of bees, its store half full; put down thinned, as few bees as its wall shows); taken away,
  its page goes (`HiveBlock.onPlace`, `onRemove`). An empty or raided hive has no page (nothing lives in it yet).
- **Every two seconds** each hive in loaded land is worked on: its look round its land goes on 4 chunks, its numbers
  are lived from its clock to now, its block shows them. Land unloaded, nothing is done; loaded again, the time away is
  caught up by the same sums at once. **The clock is the shared day clock** (`Colony.dayTimeAt`): a night slept through
  passes for the hives too, a stopped day stops them (the films), a game test reads its own clock (so tests stay apart).
- **The look round its land** (`bee/FlowerSurvey`): within 48 blocks across and 32 up or down, only loaded land, a
  chunk's parts whose block list has no flower passed over. Points from a new socket, `block/plant/Blooming`, answered
  by every plant's root block: a woodland flower, a river lily, the lotus (bud or open) and the horned melon in flower
  1; a woodland bush, the raisin bush and the impala lily in flower 3 (my pick); Minecraft's own flowers 1 a flower (my
  pick: a player can feed a hive by planting some). Once a game day; a new hive's first look takes about half a minute
  and it lives from then on.
- **The sums** (`bee/HiveLife`, every number my pick, `HiveLifeTest`): honey in a day the lesser of 0.06 kg a flower
  point and 0.0003 kg a bee; eaten 0.0001 kg a bee; what is spare goes into the store and raises bees (at most 30% a day,
  by the spare share), until the comb is full of bees; then with 30% of a full store they build the next stage's comb
  (1.5 days, 0.4 kg honey a day). Comb holds 4,000 bees (a cluster) to 12,000 (mature), stores 1 to 15 kg. Short, they
  eat the store; with none they die off up to 20% a day; under 800 bees the hive has died out. The hours and the rain
  are not in the sums (a day's income spread over the day; they matter to the bees seen flying, stage 3). Stepped an
  hour at a time at most, so days caught up at once come out as lived in sight (checked).
- **The balance, measured:** woodland (52 points) a new swarm is mature in about 10 days, a stage every 1.5 to 2 days,
  its store full a week later; open savanna (12 points) it stops at stage 3; no flowers, a mature hive eats its store
  in about 7 days, thins about 3 days later and is gone in about 20, a new swarm in about 9.
- **The block follows** (`HiveBook.show`): stage from comb (a hollow's 1, 3, 5, 6), both halves changed in place, a
  hanging comb taking the block under it from stage 3 (with no room under it, my pick: it stops at stage 2); the wall
  thins under half the bees its comb holds and fills again over 60%; a parted (smoked) wall and stage 7 are left to the
  later stages. Died out: a comb of 3 or more (or any hollow) is left `abandoned`, a small hanging one (one block) is
  gone. **"Shrinks" is the wall thinning:** the comb stays as it is (real comb does not melt away); the stage does not
  go down.
- **The season:** not read here. The flowers already bloom by the shared season (the lotus and the raisin bush rest in
  the dry season), so the hive feels the dry season through them; its own dry-season leaving waits for stage 6.
- **Commands:** `/antcolonies hive info` (the numbers of the hive looked at), `/antcolonies hive days <days>` (it
  lives that many days at once, then shows them).
- **Tests** (`bees`, 10 in all on 4 servers): a hive's page put and taken; a fed swarm mature in 14 days with its lower
  block, stopped at stage 2 by a stone under it; no flowers: thinned at day 12, empty by day 32, a small comb gone, a
  hollow empty; five days away caught up on its next turn; the look counting poppies, a dandelion, a rose bush once, a
  daisy in flower and not, a raisin bush in flower; the two commands. `HiveLifeTest` (8) for the balance.
- **Filmed** (`tools/film/hive_book.film`): a swarm under a log with 56 poppies, the clock moved on 2, 6 and 12 days:
  it counted the 56 points by itself and showed stage 1, stage 3 (two blocks) and stage 6 (12,000 bees, 14.1 kg).

### Stage 3: the real bees (the "hero" bees)

- `honey_bee` as a real mob on the small creatures' kit (`SmallCreature`, as the sun beetle), Neon's 12 clips, the
  stinger and pollen baskets shown only when the card says, see-through wings.
- **Flight:** the sun beetle's `BeetleFlight` (a planned line up, level and down) made shared for any small flier if it
  fits the bee, never a copy (two fails on it and it is rethought).
- **What they do, each for a real reason:** by day and dry weather only, 4 to 8 a hive by its size, spawned at the
  hive within 32 blocks of a player and gone past it: guards at the entrance (`entrance_fan` when hot), foragers flying
  to the open flowers the hive knows (landing on Neon's flower perches, `flower_forage`, a sip taking the flower's
  nectar down), water carriers at the nearest water on hot days, foragers home with pollen showing and a few dancing
  on the comb (`waggle_dance`) when they found rich flowers. A couple of drones at a mature hive in the afternoon.
- **The cap** (my pick, Fable's third): at most 10 real bees for all hives within 32 blocks of a player together, so a
  wild hive is never short (wild hives stand far apart) and a crowd of hives never multiplies the cost.
- Its own spawn rule: only from a hive, never the world's spawner (so not in a spawning group; written in
  `docs/LIVING-THINGS.md`).
- Measured: the real bee's cost a frame and a tick (Fable worked it out at 35 to 75 microseconds; now measured).

### Stage 3 in parts (planned 2026-12-08, before building; my picks, the user: "Yes, start stage 3")

**Two changes to the plan above, and why.** (1) The bee is its own light class (`animal/HoneyBeeEntity`), not on the
small creatures' kit: the kit is for walkers (gaits, block moves, the life kit, the spider's duets) and a hero bee
never walks a route; it flies, clings and sits, so every part of the kit would be switched off. (2) Its flight is not
`BeetleFlight`: that plans one straight climb, level and descent with open sky over both ends, and a hive hangs under
a limb and sits in a trunk under a crown, so the climb would go through the tree (the line is refused and the bee
could never leave). The bee plans a route through the air cells round the tree (Minecraft's own flying route finder,
for the cells only) and flies it as one smooth curve at a steady pace (`animal/BeeFlight`).

- **A, the bee itself:** `honey_bee` (the worker; a drone is the same mob drawn with the drone's model), Neon's model
  and 12 clips at the card's scale, wings see-through, the stinger hidden (stage 4 shows it), the pollen baskets shown
  only on a forager coming home. Its places: **on the comb** at a curtain slot, drawn clinging at the comb's slant as
  the wall's bees are (the wall's own basis, `BeeWall.cling`), a little proud of the wall; **on a hollow's apron**;
  **on a flower** at Neon's flower perches (every woodland plant, lily, lotus, melon has them; a Minecraft flower its
  top); **at water**, on the bank beside it. Takeoff and landing played on the spot; `hover_fly` near its spot,
  `cruise_fly` between (4 blocks a second, my pick). Not saved with the world (a hive sends new ones), never pushed.
- **B, the hive sends them:** by day (6:30 to 18:00) and dry, a hive within 32 blocks of a player (a spectator too,
  changed while building: the bees are looks only, and the user explores in spectator) has 4, 6 or 8 out by its comb (0 to 2, 3 to 4, 5 to 6); at most 10 for all hives within 32 blocks of a
  player together, the nearest hive first. At dusk, in rain or with no player near, they fly home and go in; a bee
  whose hive is gone is gone. They come out of the curtain or the slit and go back into it.
- **C, what each does, each for a reason:** *guards* (2 at a hollow's apron, 1 or 2 on a hanging comb's curtain) sit
  in `idle_crawl`, fanning (`entrance_fan`) in the hot hours (11:00 to 16:00; "of a warm land" dropped while building,
  one rule fewer); *foragers* fly to one of the flowers the hive found, land on a perch, sip (`flower_forage`, about 5
  s; the river lily's nectar, the moth's 3 sips a morning, is not taken yet: bees would empty a lily patch near a hive
  every day before the moth comes at dusk, so the moth's step balances the two feeders together), fly home with pollen
  showing, and, when the hive's flowers are rich (30 points or more), dance on the comb (`waggle_dance`, four rounds,
  7 s: two were too short to see) before going in; on a hot afternoon one forager fetches
  water instead; a *drone* or two from a mature hive fly a loop high over it from 14:00 to 17:00.
- **D, the checks:** every clip use checked offline (`clip_check.py honey_bee`), the clinging drawn and filmed frame by
  frame from three sides, the flights filmed in a tree's crown; the spawning check list (the bee is in no spawning
  group; only hives make them).
- **E, tests and measures:** `bees` tests (bees out by day near a player, none at night, in rain or far; the cap of 10;
  a forager reaches a flower and comes home; guards stay at the entrance; a hive taken away takes its bees); a full
  run on 4 servers (the plan's rule at stage 3); a frame and a tick with 10 bees out measured.

### Stage 3, as built (2026-12-08, `claude/bees-real`)

- **The bee** (`animal/HoneyBeeEntity`, `client/HoneyBeeModel`, `HoneyBeeRenderer`): `honey_bee`, its own light class on
  `PathfinderMob` with no game movement (it places itself each tick: no gravity, no pushing, no collision), Neon's
  worker model and 8 of its clips (`idle_crawl`, `flower_forage`, `entrance_fan`, `waggle_dance`, `takeoff`,
  `hover_fly`, `cruise_fly`, `land`) at the card's scale 0.142, wings see-through, stinger hidden, pollen baskets only on
  a forager coming home; a drone drawn with the drone's model. Never saved (`noSave`), tracked 4 chunks; no spawn egg,
  no spawning group (`docs/LIVING-THINGS.md`); a bee whose hive is gone (taken away, died out, `/summon` with none) is
  gone at once.
- **Its places:** on the comb at the wall's own curtain slots (read on both sides now, `bee/HiveSlots`, so a real bee
  lands where the wall's bees sit), 0.06 out on them, clinging at the wall's slant (the wall's own basis turned into the
  bee's body turn, `HiveSlots.cling`); on a hollow's landing apron (Neon's `exterior_slots`, turned with the block's
  facing); on a flower at its plant's flower points (a new `Blooming.flowers`: the lilies' and raisin bush's perches,
  the block's middle for the rest; Minecraft's flowers their head); at water on the bank beside it, facing the water
  (the hive's look now also keeps the nearest still water with a bank within its reach, `Hive.water`).
- **Takeoff and landing on the spot:** off the comb 0.6 out along the way out of it, righting itself from its slant to
  upright over the takeoff's 11 ticks; the landing the same the other way (10 ticks); onto a flower or bank from 0.4
  over it. The body's turn is the server's (`DATA_SURFACE`), eased by the renderer.
- **Flight** (`animal/BeeFlight`): a straight line when it is clear, else a route through the air cells round the tree
  (its own search over cells its body fits, corners pulled straight), flown as one smooth curve at 4 blocks a second,
  slowing to a hover at its end; through no solid block, water or leaves (plants and the hive's own blocks let it by).
  A flight it cannot keep (a block put in its way) ends and it heads home; the fourth such and it is gone.
- **The hive sends them** (`bee/HiveBees`, every second): as planned (6:30 to 18:00, dry at the hive, 32 blocks, 4, 6
  or 8 by comb, 10 for all the hives near a player, the nearest first), one bee out a second until its share is out; the
  share guards first (1 on a comb of 1 or 2, else 2; 2 on an apron), then 2 drones (mature, 14:00 to 17:00), 1 water
  carrier (hot hours, water known), the rest foragers (flowers known). Over its share, at dusk or in rain the last sent
  fly home; a bee more than 48 blocks from every player is gone. A spectator counts as a player.
- **What each does:** a guard sits low on the curtain (or the apron), turning now and then (10 s), fanning in the hot
  hours (11:00 to 16:00); a forager flies to one of its hive's flowers, lands, sips 5 to 7 s (`flower_forage`), half the time a
  second within 6 blocks of the first, flies home with pollen showing and, when its hive has 30 flower points or more, dances
  four rounds of the waggle (7.2 s) on the comb before it goes in (a hollow's dance inside, unseen); a water carrier drinks 8 to 10 s at the bank and
  goes in; a drone flies one loop through four points on a ring 6 to 9 blocks out, 8 to 12 over a mature hive (in open sky), and goes in. Going in: onto the comb, a moment's settle, gone.
- **Checks:** `clip_check.py honey_bee` (9 clips and every switch the bee plays, 0 flagged). Filmed frame by frame
  from three sides (`tools/film/honey_bee_frames.film`, `honey_bee_guards.film`): the guard clinging, the takeoff (out
  along the comb's way out, righting itself), the cruise, the landing on a poppy, the sip, the landing on the comb, the
  dance, the guards on each side clinging and fanning. Two odd pictures were the film's camera losing its bee as its
  clip ended (its `aim` asks for the clip), not the bee: a test now measures every bee every tick and finds no move
  larger than its cruising speed. The film's "inside" lines are guards touching their own hive block's outline, as
  they must to sit on it.
- **Tests** (`HoneyBeeTests`, `bees`): bees out by day near a player and in at dusk (none at night); the cap of 10, the
  nearest hive's full 8 first; a forager at a flower, home with pollen and dancing, never a jump; a forager out of a
  leafy crown (leaves over the comb and round three sides to the ground, its poppies behind them) and round to its
  flowers, never flying through a block (instead of the plan's film in a crown: a test says it every tick); a hollow's guards on
  its apron and its bees gone with it; a water carrier drinking on the bank in the hot hours; a mature hive's drones
  high over it in the afternoon; the water found by the look. Rain is not tested (it would rain on every test).
- **Measured:** a tick, `HoneyBeeTests.whatTheBeesCost` (three mature combs, 18 poppies, a player: the cap's 10 out):
  9.9 bees on average cost 0.22 ms a tick (22 microseconds each, their flights' route planning in it) and the hives'
  sending 0.02 ms, about half a hundredth of a tick's 50 ms. A frame, `tools/film/honey_bee_view.film` (the same three
  combs from 4.5 blocks, about 3,000 frames each): the middle frame 1.64 ms by day with the 10 out, 0.77 ms at night
  with all in, so about 0.9 ms for the 10 (about 87 microseconds a bee, a little over Fable's 35 to 75; the day's sky
  is in the difference too, so it is the most they cost). The cap keeps it there however many hives are near.
- **Not in this stage:** sound (the swarm's buzz is stage 4's), the river lily's nectar (balanced with the moth), the
  stinger, the hive's anger, smoke.

### Stage 4: the hive defends

- **The moving wall bees** (the shimmer, Fable's open call; my pick, the way Fable found cannot be seen): drawn by
  `BeeBatch` only on hives within about 16 blocks, so a calm wall close up is never a still carpet.
- **What angers it** (my picks): hitting or breaking the hive, a shot into it, an explosion near it, or a player
  standing within 3 blocks of the comb unsmoked. First the warning: the curtain ripples, 20 or so guards buzz the
  intruder for about 5 seconds; leave and it calms. Animals do not anger it yet (the honey badger later).
- **The eruption:** the wall thins (one swap to `thinned`) and about 100 to 120 bees pour off in one swarm (one
  `AngryBeeSwarm` entity on the server, drawn by `BeeBatch`, one buzz sound), the hollow round the player's face so it
  never blinds; 4 to 6 real guards land on the player and sting (`cling_sting`, the hit at tick 9) or dive (`dive_sting`,
  tick 10).
- **The chase:** 40 to 60 blocks from home; diving into water ends it (the swarm hovers over the water, then goes
  home); home again, the bees re-settle and the wall fills (`full`).
- **Stings** (my pick, tuned in play): half a heart and a little poison a sting, so a whole swarm is dangerous to a
  player without armour but outrun to water or 60 blocks away.
- Measured: an angry hive beside four calm ones (Fable: about 0.3 to 0.7 ms a frame for the swarm).

### Stage 4 in parts (planned 2026-12-08, before building; my picks; the user: "Lets plan out stage 4 of the bees")

The real bee it borrows from: the guards at the entrance meet an intruder first; disturbed, they give off an alarm smell
that calls out hundreds more, who fly at the face and at dark moving things, buzzing and butting before they sting; the
sting is barbed and tears out, so a bee that stings a mammal dies (Minecraft's own bees die after stinging too, so
players know it); they chase far, wait over water for a diver, and a disturbed colony stays touchy for a while.

**Four changes to the plan above, and why.** (1) **The bees that sting die**, and each new stinger comes out of the
swarm cloud, not from the hive: stings come as fast 40 blocks out as at the hive, and the swarm thins as it stings (the
colony pays for its defence). (2) **The damage is one rhythm, not a sum of every bee's cycle:** the swarm hands out a
sting every 2.5 s while its target stands or walks, every 4 s while it sprints (a dive at a runner), and its stingers
take turns doing them (one number to tune instead of many pushing on each other; the game balancer's rule). (3) **The
shimmer is a second layer of crawling bees over the baked wall,** never taken out of it: a bee out of the bake costs a
chunk redraw (the plan's own "a bee is either in the wall or in the batch"), and a real curtain is many bees deep, so
crawlers on top look right. (4) **A hive defends at any hour and in any weather;** only its calm bees keep to day and
dry (one rule fewer, and a hive hit at night should still answer).

- **A, the hive's mood (server, `bee/HiveDefence`; not saved: a reload finds every hive calm):** calm, warning,
  angry, home again, touchy. **What angers it:** a player hitting it (starting to break it) or breaking it, a
  projectile into it, an explosion within 6 blocks, a player within 3 blocks of its comb. Survival, adventure and
  creative players all anger it (creative so the user sees it all; a creative player is never hurt); a spectator never
  (so the film camera never does). Animals not yet (the badger later). **The warning** (a player within 3 blocks): 5 s;
  gone beyond 6 blocks in that time and it calms; still within 3 at the end, closer than 1.5, or hitting it, and it
  erupts. Hits, shots, blasts and breaking skip the warning. **Touchy:** for 60 s after its swarm is home, coming within
  3 blocks erupts at once. A broken hive's swarm erupts with no home: it chases, then is gone. While the mood is not
  calm the hive book leaves the wall as the defence set it (the hive book's `show` already leaves a parted wall alone;
  the same hold).
- **B, the swarm (`animal/AngryBeeSwarm`, one light entity a hive, not saved, no collision, never pushed):** its home
  hive, its bees (the slot file's own `launched` of its wall: 49 for a founding cluster, 120 for a mature comb), its
  target, its state: **warn** (20 guards round the intruder's head), **pour** (the wall swaps to `thinned` once and the
  bees stream off it onto the target over a second, lowest launch rank first), **chase** (its middle on the target's
  head at 5 blocks a second, my pick: between a walk, 4.3, and a sprint, 5.6, so walking you are caught and sprinting you
  slowly get away), **wait** (over water, 5 s, when the target's head goes under), **home** (back onto the comb; the
  wall swaps to `full` once all are on), then gone. Chase ends: the target 50 blocks from home (my pick inside the
  card's 40 to 60), under water, dead, gone or a spectator. One swarm a hive; a target is kept till the chase ends.
- **C, the swarm drawn (`client/bee/SwarmRenderer`, the bench's way):** one `BeeBatch` pass a frame from
  `RenderLevelStageEvent` (`AFTER_ENTITIES`); the swarm entity's own renderer draws nothing. The cloud is the bench's:
  bees on orbits 0.68 to 3 blocks round the target's head, bobbing, wings up and down by turns; the card's hollow eye
  (no bee within 0.68 of the camera) so it never blinds; a bee inside a full block is left out. Pouring, each bee flies a
  curve from its own slot to its place in the cloud; home, the reverse onto its slot. **The buzz:** one sound a swarm
  that follows it (Minecraft's own angry bee loop, louder with more bees; its calm loop, softer, in the warning), and
  Minecraft's sting sound at each sting.
- **D, the moving wall and the warning's ripple (client):** hives within 16 blocks of the camera (found once a second
  from the loaded chunk parts, passing over parts with no hive block) get their crawlers: about 15 in 100 of the wall's
  slots (picked by each slot's own `phase`) drawn as a second layer a bee's thickness out, each crawling a slot or two
  over the comb on Neon's `walk` clip (its poses baked once, a tick apart, at its own pace, 0.1065 blocks a second, so
  no feet slide), resting between, now and then a wing flick. **The ripple** in the warning: a wave of raised wings
  sweeping down the curtain every 0.8 s over the crawlers and the warning's guards rising off the comb.
- **E, the stingers (real bees, a new job `defender`):** at the eruption the hive's own bees out become defenders (the
  guards first: the real first responders); the swarm keeps 4 real defenders round its target, before any other bee of
  that player's cap of 10, each new one coming out of the cloud (the swarm one bee fewer). A defender hovers and darts
  round the target's head (`hover_fly`, `cruise_fly`), and when the swarm hands it the next sting: on a target standing
  or walking it lands on one of six cling points (shoulders, upper arms, back, chest; turning with the body) and plays
  `cling_sting` (the hit at tick 9), riding the target while it clings; on a sprinting target it plays `dive_sting`
  from the air (the hit at tick 10). Then it drops off dying (`death`). The stinger is shown only in those two clips (the
  card). **A sting:** half a heart as Minecraft's sting damage (armour lessens it) and Poison I for 2 s (none on easy).
  **Balance (my picks):** a sting and its poison take about 2 health (a heart); standing in the swarm without armour
  that is about 0.8 health a second, dead in about 25 s; sprinting the 50 blocks away (about 9 s) costs 2 to 3 hearts;
  iron armour roughly halves the sting's own part (not the poison).
- **F, the command:** `/antcolonies hive anger [target]` angers the hive looked at at a target (default yourself),
  for the films (a film target is a still mob, the camera being a spectator) and for trying it.
- **G, checks, tests, measures:** `clip_check.py honey_bee` with the new switches (`idle_crawl -> cling_sting`,
  `land -> cling_sting`, `cling_sting -> hover_fly`, `hover_fly <-> dive_sting`, `cling_sting -> death`,
  `dive_sting -> death`); films frame by frame from three sides (the warning's guards and ripple, the pour off the
  wall, the cloud, a defender landing on and stinging a film target and dropping, the swarm home and the wall filling,
  the crawlers on a calm wall); `bees` tests on 4 servers (a hit erupts: wall thinned, swarm out, defenders; the
  warning and the eruption when one stays; walking off in the warning calms; creative warned and unhurt; a spectator
  never; an arrow and an explosion anger it; the chase ends past 50 blocks and under water and the wall fills at home;
  stings hurt a survival player at the rhythm and each stinger dies; the cap of 10 with defenders first; a broken
  hive's swarm). Measured: a frame with one angry hive beside four calm ones, and a tick.

### Stage 4, as built (2026-12-08, `claude/bees-defend`)

- **The hive's mood** (`bee/HiveDefence`, every 5 ticks; not saved, a reload finds every hive calm): calm, warning,
  angry, touchy. A player within 3 blocks of the comb (from its middle to the nearest part of the body) is **warned**
  for 5 s; gone past 6 in that time it calms, still within 3 at the end, closer than 1.5 or hitting it, it **erupts**.
  A hit (starting to break it), breaking it, a player's shot into it (an arrow, a trident, a snowball) and a blast within 6 blocks erupt it
  at once (the blast at whoever set it off, else the nearest player within 16 blocks). Survival, adventure and creative players anger
  it; a spectator never. Any hour, any weather. Home again, it is **touchy** for 60 s: coming within 3 erupts it with
  no warning. A broken hive's swarm erupts with no home: it chases, then rises and is gone. While its swarm is out the
  hive book leaves its wall as the eruption set it (`HiveDefence.holdsWall`); home, the book judges it again at once and
  the stings given come off its bees.
- **The swarm** (`animal/AngryBeeSwarm`, `angry_bee_swarm`: one light entity a hive, never saved, never hit or pushed,
  no spawn egg): warn (20 guards round the intruder's head, flying off at 6 blocks a second), pour (the wall swaps to
  `thinned` once; its bees stream off over a second, lowest launch rank first, each from its own slot), chase (its
  middle on the target's head at 5 blocks a second), wait (5 s over the water while the target's head is under), home,
  land (each bee back onto its own slot), settled (the wall `full` again), then gone. The chase ends 50 blocks from home,
  under water after the wait, or with the target dead, gone or a spectator. Its bees: the slot file's own `launched`,
  **119 on a mature comb** (229 slots; the plan's 120 was a round number), 49 on a founding cluster.
- **The stingers** (`animal/BeeDefender`, the bee's new job `defender`): at the eruption every bee of the hive out
  becomes one (the guards first); the swarm keeps 4 round its target, before any other bee of that player's cap of 10,
  each new one out of the cloud (the swarm one bee fewer). It hovers and darts round the target's head (`hover_fly`,
  `cruise_fly`, 6 blocks a second); handed the sting, it lands on one of six cling points (shoulders, upper arms, back,
  chest, turning with the body) and plays `cling_sting` riding the target, the hit at tick 8, or at a runner dives at
  its face (`dive_sting`, the hit at tick 9; the clips' own ticks, their stinger out furthest there); then drops off
  dying (`death`). **The rhythm:** one sting every 2.5 s at a target standing or walking, every 4 s at one sprinting,
  and **one sting on its way at a time** (new: a stinger that could not reach gave its sting back and the swarm handed
  the next while another was still flying in, two stings 15 ticks apart). A stinger that cannot reach its point in 2.5 s
  gives the sting back. **A sting:** 1 health (half a heart) as Minecraft's sting damage, armour lessening it, and
  Poison I for 2 s (none on easy or peaceful); **a creative player is stung but never hurt and never poisoned** (the
  plan said only "never hurt"). The stinger is shown only in the two sting clips.
- **Drawn** (`client/bee/SwarmRenderer`, one `BeeBatch` pass a frame after the entities; the swarm's own renderer draws
  nothing): the bench's cloud (orbits 0.68 to 3 round the target's head, 0.68 to 1.6 in the warning, bobbing, wings up and
  down by turns, the hollow eye), each bee leaving its slot on a bowed curve and landing back on it; a bee inside a full
  block left out. **The buzz** (`client/SwarmBuzzSound`): Minecraft's calm bee loop in the warning, its angry loop once
  it erupts, louder with more bees, fading as they land; Minecraft's sting sound at each sting.
- **The moving wall** (`client/bee/WallCrawlers`, D): hives within 16 blocks of the camera (looked for once a second in
  the loaded chunk parts that may hold a hive block) get crawlers, 15 in 100 of the wall's slots (by each slot's own
  `phase`), a bee's thickness out, each walking a slot over to a neighbour of the same slant on **Neon's `walk` clip
  itself** (its 12 poses baked from GeckoLib's clip a tick apart, `BeeFaces.walk`, at the clip's pace, 0.1065 blocks a
  second, so no feet slide), turning on the spot first, resting between, a wing flick now and then. **The ripple** in the
  warning: a band of raised wings sweeping down the curtain every 0.8 s (drawn only for the wall bees within the band, 40
  in 100 of the slots).
- **The command** (`/antcolonies hive anger [target]`, `/antcolonies hive warn [target]`): the hive looked at erupts at a
  creature (you if left out) or warns it first.
- **My picks** (fun first, tuned in play): the numbers above (3, 1.5 and 6 blocks; 5 s; 60 s; 50 blocks; 5 blocks a
  second; 2.5 s and 4 s; 4 stingers; half a heart and 2 s of poison).
- **Checks:** `clip_check.py honey_bee --switches`: 26 clip changes the bee plays, 0 flagged (new: `cling_sting` and
  `dive_sting` into `death`, `cruise_fly` into `dive_sting` and `land`, `land` into `hover_fly`). Filmed frame by frame from three sides (`tools/film/hive_defence_frames.film`): the crawlers on a calm wall (turned across the grain, a wing flick now and then); the warning's guards rising off the comb to the villager's head and home again; the ripple (a band of raised wings moving down the comb, subtle at 3 blocks); the pour (bees streaming off the comb's bottom and sides, the wall thin behind them from the fifth to seventh picture, its chunk redrawn); the cloud round the villager's head; a stinger clinging on the back, the chest, each upper arm, head up and wings spread; one dropping off red (Minecraft's own death flash) along the arm and lying at the feet; the swarm landing back on its slots and the wall full again. Its checks: no bee part in any block but guards touching their own comb's outline (as stage 3); its "jumps" all real moves at flying speed (a stinger arriving on the body and pulling off, 0.07 to 0.13 blocks a tick), none a snap. Found by filming: the first film angered nothing (its comb camera looked 10 degrees down and the hive command's ray passed under the comb; now 9 up), and a dying bee told the camera its sting clip (now `death`, `HoneyBeeEntity.filmFacts`).
- **Tests** (`HiveDefenceTests`, `bees`, 11): a hit erupts (119 bees, the wall thinned in both blocks and kept so, 4
  stingers); a creative player warned for 5 s and, staying, erupting it, stung and unhurt; walking off in the warning
  calms it; a spectator never angers it; an arrow and a blast anger it; the chase ends past 50 blocks, the wall full at
  home and the hive touchy; it waits over the water for a diver, then goes home; stings at the rhythm (every gap 1.5 s or
  more, 2.25 to 4.5 s on average) and each stinger dead; the cap of 10 with the stingers first; a broken hive's swarm.
  All 29 `bees` tests pass on 4 servers, and again on 6 after the user's change (the last code change in). **A test's targets stand 3 blocks or more in from the arena's edge:** its
  barrier wall turned a stinger back for 2.5 s (the first run's long gaps).
- **Measured:** a tick, `HiveDefenceTests.whatAnAngryHiveCosts` (an angry hive at a villager beside four calm ones, the
  cap's 10 out): a swarm of 94 after 22 stings and 10 real bees, 0.34 ms a tick, the hives' sending 0.03 ms. A frame, `tools/film/hive_defence_view.film` (five mature combs under one log, the villager between them and the camera 9.5 blocks off, about 3,000 frames each): the middle frame 3.09 ms with all five calm (the cap's 10 bees out, crawlers on all five walls), 3.78 ms with the middle one erupted at the villager (its swarm, 4 stingers, 6 calm bees, the other walls' crawlers): about 0.7 ms for an angry hive, the top of Fable's 0.3 to 0.7. The crawlers' own part is not measured apart (stage 3's three combs and 10 bees drew 1.64 ms from closer, with no crawlers).
- **Your calls, to confirm:** the ripple is subtle at 3 blocks (a band of raised wings; it could be made bolder); the numbers above; a creative player stung but never hurt.
- **Not in this stage:** animals angering it (the honey badger later), smoke (stage 5).

### Stage 5: smoke and the harvest

- **Smoke calms:** a lit campfire under the hive (Minecraft's own rule for its bees, so players know it) parts the
  curtain (the `parted` wall, a third of the bees kept, Neon's `smoked_keep_ratio`), the combs show, no eruption.
- **Taking honey:** a cut takes comb from the hive's honey: Minecraft's own honeycomb, and honey bottles with an empty
  bottle (my pick: no new items, so candles, honey blocks and every recipe players know work). Without smoke, an
  eruption. A hive cut too often goes hungry and in the end leaves (stage 6).
- **The cavity opened:** breaking into a cavity hive's bark (`opened`) shows the combs and the queen on Neon's queen
  perch (the queen as a real mob, `honey_bee_queen`).
- An abandoned hive gives wax only and is safe.

### Stage 5 in parts (planned 2026-12-08, before building; my picks, scheduled by the user)

The real bee it borrows from: smoke hides the guards' alarm smell and sends the bees into the comb to gorge on honey,
so a smoked colony is quiet and the comb shows; honey hunters in East Africa smoke a hive, cut out the honey comb and
leave the brood; a colony robbed too often runs short and leaves (absconding, stage 6); breaking into a hollow lays its
combs bare, the queen among her nurses on the brood comb; an empty comb left behind is only wax. Minecraft's own beehive
is the rule players know: a lit campfire under it, shears for comb, a bottle for honey, and without smoke the bees
attack. **One change to the plan, and why:** the queen is never saved and is kept on an opened live hollow by the
hives' sending (as the real bees are), not spawned once at the moment of opening: a hollow put down opened by the
command, or loaded again, shows her too, and nothing can leave a hive with two.

- **A, smoke (`bee/HiveSmoke`, the one judge):** a hanging comb is smoked when a lit campfire (or soul campfire) is
  under its lowest block by Minecraft's own rule for its bees (`CampfireBlock.isSmokeyPos`: within 5 blocks below,
  through blocks that let smoke by); a hollow, when one burns on the ground in front of its entrance (my pick: 1 to 3
  blocks out from its face, one to either side, at its lower block's height or one under: the honey hunter's fire at
  the slit; there is nothing under a hollow but its trunk). Nothing else counts (my pick: a grass fire near a hive is
  stage 6's reason to leave, not to calm). **The wall:** the hive book's `show`, the one place that judges a wall,
  parts it while smoked (`parted`, the slot file's 34 in 100 kept up at the crown) and judges it again (full or
  thinned) when the smoke is gone; an angry hive's wall stays as its eruption set it until its swarm is home. Looked at
  every 5 ticks with the tempers, so a fire lit under it parts it within a quarter second. **The calm:** a smoked hive
  is never warned or angered (hits, shots, blasts, breaking, cutting); a warning under way calms, a touchy hive is calm
  at once; it sends no bees and its bees out fly home (its share is none). Its swarm out keeps chasing (the smoke is at
  the hive) and lands on a parted wall.
- **B, the bees going in (client, `client/bee/WallCrawlers`):** the wall parting is one swap, so the bees it leaves out
  would vanish at once; for 4 s after a wall near the camera parts, each of those bees is drawn scrambling up the comb
  to the nearest kept bee in short fluttering hops (wings up and down by turns, a little off the comb), lowest first,
  and is gone into the crowd there. The smoke clearing fills the wall in one swap (my pick: nothing to bridge it, the
  bees are simply back).
- **C, the harvest (`bee/HiveHarvest`; Minecraft's own items, no new ones):** right-click the comb of a hanging hive or
  an opened hollow: **shears cut comb**, 3 honeycomb for 1 kg of the hive's honey (Minecraft's beehive gives 3); **an
  empty bottle takes honey**, a honey bottle for 0.5 kg. Under the honey a cut needs, nothing comes (the store is
  empty). Each take goes on the hive's page (`cuts`, and the day clock of the last, `lastCut`, saved) for stage 6.
  Unsmoked, the take still comes and the hive erupts at the taker (stage 4). A closed hollow gives nothing to shears or
  a bottle: its combs are inside the bark. **Balance:** a woodland hive brings in about 3.6 kg a day and eats 1.2, so
  about 2 cuts a day can be taken for good; its full store (15 kg) is 15 cuts; the open savanna's hive (12 points, 0.7
  kg a day) about one cut in 2 days. Sound and look: Minecraft's shear and bottle sounds, honey dripping off the comb.
- **D, breaking into a hollow:** breaking a closed hollow's bark (either block) opens it (`opened`, both blocks) with
  the break's crumbs and sound instead of taking it away; it counts as a take on its page, and unsmoked the hive
  erupts (stage 4's break). Breaking an opened hollow or any hanging hive takes it away, dropping its comb's wax:
  3 honeycomb a block of comb (a founding cluster, stage 0, has none).
- **E, the queen (`animal/HoneyBeeQueenEntity`, `honey_bee_queen`):** Neon's queen model at the card's scale (0.142,
  0.34 blocks long), never saved, no spawn egg, no spawning group, not hurt (a hit on her is a hit on her hive). Kept
  on every opened live hollow whose stage has Neon's `queen_perch` (stages 3, 5, 6, 7 and raided) within 32 blocks of a
  player, by the hives' sending once a second; gone with her hive, its page or the players. She clings on the perch,
  the middle comb's front edge, head up, belly to the comb (the slot file's way for its nurses). **For a reason:** a
  laying queen walks the brood comb cell to cell, so she rests in `idle_crawl` 6 to 12 s, walks 0.12 up the comb on
  `walk` at its own pace (0.1065 blocks a second, no slide), turns round on the spot (`walk`, 1.2 s), walks back down and
  turns again (my picks).
- **F, the abandoned hive:** no page, so no bees, no temper, no queen. Shears on its old comb take it all: 3 honeycomb
  a block, the comb gone (a hanging one taken away; a hollow's two blocks filled with the trunk's own wood above or
  below it, else air). An empty bottle gets nothing (dry wax). A raided hive the same (the badger's leavings).
- **G, the command:** `/antcolonies hive info` shows the cuts and whether it is smoked; `/antcolonies hive cut
  comb|bottle` takes from the hive looked at as if by the player (for the films: a spectator camera takes it with no
  eruption, as the spectator never angers a hive).
- **H, checks, tests, measures:** `clip_check.py honey_bee idle_crawl walk --model honey_bee_queen --switches` (her
  two clips and their switches); filmed frame by frame from three sides (cameras read through first): a campfire lit
  under a mature comb and the curtain parting (the bees going in), a smoked cut (the comb's honeycomb out, honey
  dripping), an opened hollow with its queen resting, walking and turning. `bees` tests on 6 servers: smoke parts the
  wall and a player beside a smoked hive is never warned; a cut and a bottle take honey off the page and give
  honeycomb and a honey bottle; a cut without smoke erupts the hive; an empty store gives nothing; breaking a closed
  hollow opens it and its queen comes; an abandoned comb gives wax and never angers; the smoke gone, the wall full
  again. Measured: a frame with five smoked combs against five calm ones (`tools/film/hive_smoke_view.film`), and the
  tick with smoke judged.

### Stage 5, as built (2026-12-08, `claude/bees-smoke`)

- **Smoke** (`bee/HiveSmoke`, the one judge): a hanging comb by Minecraft's own rule (a lit campfire or soul campfire
  within 5 under its lowest block, `CampfireBlock.isSmokeyPos`); a hollow by a lit campfire 1 to 3 blocks out in front
  of its entrance, one to either side, at its lower block's height or one under (my pick). Nothing else counts. **The
  wall:** the hive book's `show` (now public, still the one place a wall is judged) parts it while smoked and judges it
  afresh (full or thinned) when the smoke is gone; an angry hive's wall stays as its eruption set it until its swarm is
  home. The tempers' turn (every 5 ticks, now also with no player in the world) shows a hive whose smoke and wall
  disagree, so a fire lit under a comb parts it within a quarter second. **The calm:** `HiveDefence.provoke` does
  nothing to a smoked hive (no warning, no eruption from a hit, shot, blast, break or take); a warning under way calls
  its guards home and a touchy hive is calm at once; `HiveBees` sends none and its bees out fly home. **Changed:** a
  `parted` wall put down by the hive commands or `/setblock` now lasts only until the hive book's next turn unless the
  hive is smoked (it used to stay: a parted wall now means smoked).
- **The bees going in** (`client/bee/WallCrawlers.goingIn`): a wall within 16 blocks of the camera that turns `parted`
  draws, for 4 s, every bee the swap left out scrambling to the nearest bee the parted wall keeps (lowest first, over
  1.5 s; each hop 1 to 2.5 s, wings up and down by turns, 0.08 off the comb at its highest), then gone into the crowd.
  The smoke clearing fills the wall in one swap (my pick).
- **The harvest** (`bee/HiveHarvest`, `HiveBlock.useItemOn`): shears on the comb of a hanging hive or an opened hollow
  cut 3 honeycomb for 1 kg of the store (the shears wear, Minecraft's shear sound, honey dripping and falling off the
  comb); an empty bottle takes a honey bottle for 0.5 kg (Minecraft's bottle sound). Too little honey: nothing comes,
  nothing is counted. Each take adds one to the page's `cuts` and sets `lastCut` (the day clock), saved. Unsmoked, the
  take comes and the hive erupts at the taker. A closed hollow gives nothing (its comb inside the bark).
- **Breaking into a hollow** (`HiveBlock.onDestroyedByPlayer`, `HiveHarvest.breakInto`): breaking either block of a
  closed hollow opens both (the break's crumbs and sound; on the client too, so it never flickers away); the hive lives
  on, its `cuts` one more, its anger from the break itself (stage 4) unless smoked. Breaking an opened hollow or any
  hanging hive takes it away and, out of creative, drops its wax: 3 honeycomb a block of comb (a cluster none).
- **The queen** (`animal/HoneyBeeQueenEntity`, `client/HoneyBeeQueenRenderer`, `honey_bee_queen`): Neon's queen model
  and the bee's clip file at 0.142, see-through wings, stinger and pollen hidden; never saved, no spawn egg, no
  spawning group, never hurt (a hit on her provokes her hive). Kept by `HiveBees` once a second on every opened live
  hollow whose stage has Neon's `queen_perch` (3, 5, 6, 7, raided) within 32 blocks of a player (a spectator too), gone
  past it, with her hive or its page (she looks every second). On the perch she clings head up, belly to the comb edge,
  as the slot file's nurses (`HiveSlots.cling` with the perch and an outward normal). **Her round (my picks):** rests in
  `idle_crawl` 6 to 12 s, walks 0.12 up the comb on `walk` (23 ticks, the clip's own pace), turns round on the spot on
  `walk` over 3 s (changed from the plan's 1.2 s after the offline check: at 1.2 s her feet would swing round faster
  than the clip steps, at 3 s they keep its pace), walks back down, turns again.
  **Her court (new, from the first film):** with every nurse slot of an opened hollow drawn she was lost in the crowd,
  so the nurses on her patch of comb are left out (`HiveSlots.court`: 0.2 across, 0.22 below and 0.4 above her perch,
  30 of a mature hollow's 110), a ring round her as a real queen's court stands; the wall, its crawlers and its count
  all read the same slots.
- **The abandoned hive:** no page, so never warned or angered and no queen (already so). Shears on its old comb take
  all of it, 3 honeycomb a block: a hanging comb is gone; a hollow's two blocks are filled with the trunk's own wood
  above (else below; else air). A bottle gets nothing. A raided hive the same.
- **The commands:** `/antcolonies hive info` adds "Smoked." and how many times it was taken from; `/antcolonies hive cut
  comb|bottle` takes from the hive looked at as the runner would (a spectator angers nothing; the films).
- **Balance (the numbers met in play):** a woodland hive's spare honey (about 3.6 kg in, 1.2 eaten) pays for about 2
  cuts a day for good; a full mature store (15 kg) is 15 cuts at once; an open savanna hive (0.7 kg a day spare) a cut
  every 2 days. The cuts are counted for stage 6 to judge "too often" (not yet acted on).
- **Checks:** `clip_check.py honey_bee idle_crawl walk --model honey_bee_queen --switches`: 0 of 2 clips and 0 of 12
  changes flagged.
- **Tests** (`HiveHarvestTests`, `bees`, 6): smoke parts both blocks' wall, calms a warning, keeps a player 1.2 from
  the comb unwarned for 10 s and a hit unanswered, calls its bees home, and the smoke gone the wall is full again;
  shears (as a right click) drop 3 honeycomb and take 1 kg, a bottle gives a honey bottle and takes 0.5 kg, both
  counted, smoked no anger, an empty store gives nothing; a take unsmoked erupts the hive; a closed hollow gives nothing,
  breaking its bark opens both blocks (counted, smoked no anger), its queen comes onto her perch, walks no further than
  her step, its comb can be cut, and she is gone with her hive; an abandoned comb and hollow never warn or swarm, a
  bottle gets nothing, shears take 6 honeycomb each, the hollow filled with the trunk's wood; the smoke's cost. **All
  35 `bees` tests pass on 6 servers.**
- **Filmed** (`tools/film/hive_smoke_frames.film`, cameras read through first; `hive_queen_frames.film` her takes alone
  after her court was cleared): the calm comb; the campfire lit and the curtain parting, the bees it left out
  scrambling up to the crown over about 2 s, the brown brood comb and pale wax showing; the smoked comb with the
  campfire's smoke rising through it; a smoked cut (the honeycomb flung out of the comb, no anger; the honey drips too
  small to see from 2.6 blocks); the smoke gone and the wall full again in one swap; the queen in her cleared patch
  resting, walking up and turning round head over tail in 3 s, her long abdomen marking her among the nurses. Its
  checks' "inside" lines are real bees' guards touching their own comb's outline, as stages 3 and 4 found.
- **Measured:** a tick, `whatJudgingTheSmokeCosts`: a hive's smoke judged in 1.21 microseconds; five hives 4 times a
  second, 0.0012 ms a tick.
  A frame, `tools/film/hive_smoke_view.film` (five mature combs in view, 2,972 frames each): calm 3.04 ms the middle
  frame, smoked 1.36 ms: a smoked hive is cheaper to draw (its curtain parted, no crawlers, no bees sent out), so
  smoke costs nothing a frame. Tests: 35 `bees` pass on 6 servers again after the court and the queen's turn.

### Stage 6: swarming and leaving

- **Swarming:** a full, fed hive in the rains grows queen cups (`stage_7`); then half its bees fly out with the old
  queen as a swarm cloud (`BeeBatch`, a few real bees in it), cluster on a nearby limb (a new hive block at `stage_0`,
  Neon's bivouac), and after a day or so fly 40 to 120 blocks to a new home: a free limb or hollow. The old hive drops
  back a few stages with a new queen.
- **Leaving (absconding):** starving, a fire near the hive, cut or broken into too often: every bee goes as a swarm, the
  comb is left `abandoned` (and later the dry season, through the shared season source).
- Tests: a soak of a few hives over many game days (the numbers hold, swarms find homes, nothing grows without end).

### Stage 6 in parts (planned 2026-12-08, before building; my picks, scheduled by the user)

The real bee it borrows from: a strong colony in the flow raises queen cups on the comb's lower edge; the old queen
leaves with about half the workers on a fine late morning, gorged on honey and gentle (a swarm hardly stings); the
cloud pours out, whirls, and hangs as a cluster on a branch nearby while its scouts look for a home; a day or so later
it flies off together, slowly, to the place the scouts chose, often an old empty nest. The colony left behind has a new
queen and fewer bees. A colony that is starving, burned or robbed too often leaves whole (absconding, very common in
the African bee), the comb left empty. **Two changes to the plan above, and why.** (1) **The old hive keeps its comb
and stage** (stage 2's rule: comb never melts away); it shows its loss as the wall thinning (55 in 100 bees go, so the
wall falls under half and thins) and its queen cups gone. (2) **The calm swarm is its own light entity
(`animal/BeeSwarm`), drawn by stage 4's renderer through one small shared face (`SwarmCloud`)**: one way of drawing a
swarm, two minds (an angry chase and a calm journey have nothing else in common).

- **A, the sums (`bee/HiveLife`, every number my pick; `HiveLifeTest`):** a hive grows **queen cups** when its comb is
  mature, its bees fill 95 in 100 of it, its store is 80 in 100 full, its flowers more than feed it, the shared season
  is the rains (`Seasons.now`) and it has lived **12 days** since it was founded or last swarmed. Cups take **2 days**
  (the block shows `stage_7`); the flowers failing (short) tears them down. Then the swarm is due: **55 in 100 of the
  bees and a third of the honey** go; the hive keeps the rest, a new queen and its comb. **Leaving is due** when (a)
  starving: its store under 10 in 100 and its flowers short, after 3 days in this home (a new home gets time to find
  its flowers); (b) robbed: each take (stage 5's cuts) adds one to a count that falls by one a day, 6 and it leaves (so
  a take a day goes on for ever, six at once is too many); (c) a fire (fire or soul fire) within 6 blocks, at once, any
  hour; (d) the dry season, a socket on the shared season (`HiveLife.leavesInDry`, false: nothing changes today). A
  leaving takes every bee and all the honey left; the comb is left `abandoned`. Balance: woodland, a founding swarm
  matures in about 10 days and fills its store a week later, so it first swarms about day 17 to 20 and then every 12
  to 14 days; the open savanna's hive (stage 3 at most) never swarms; a starving mature hive leaves about day 11 (its
  store gone) instead of thinning and dying out (dying out stays for a small hive that cannot leave in time).
- **B, the swarm's journey (`animal/BeeSwarm`, `bee/HiveSwarming`, never saved, never hit or pushed):** **pour** off
  the comb (the old hive's wall thins in one swap, or the leaving comb turns `abandoned`, or the cluster goes, and the
  bees stream off the slots that bridge it, as stage 4's pour), **mill** 15 s whirling 3 blocks out and 2 up, **fly** to
  the cluster spot at 3 blocks a second (a walking player can follow), **land** onto it (a hanging `stage_0` put down
  thinned, the bees landing on their slots, then full: Neon's bivouac), **cluster** (a hive page marked a bivouac: it
  does not forage, build or look round; one guard sits on it) until **the next morning, 9:00 to 12:00**, at least 6
  game hours; then pour off it (the cluster gone), fly 6 blocks over the ground to the new home and land on it (a
  `stage_0` comb or the old comb it takes over, thinned, then full). Swarming and leaving start between 9:00 and 15:00
  and dry (a fire's leaving at once). Three real bees fly in the cloud (`hover_fly`, `cruise_fly`), out of the cap of 10
  (only while a swarm flies) and in with it.
- **C, where they go (`bee/HiveHomes`):** a **cluster spot** within 4 to 16 blocks: a block that holds a comb (stage 1's
  rule) with air under it; none, it flies straight to its home. A **new home** 40 to 120 blocks from where it sets out,
  at least **100 blocks from every living hive** (two hives' chases, 50 each, never overlap: stage 7's spacing), in
  loaded land: first an **empty old comb** (an abandoned hive; the book keeps a list of them, saved, with its comb), the
  real swarm's favourite; else **a free limb in a crown**: tree wood (logs or `tree_wood`) that holds a comb, with 3
  blocks of air under it and leaves within 6 blocks above, 48 random columns a try. None found: the cluster breaks up
  and the swarm is lost (as most real swarms are). Balance: woodland fills to at most about one hive in every 100
  blocks, about twice stage 7's laying, and no more.
- **D, away from the player:** the hive book lives a hive until a swarm or a leaving comes due, acts on it, then lives
  the rest. A swarm flies as a mob only when it comes due now with a player (a spectator too) within 64 blocks;
  otherwise it is done by the sums at once: the old hive changed, the new hive put at its home with its bees and honey,
  its clock from then (or the swarm lost). A swarm in the air when its land unloads (a save and quit) settles by the
  sums.
- **E, commands:** `/antcolonies hive swarm` (the hive looked at grows its cups and swarms now, ignoring the hours),
  `/antcolonies hive leave` (it leaves now); `info` shows the cups, the days to its next swarm, the robbed count, a
  bivouac's morning.
- **F, checks, tests, measures:** `clip_check.py honey_bee` for the swarmers' clips (`hover_fly`, `cruise_fly` and
  their switches); filmed frame by frame from three sides (cameras read through first): the queen cups, the pour, the
  mill and the cluster landing, the cluster leaving for its home. `bees` tests on 6 servers (`HiveSwarmTests`): a full
  fed hive grows cups and swarms (the old hive thinned, smaller, a new hive at its home); the cluster's page; the cluster
  flying to its home and gone; an empty old comb taken over; the home finder (a crown's limb, not bare wood, not near a
  hive); leaving starved, by fire, by cuts; a flying swarm unloaded settles by the sums. The soak (`HiveSwarmSoakTest`):
  the sums and the spacing over 400 game days on a woodland map, the hives' count holding. Measured: a tick and a frame
  with a swarm flying.

### Stage 6, as built (2026-12-08, `claude/bees-swarm`)

- **The sums** (`bee/HiveLife`, the numbers of "Stage 6 in parts", all my picks): queen cups when the comb is mature,
  its bees 95 in 100 of its room, its store 80 in 100 full, its flowers more than feed it, the rains (`Seasons.now`)
  and 12 days since it was founded or last swarmed (`Hive.settledAt`); the cups (`Hive.cupsSince`, the block `stage_7`)
  2 days, torn down when the flowers fail; then the swarm (`HiveLife.Due.SWARM`): 55 in 100 of the bees and a third of
  the honey go, the hive keeps its comb (its wall thins in one swap), a new queen, its count of swarms (`Hive.swarms`).
  **Measured** (`HiveLifeTest`): a woodland founding swarm raises its first cups about day 12 and swarms about day 14
  (the plan's guess was day 17 to 20), then every 14 days or so; an open savanna hive and the dry season never swarm.
  Leaving (`Due.LEAVE`): robbed (each take adds one to `Hive.robbed`, falling one a day, 6 leaves: a take a day goes on
  for ever, `HiveHarvest`), starving (store under 10 in 100, flowers short, after 3 days in its home), a fire within 6
  blocks at once at any hour (the hive book's turn, `HiveSwarming.fireNear`); the dry season is the socket
  `HiveLife.leavesInDry` (false). A leaving takes every bee and the honey; the comb is left `abandoned` (a small
  hanging comb is gone) and goes on the book's list of empty combs (`HiveBook.empty`, saved). **Changed:** a hive with
  no flowers now leaves when its store is gone (it used to thin and die out where it hung; dying out stays for a
  hive too small to go). With a still clock nothing is lived, but what has come due (a robbed hive) still goes.
- **The swarm** (`animal/BeeSwarm`, never saved, no box anyone meets, `bee_swarm`): pours off the comb (stage 4's
  pour, the same slots and timings), mills 15 s 3 blocks out of the comb's front and 2 up, flies at 3 blocks a second
  to the cluster spot, keeping 6 over the ground till 10 blocks from it, lands (the cluster put down thinned, the bees
  onto its slots, then full), and is gone. **One drawing:** `SwarmCloud` is the small face both swarms show stage 4's
  `SwarmRenderer` and `SwarmBuzzSound` (a calm swarm buzzes the calm loop); `AngryBeeSwarm` unchanged in play.
  **Three real bees** (`HoneyBeeEntity.Role.SWARMER`, `animal/BeeSwarmer`) orbit its middle on `hover_fly` and
  `cruise_fly` from the mill until it lands, out of the cap of 10.
- **The cluster** (Neon's bivouac, a hanging `stage_0` with a page marked `bivouac`): no foraging, building, look or
  anger (`HiveDefence.provoke` passes it by); it sets off the next morning between 9:00 and 12:00
  (`Hive.leaveAt`), seen only in flying weather, as one more swarm off it (its block gone) to the home. Where none is
  within 4 to 16 blocks the swarm flies straight to its home.
- **Homes** (`bee/HiveHomes`): the cluster spot, every column of the ring 4 to 16 blocks round in a shuffled order, 6
  over to 6 under, the first block that holds a comb with air under it; the home 40 to 120 blocks off and at least 100
  from every hive in the book, the nearest empty old comb first (taken over, its wall thinned till they have landed,
  its stage its comb's), else a free limb in a crown (logs or `tree_wood` that hold a comb, 3 blocks of air under,
  leaves in the 3 by 3 up to 6 over; 48 random columns a try). None: the swarm is lost.
- **Away:** a swarm flies as a mob only when it comes due with a player (a spectator too) within 64 blocks, between
  9:00 and 15:00 and dry; otherwise the book does it by the sums (the new page put at its home with its bees and
  honey, its clock from then; `HiveBook.days` too). A swarm in the air when its land unloads settles by the sums.
- **Commands:** `/antcolonies hive cups` (it raises cups now), `hive swarm` (swarms now; on a cluster, sets off now),
  `hive leave`, each for the hive looked at or a block named after it (`hive swarm 10 -51 0`); `hive info` adds the robbed count and a swarming line (the cups' days, swarms so far, a cluster's
  hours left).
- **Balance** (`HiveSwarmSoakTest`, 400 game days on a 640 by 640 map, half woodland with limbs every 10 blocks, half
  open savanna, by the sums): 464 swarms, 15 homed, 450 lost, 1 leaving; hives 17, 18, 18, 18 on days 100 to 399
  (the most room for 28): the woodland fills to about one hive in 100 blocks and stays there, most swarms lost, as real
  swarms mostly are. Stage 7 lays about one in 150 to 200, so a new world's woodland fills in by swarms over many days.
- **Checks:** `clip_check.py honey_bee hover_fly cruise_fly --switches`: 0 of 2 clips and 0 of 11 changes flagged.
  **BUGS 610 found and fixed:** the game crashed drawing a hive's crawling wall bees before any real bee was drawn
  (stage 4's crawlers; the swarm film's first frames).
- **Tests** (`HiveSwarmTests`, `bees`, 8; `HiveLifeTest` 4 new; `HiveTests` two changed): a full fed hive raises cups
  and swarms (the shares, its comb kept and thinned, a new queen); a swarm lands on a limb as a cluster and next
  morning flies to its home; an empty old comb taken over; the home finder (a crown's limb, not bare wood, not near a
  hive); leaving starved, by fire at 22:00, robbed (5 at once stay, 2 more leave); a swarm unloaded in the air settles
  by the sums. **All 43 `bees` tests pass on 6 servers.** The full run on 6 servers (30 min): every bees test passed; 8 others failed, each
  already listed in `docs/BUGS.md` in code the stage did not touch (a line added to each; 2 pass alone, flakes).
- **Filmed** (`tools/film/hive_swarm_frames.film`, cameras read through first; its
  commands name their hive's block, `hive swarm 10 -51 0`, after the look ray missed the small cluster twice, so the
  hive commands `cups`, `swarm`, `leave` take an optional block): the cups' mature comb (its full wall hides the cups
  from 2.6 blocks, as a real crowded comb's bees do); the pour off the comb frozen and stepped (the comb stays, its wall
  thinned); the cloud milling in front and over its log; flying to the one-block limb and landing on it, the cloud
  drawn in under it in about 2 s into Neon's bivouac; the cluster from three sides; its morning, poured off whole (the
  limb left bare) and followed 95 blocks east at 3 blocks a second, 6 over the grass; landing on the pale empty comb,
  which fills with bees, its wall thinned (6,600 bees on a comb with room for 12,000). The checks' "inside" lines are
  real bees' legs touching comb and bark (0.13 at most), as stages 3 to 5 found; no jumps.
- **Measured:** not on its own bench: a calm swarm is one light entity and three bees for about 2 minutes, drawn by
  stage 4's swarm drawing (an angry swarm on the player 0.26 ms a frame).

**Your calls, to confirm:**
- How often: a woodland hive swarms about every two weeks once full, and the woodland fills to one hive in about 100
  blocks; fewer swarms (or more hives) is one number each.
- Leaving when robbed: 6 takes within a day or so makes a hive leave (a take a day is fine for ever).
- A hive with no flowers now leaves its comb empty instead of dying where it hangs.

### Stage 7: wild hives in new land

- New land lays hives: hanging under the new acacias' and the figs' limbs, cavities in baobabs (their living hollow)
  and in old acacias, mostly in the woodland near flowers (my pick, fixed against the counts: about one hive every
  150 to 200 blocks of woodland, so two hives' chases never overlap).
- The spawning check list in CLAUDE.md where it applies (the hives are laid with the land and kept for good; the real
  bees come only from them); the quiet-savanna gate kept (`BigSavanna.livesInLand`).
- Measured: new land as fast as before; a frame and a tick near a wild hive; the balance against the flowers written
  down.

### Stage 7 in parts (planned 2026-12-08, before building; my picks)

The real bee it borrows from: the African bee nests wherever there is a dry cavity (hollow baobabs above all, old
acacias, termite mounds) and, far more often than European bees, in the open under a thick branch; wild colonies are
spread through the woodland about as thick as its flowers allow. **One change to the plan above:** the hives are laid
with the big trees (the trees are structure pieces, so each tree works out its own hive from its own blocks and every
chunk it crosses agrees), not by a feature of their own; so where a tree stands decides where a hive can be.

- **A, where (`worldgen/WildHives`):** a big living tree of new land (umbrella thorn, camel thorn, baobab, past its
  young years; not dead, not lying) and a grown sycamore fig of the floodplain rolls a hive **one time in 2** (a dice
  from its foot). A baobab, or an acacia of age 1 or more (the ancient ones), takes a **hollow** if one fits: two trunk
  blocks with wood over, under and on both sides, the lower 3 to 8 blocks up, 6 free cells in front (open air, never
  into a baobab's own hollow). Else a **hanging comb** under a limb: wood that holds a comb (stage 1's rule; a new
  acacia's limb by its cubes reaching its underside), the comb's two cells and one more under free (wood beside the
  comb is fine, built: most places are under the trunk where it leans), leaves within 6 over (stage 6's free limb), at
  least 4 blocks up; one of the lowest (within 3 blocks of the lowest), so a player sees it from the ground; its wall
  of bees faces an open side (built, after the first film showed one facing into the trunk). None in a savanna too small to live in (`BigSavanna.livesInLand`).
- **B, what:** one laid hive in **6** an old empty comb (`abandoned`, on the book's list: a home for a swarm, stage 6);
  the rest living, a hanging comb at stage 3 (1 in 7), 4 (1), 5 (2) or 6 (3), a hollow at 3, 5 or 6 (1, 1, 2); bees and
  honey by `HiveLife.startAt` (its comb nine tenths full, its store half); founded 0 to 11 days before (so a new world's
  hives do not all swarm on one day).
- **C, the book:** new land cannot give a hive its page (no `onPlace` in a chunk being made, and the book lives on the
  server thread), so a laid hive goes on a waiting list, saved with the book (`HiveBook.laid`, `pending`), and is taken
  in on the book's turn once its land is ready; one within **100 blocks** of a living hive is taken away again (two
  hives' chases never overlap; stage 6 keeps the same spacing; a first sum left as empty combs gave more empty combs
  than living hives). Kept for good; the real bees still come only from
  hives.
- **D, the balance:** big standing trees about every 96 blocks (the eagles' count), most living; half rolling a hive,
  most with a place, the spacing taking the close ones: about one living hive every 150 to 200 blocks, half stage 6's
  limit (one in 100), so swarms fill the woodland in over many days. Every big tree stands in the woodland
  (`TreeLands.woodland`, all the savanna off the river), where a hive has about 52 flower points (stage 2): fed.
- **The spawning check list:** the hives are blocks laid with the land, not spawned mobs: no spawn group, no spawn
  check; the gate kept; the real bees come from them (stage 3's cap); checked in a new world by a film.
- **E, checks:** game tests `WildHiveTests` (`bees`): a comb under a real umbrella thorn's limb with its page, a
  baobab's hollow facing out, never in young, dead or lying trees nor where the world differs from the shape, one too
  near a living hive taken away, the waiting list taken in, the share of trees with a place logged; `bees` and
  `worldgen` on 6 servers; measured: new land's time, a tick and a frame near a wild hive; filmed in a fresh world from
  three sides; then the full run.

### Stage 7, as built (2026-12-08, `claude/bees-newland`)

- **Where** (`worldgen/WildHives`, called by `GiantTreePiece` and `FloodplainTreePiece` after the tree is put, behind
  `BigSavanna.livesInLand`): a big living tree of new land past its young years (`TreeLife.YOUNG_END`; umbrella thorn,
  camel thorn, baobab) and a mature or grown sycamore fig roll a hive one time in 2 (`ONE_IN`), the dice from the
  tree's foot (`XoroshiroRandomSource`: Minecraft's plain random gave near feet the same days and the same empty roll).
  The site comes from the tree's own shape (`TreePlacer.Placed`, a new acacia's limb cubes; `Forest.Tree.placedShape`
  for the command), cached per tree (`KEPT`, 256), so every chunk the tree crosses agrees and only the chunk holding
  the site lays it. A **hollow** (baobabs, acacias of age 1 or more): two trunk blocks full wood with full wood over,
  under and on both sides, the lower 3 to 8 blocks up, 6 free cells in front, its bark the trunk's. Else a **hanging
  comb**: under wood that holds one (a new acacia limb by a cube at its underside's middle, other wood by its collision
  box), 3 cells under it free of anything a body bumps into (a new acacia's thorns and wisps, a fig's fruit, cleared for
  it), leaves within 6 over in the 3 by 3, the comb's top at least 4 up; picked among the places within 3 blocks of the
  lowest; its wall of bees facing a side open at both its blocks (`openFacing`; the first film had one facing into the
  trunk). In the new acacias most places are under the trunk where it leans or forks (their limbs' wood mostly runs
  through the top of its block), so part A's first rule against wood beside the comb was dropped. In the world each block of
  the site is checked again before it is put (a lake or a cliff in the way lays nothing).
- **What:** one in 6 an empty old comb (`abandoned`, on the book's empty list); the rest living, a hanging comb stage 3
  (1 in 7), 4 (1), 5 (2), 6 (3), a hollow 3, 5 or 6 (1, 1, 2 in 4); bees and honey by `HiveLife.startAt`; founded 0 to
  11 days before (`Hive.settledAt`), so a new world's hives do not swarm on one day.
- **The book** (`bee/HiveBook`): a laid hive goes on a queue from the land-making threads (`laid`), into the saved
  waiting list (`pending`), and is taken in on the book's turn (every 2 s) once its land is ready (`takeIn`): its page
  made with its founding days; a living one within 100 blocks of a living hive is taken away again (`HiveBlock.take`;
  stage 6's spacing; a first sum leaving them as empty combs gave more empty combs than living hives). `unbook` drops a
  page `onPlace` made in loaded land, for the command and the tests. Kept for good; the real bees come only from hives.
- **Commands:** `/antcolonies hive wild` lays the nearest grown living tree's own hive now (within 48 blocks; says
  where, its kind, stage and facing, or that it was taken away again for a living hive within 100); `hive near` lists
  the five nearest hives, living or empty, with their distances. `HiveHomes`' `AIR_UNDER`, `LEAVES_OVER` and `free`
  are now shared with `WildHives`.
- **Places** (`WildHiveBalanceTest`, JUnit, 40 trees each, `build/wild_hive_balance.txt`): umbrella thorns of age 0.6
  have a place in 26 of 40, 0.8 in 33, 1.0 and 1.2 in all (7 and 21 hollows); camel thorns 0.6 in 25, 0.8 in 15, 1.0
  and 1.2 in all (32 hollows each); baobabs all, all hollows; figs mature and grown all 12. Combs and hollows 5.6 to 12.5
  blocks up on average.
- **The balance** (a sum on a jittered grid of big trees every 64 blocks, 72 in 100 living, about 7 in 10 with a place,
  half rolling, 1 in 6 empty, 100 apart): about one living hive every 190 to 220 blocks of woodland (trees one per 70
  to 83) and one empty comb every 360 to 400; the flight over new land (below) laid on 797 savanna chunks (about 204,000 square blocks): 17 trees rolled a hive, 4 with no place, 10 hanging combs, 1 hollow, 2 empty combs; 7 living taken in, 2 taken away as too near, 2 still waiting as it ended: about one living hive every 150 to 170 blocks (a little more than the sum) and one empty comb every 320. Every big tree stands in the woodland, where stage 2 gives
  a hive about 52 flower points: fed, so they grow and swarm. Stage 6's limit is one in 100: the woodland fills in by
  swarms over many days.
- **Measured:** new land (`tools/flight.sh 8675309 150`, 150 s east at 10.9 blocks a second, view 12) made the land in view 85 % on average, the server's tick 3.0 ms on average (worst 102), no stalls, after the fix below (the woodland plan's flights over the same land: 84 to 85 %, 3.2 to 3.7 ms, worst 100 to 126): as fast as before (one run each, so a small gap may be chance).
  At a mature wild comb with its bees out (`wild_hive_view`, 60 s): the frame 0.94 ms in the middle (1 in 20 slower
  than 1.32), the server's tick 0.5 ms on average (P95 0.7, P99 1.6).
- **Tests** (`WildHiveTests`, `bees`, 6): a comb under a real umbrella thorn's crown with its page (or an empty comb,
  the tree's own dice), a baobab's hollow facing out, never in young, dead or lying trees nor where the world differs
  from the shape, one too near a living hive taken away, the waiting list taken in on the book's turn, most grown trees
  with a place (logged). **All 49 `bees` and all 29 `worldgen` tests passed on 6 servers** before the land check below. **The full run** after it (6 servers, 25 minutes): 720 of 726 passed; 5 failed in code the stage did not touch, each already listed (BUGS 481 twice, 489, 539, 543; a line added to each), and one new, **BUGS 611**: stage 5's queen test now and then finds the queen a block off her perch (failed alone 1 of 3; looked, not from this stage).
- **Filmed** (`tools/film/wild_hive_frames.film`, a fresh flat world, the trees by `/antcolonies trees acacia`, the
  hives by `hive wild`; cameras read through first, in its header; `wild_hive_find.film` found the seeds): a hollow in
  a grown umbrella thorn's trunk 5 blocks up facing north, its guards on the apron, from the front, the side, three
  quarters and wide; a stage 6 comb under a mature umbrella thorn's leaning trunk 6 up, its wall facing the open west,
  the same four ways; checks 0 jumps, the worst "inside" a bee's leg on bark (0.20).
- **Found and fixed on the flight run, rethought by the two-fails rule:** the first flight froze the server 1.6 s in
  stage 6's fire check (a new land's hive taking its turn with only its own chunk made; the check reads 6 blocks round,
  into a chunk still being made); with the turn waiting for the land round it, the second froze 5.4 s taking away a
  too-near hive (its block change updates its neighbours, one in a chunk still being made). Both came from one starting
  idea, "once a hive's own chunk is made the bees may read and change it", which is not how Minecraft works; so **one
  land check for the bees**, `HiveBook.landReady` (every chunk within 6 blocks made, never waiting), used by everything
  that reads or changes a hive's or a swarm spot's blocks: the book's take-in and turn, the bees coming out, the queen,
  the defence, a swarm's homes, settling and landing. Nothing seen changes; a page or a landing comes a moment later.
  Stage 6's fire test now also checks that a hive by a chunk not yet made waits for its turn. The third flight: no stalls.
- **Found, not fixed (stage 6's homes, not measured):** a swarm's free-limb search tries 48 random columns 40 to 120
  blocks off; a real crown has only a few places, so most tries miss (stage 6's soak had limbs every 10 blocks); in new
  land swarms will mostly home on the empty old combs laid here. A later step could let `HiveHomes` ask the trees'
  own places (`WildHives`) instead.

**Your calls, to confirm:**
- How many: one big tree in 2 has a hive (about one living hive every 200 blocks of woodland, one empty comb every
  400); more or fewer is one number (`WildHives.ONE_IN`).
- One laid hive in 6 is an empty old comb, a home for swarms (and wax only for a player).
- Combs hang high, 6 to 12 blocks up, hollows 3 to 8: a player sees them from the ground, but to smoke one (a lit
  campfire at most 5 blocks under, Minecraft's own rule) and cut it they build up under it, as real honey hunters
  climb.
- A laid hive within 100 blocks of a living one is taken away, not left empty.

### Later, not in this plan (each needs its own animal or the user's yes)

- The honey badger raiding a hive (the `raided` stage is ready; Neon has only the badger's first stage).
- The death's head hawkmoth walking in at night (its plan's steps 4 to 6, `docs/plans/lilies-and-moth.md`).
- The greater honeyguide leading the player or the badger to a hive (really known with people; the badger tie is a
  story nobody has proved, fine fun first).
- **Keeping bees** (my pick: later, not now): East Africans hang log hives in trees and wait for a swarm to move in;
  the player could do the same and keep hives at home. Neon's card planned for 4 to 5 kept hives; the cap in stage 3
  already keeps that cheap.
- Bees nesting in dead termite mounds (real and common, a nice tie to the mod's own mounds; needs a model from Neon).
- Bee-eaters, dragonflies, mantises and chameleons eating the real bees.

## Ready in the code (`savanna/.../client/bee/`, built 2026-12-07 by Fable, checked by `BeeFacesTest` and the bench)

| Class | What it does | Use it for |
|---|---|---|
| `BeeFaces` | Neon's worker as ready-made faces in blocks at the card's scale, in three lots: body, legs (thickest first), wings. Ready poses: `rest()` (wings folded), `wingsUp()` and `wingsDown()` (the two flying poses the card asks for), `farLook()`. `of(model, pose)` makes any other pose. Remade when resources reload. | Everything that draws a bee that is not a real mob. |
| `BeeWall` | Reads the slot file (`slots("hanging" or "cavity", stage)`), the card's rules (`launched`, `afterLaunch`, `smoked`), a bee's place on a slot (`cling(slot, quarterTurns)`), and the whole wall as block faces (`quads(slots, quarterTurns, sprite)`). | The hive block's model: hand `quads` out in the cut-out layer with no side, as the bench's `WallModel` does. The chunk then holds the wall and it costs nothing a frame. |
| `BeeBatch` | The moving bees in one go a frame: `begin(camera, projection, screenHeight)`, `add(place, faces, light, wingTint)` for each bee, `end(buffers)`. Leaves out faces turned away, legs under a pixel wide, bees off the screen. | The angry swarm, the wall's moving bees, far bees. Call it from `RenderLevelStageEvent`, stage `AFTER_ENTITIES`, as the bench does. |

Also ready: the bee's picture is in the block atlas (`assets/minecraft/atlases/blocks.json`), which a bee in a chunk's
picture needs. The bench (`client/bench/BeeBench`, off unless `-PbeeBench`) shows all three used together and measures
them: `./gradlew runFilm -PbeeBench -PfilmScene=tools/film/bee_cost.film`.

## Decided by the user

- **2026-12-07, "that sounds perfect ... just build it":** the moving bees are drawn without the faces turned away and
  without legs that are under a pixel wide on the screen (by the picture's own lens and height, so a spyglass still
  shows them). Built into `BeeBatch`. Claude's addition of the same kind, for the user to say no to: bees off the
  screen are not written at all.

## Fable's open calls, now picked (2026-12-08; `docs/research/bee-cost.md`, "What the picks do to the look")

- **A calm hive's moving wall bees** (the card: 15 in 100 of the wall; 0.35 ms a frame a hive): **my pick, drawn only
  on hives within about 16 blocks** (stage 4), the middle way Fable found cannot be seen.
- **The real bees' cap:** **my pick, 10 for all hives within 32 blocks of a player together** (stage 3). Wild hives
  stand far apart, so a hive keeps its 4 to 8; only a crowd of hives (kept bees, later) shares them, guards first when
  angry.
- **Wall bees stamped without legs and bellies:** not taken (the wall's edge bees are seen from the side). `BeeWall`
  stamps every face; stamping only the faces that can never be seen (against the comb) is measured in stage 1.

## What the hive's code must look after (found by building the bench)

- **Light:** baked bees take their light from the hive block's own cell. On a full solid cube they come out black (the
  bench's bee nest), so the hive block must let light in (Neon's models are not full cubes; check `noOcclusion` and the
  block's light).
- **Wings in a chunk:** cut-out (hard edges, as `BeeWall` is used today) or the chunk's see-through layer, which
  Minecraft sorts again as the player moves. Show the user both.
- **A bee is either in the wall or in the batch, never both:** a wall bee that starts moving (the shimmer, the swarm
  leaving) must come out of the block's faces, which means the block's state changes and its chunk part is drawn again
  (8.65 ms off the main thread for a mature wall, a frame or two late). Plan the states so that happens a few times,
  not bee by bee.
- **A change of state is one swap:** a stage growing, smoked, the badger's gash, the wall thinning. Bees drawn by the
  batch can bridge it (fly off, walk up) so it does not pop.
- **Memory:** a mature wall's face list is about 6.6 MB. Make a wall when a chunk asks and keep only a few, never one
  for every stage, facing and state at once.
- **The hive's facing:** `quarterTurns` turns the slots about the block's middle; which facing is which turn is not
  checked against Neon's block states yet.
- **The flying pose:** `wingsUp()` and `wingsDown()` swing the wings only; the legs hang as the model stands. Neon's
  `cruise_fly` tucks them: bake the two flying poses from that clip's pose with `BeeFaces.of(model, pose)`.
- **The far look** (the card: past 24 blocks) is hardly needed now: past about 13 blocks a batch bee already has no
  legs and no faces turned away. Measure before adding it.
- **The slot file's own numbers** (`curtain_shingle_pitch_rad`, `smoked_keep_ratio`) are read from the file; the scale
  0.142 is `BeeFaces.SCALE`.
- **Spawning:** the hero bees and any hive laid by new land go through the spawning check list in `CLAUDE.md`.
- **A hive's chunk part is redrawn whenever anything in its 16-block cube changes** (a door, a crop, a torch), not only
  the hive: keep the wall's faces as few as the look allows (Fable's note in `docs/research/bee-cost.md`).

## Measured

See `docs/research/bee-cost.md` ("The game's own way, measured") for the numbers of `BeeBatch` against every face.
