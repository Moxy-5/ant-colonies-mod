# The giant water bug in the game, and its hunt (planned 2026-12-10)

The user, 2026-12-10: "Lets add the water bug to the game and its hunting behaviour look to neons handoff and come back to
me with a plan". Neon's card `docs/handoff/giant_water_bug.md` (on `neon/studio`, commit `92d5f676`, approved by the
user): *Lethocerus cordofanus*, the "toe-biter", 0.51 blocks long, 0.77 across its open wings, 33 bones, two coats (the
olive-tan dead leaf about 65 in 100, the dark mahogany 35 in 100), see-through hind wings, 15 clips, and a `prey_socket`
bone in its claws where any prey it holds is drawn (the user's pick, Option A, in place of a duet for each prey).

Animals are fun first (`CLAUDE.md`): every number here is my pick, inspired by the real bug, no source checking. The
request it answers is `docs/handoff/mayfly_and_water_bug_request.md` part 2. The mayflies are not made yet: spent
mayflies join its prey when they come.

## The real bug, in short

A big flat bug of still and slow water. It hangs head down from a stem or the bank just under the surface, the tips of
its two breathing straps poking up through the surface film, front legs open like a mantis's. Anything small enough that
swims or crawls into reach is snapped up, stabbed with the beak and held while the bug's spit kills it and turns its
insides to soup, which it sucks up slowly, leaving an empty skin. It eats fish, tadpoles, frogs, snails, other insects,
often prey bigger than itself. On warm nights, mostly early in the rains, it climbs out and flies, and it is pulled to
lights (its other name is "electric light bug"): it thumps down under them and crawls about clumsily. Out of water and
handled, it plays dead, stiff, then bites; its bite is one of the most painful of any insect, and people wading barefoot
get bitten on the toes. And a real oddity: the male guards the eggs his mate lays on a stem above the water and climbs
down to soak himself and drip water on them.

## What I found before starting

- **Neon's files are ready and checked offline** (its card: `body_plan.py check` OK, 0 of 15 clips and 0 of 22 clip
  changes flagged). The clip file is 1.3 MB, fine. Taken file by file (step 0), not merged: `neon/studio` also holds the
  honey badger.
- **The card names the wrong tool for holding prey.** It says to fix the prey to the socket "via `MoveRider`": that is the
  shared block-step mover, nothing to do with holding. The prey will ride the bug, as a fish rides an otter or a
  crocodile now, and the bug's renderer draws it at the `prey_socket` bone as it draws each frame (as `OtterRenderer`
  notes its carry bone), so it follows the claws through every clip.
- **Not every prey has a held clip, as the card thinks:** tadpoles and barbs play `struggle` on anything that holds them
  (works now); a tilapia fry plays `caught` only for a crocodile or a catfish (one line to make it any holder); a snail has
  `hide` (pulled into its shell: right for a held snail); a young bullfrog has none, so it plays its `puff` (frogs blow up
  when grabbed) and then lies in its `death` pose (the venom works fast). No new clips needed from Neon.
- **Its clips say where they play:** `hang_breathe`, `swim`, `swim_fast`, `strike` and `hold_feed` are water clips;
  `idle`, `crawl`, `bite` and the three `play_dead` clips are on the ground; `takeoff`, `fly`, `land` in the air. So it plays
  dead and bites only out of the water; in the water a toe-bite is its `strike` at a foot.
- **No swim speed is given** (only the crawl's, 0.14 blocks a second, very slow). My picks below, matched by eye on the
  offline water view; the oars' push hides a little slip in water.
- **It must not drown or sink:** it is a walking animal under the hood (like the dragonfly and the moth), and those drown
  and fall in water. It never runs out of air (it breathes at the surface, the hang is the breath), and in the water it is
  placed each tick by its own swim, as the moth is placed by its flight.
- **The river already has stems to hang on:** reed beds (`ReedBlock`, standing in water 1 or 2 deep on the slow rivers and
  a third of the oxbows' edges), hippo grass mats floating out from the bank (`HippoGrassBlock`), the blue Nile lotus on
  still water, and every bank. Pans have no reeds: there it hangs from the bank or the lotus.
- **The light-seeking is already written once, for the moth** (`DeathsHeadHawkMothEntity.senseLight`). Moved out into one
  shared place for both, never copied.

## How it will play (my picks)

### Its water and its hang

- **Home:** the still or slow water where it spawned (the dragonfly's still-water finder, its zones the dragonfly's: none
  at the coast, half on the near river, all on the mid river and in the oxbows and pans, a quarter far inland).
- **Hang spots,** within 8 blocks of home, best first: a reed stem standing in the water; the edge of a hippo grass mat or a
  lotus pad; the bank. The water block it hangs in must be the top one (open above, or under the mat or pad). It hangs head
  down (`hang_breathe`, the clip carries the tilt), its breathing straps at the surface, facing out over open water, its
  back to the stem or bank.
- **Swimming:** on the same smooth-curve planner the bees, the dragonfly and the moth fly on (`animal/HoverFlight`), taught
  water: the one change is that its route must stay in water instead of out of it. `swim` at 0.6 blocks a second, `swim_fast`
  at 1.8. One mover for its swimming and its flying.

### The hunt

- **Hunger:** hungry 6 game hours (5 minutes of play) after a small meal (a tadpole, a fry, a snail), 12 after a big one (a
  barb, a young bullfrog). A fed bug still hangs; it only lets prey pass.
- **Prey:** tadpoles, barbs, tilapia fry, snails and young bullfrogs, drawn no longer than 0.35 blocks (about 70 percent of
  its own length: a grown barb or tilapia is safe). Spent mayflies when they come. Never a named one or one from a bucket.
- **The ambush:** hanging hungry, prey whose middle comes within 0.55 blocks of its claws: it strikes (`strike`, 0.45 s). At
  the clip's `hold` mark (tick 4) the prey is caught if it is still within 0.8 of the claws; else the strike misses and it
  goes back to hanging. A strike (caught or missed) makes a barb or tadpole school burst outward (their own `startle`).
- **The stalk:** slow prey (a grazing tadpole, a snail on the bed or a reed, a young frog sitting in the shallows) within 3
  blocks: it lets go and swims at it slowly (`swim` at 0.25 blocks a second, half the clip's pace) and strikes from the swim
  when in reach. Barbs and fry are too quick: those only by ambush (the bullfrog's rule, the same for both).
- **Moving on:** hungry and nothing in reach for 3 minutes, it swims to the hang spot nearest the nearest prey it can see
  within 12 blocks (or another spot at random); so a player watching a reed bed sees it hunt within a few minutes.
- **The meal:** caught, the prey struggles in its claws 2 s (its own struggle clip) and then goes limp (the venom), held in
  `hold_feed` for 40 s while the bug feeds, head still down on its hang. Then it lets go and the prey is gone in a few
  bubbles (fully sucked out; an empty skin left drifting down could come later). A tilapia mother whose fry is taken
  does nothing new for now.

### Danger, playing dead and the bite

- **In the water:** a player swimming or wading within 2 blocks (crouching 1), or a crocodile, catfish or otter within 3:
  it lets go and darts (`swim_fast`) 3 to 5 blocks away along the bottom, then finds a hang spot there. Holding prey it stays
  put unless hit (busy feeding). Hit: it drops its prey and darts off.
- **The toe-bite:** a survival player standing in the water with their feet within 0.6 blocks of its claws: it strikes the
  feet (`strike`), 1.5 hearts, once (it then darts off). Wading barefoot through a reed bed at dusk has a price. Creative
  players are never hurt (as the bees).
- **On land** (under a light, or crawled out): a player within 2 blocks not crouching, or a hit: it plays dead
  (`play_dead_in`, `play_dead` for 6 to 12 s, `play_dead_out`); if a player is then within 1.5 blocks it bites (`bite`, the
  `hit` mark, 1 heart), and crawls off.
- **Killed:** `death`; in water it sinks to the bed first.

### Night flights to lights

- **When:** on dry nights in the rains (asked of the shared season source, `Seasons`; until seasons come it is always the
  rains), from 20:00 to 2:00, a bug not holding prey flies once in about 4 nights.
- **Where:** to a light it senses (the moth's rule, made shared: a light of 10 or more within 24 blocks, one light a night),
  else to other still water 16 to 48 blocks away, which becomes its new home.
- **How:** it rises to the surface and takes off from the water (`takeoff`, the wings lifting off its back, the amber back
  showing), flies (`fly`, heavy, legs hanging) on the flight planner at 3 blocks a second, and comes down on the ground
  within 2 blocks under the light (`land`, a thump). There it idles and crawls clumsily about (`idle`, `crawl`, within 2
  blocks of the light's foot) till 4:30, then flies to the nearest still water within 48 blocks and comes down on it.
- **Why it matters for play:** a big bug buzzing into a player's camp at night and thumping down by the lantern, and the
  player who picks a fight with it learning why it is called the toe-biter.

### Looks and life

- Coats: 65 in 100 olive-tan, 35 mahogany (Neon's shares). Size 0.9 to 1.1. Hind wings see-through (as the dragonfly's).
- No breeding yet: the eggs on a stem and the male watering them wait for Neon's clips (`guard`, `water_eggs`, the egg
  column; asked for later in the request).

### Spawning (the check list in `CLAUDE.md`)

- Its own group (`water_bug`, cap 2, gone past 64 as the other insects), weight 10, one at a spot; in the water at a hang
  spot by still or slow water in the zones above. A walking animal spawning in water needs the water animals' answer to
  Minecraft's "no water in the box" check (`animal/RiverBed`, as the crab and snail). Proved with the world's own checks
  in a game test (`worldWouldSpawn`), never an egg. A spawn egg too.

## Balance (the game balancer's check)

- **Meals against prey:** 2 bugs near a player, each up to about 4 meals a game day: at most about 8 prey a day near a
  player, against 16 tadpoles and 40 barbs that the spawner keeps topping up, and the fry and young frogs born all the
  time. Nothing runs out; a pond with tadpoles visibly loses a few.
- **Seen in play:** hungry every 5 to 10 minutes, moving on after 3 empty minutes, stalking slow prey within 3 blocks:
  a player watching a reed bed with tadpoles should see a catch within about 5 minutes. To be measured in step 5's soak.
- **The bite:** 1.5 hearts once, then it leaves: a sting, not a danger; the bees' swarm stays the river's real threat.
- **What does not fit yet:** nothing eats the bug; only its spawn cap holds its numbers (fine at cap 2). The spider
  catching one under a light, a bullfrog or a catfish eating one: later, each a duet or a clip of its own.

## The steps

0. **Neon's files in** (the water bug only: geo, the two coats, the clips, its body plan and its index line, Neon's two
   tools, its card, its `HANDOFF.md` and `LIVING-THINGS.md` lines); `body_plan.py check`, the build's model checks
   (`ModelFilesTest`); the held prey checked offline at the `prey_socket` (a tadpole, a barb, a fry, a snail, a young frog).
1. **The bug in the water:** the animal, its renderer (see-through wings), the swim taught to the flight planner, its home
   and hang spots (reeds, mats, pads, the bank), never drowning, the coats, a spawn egg.
2. **The hunt:** hunger, the ambush, the stalk, the strike's `hold` mark, the prey held at the socket and drawn there, each
   prey's held clip (the tilapia fry's one line, the snail's `hide`, the young frog's `puff`), the feed, moving on, the
   schools bursting.
3. **Danger:** darting off in water, the toe-bite, playing dead on land and the bite.
4. **Night flights:** the moth's light sense made shared, takeoff from the water, the flight, under the light, home before
   dawn; dispersal to new water.
5. **Spawning and the check:** its spawn group and the check list's game test; a soak of a pond with tadpoles and barbs (how
   many catches a game day, how long a player waits to see one); frames with 2 bugs.

### Step 0, as built (2026-12-10, `claude/water-bug`; the user: "Yes, start step 0")

- **Neon's files in,** file by file from `neon/studio`: the geo, both coats, the 15 clips, the body plan and its line in `body_plans/index.json`, Neon's `tools/giant_water_bug_models.py`, `_anims.py` and `_viewer.py`, the card. Neon's export (`python tools/giant_water_bug_anims.py`) makes the same files here. `body_plan.py check` OK; `clip_check.py giant_water_bug "*" --switches`: 0 of 15 clips, 0 of 22 clip changes flagged; `ModelFilesTest` passes.
- **BUGS 648 fixed:** the swimming oars' last fringe was 0.26 model px thick, a hair over the drawer's card limit (`BoneMesh.CARD` 0.25), so its see-through hairs would have been drawn as a solid box's face with holes in it (`BoneMeshTexturesTest`). Made 0.24 as the oars' other fringes, in this branch's copy of Neon's tool (four geo boxes, the coats unchanged); asked of Neon.
- **The holds (my picks), `tools/water_bug_holds.py`:** `check` (the table and pictures in `references/water_bug_holds/`) and `write` (`assets/antcolonies/holds/giant_water_bug.json`, the spider's holds format: `tips`, `turn`, `grip` in the `prey_socket` bone's frame, model px). Each prey lies across the claws, head to the bug's left, upright, its left flank against the beak with the beak 1 px in, at the middle of its length: held by its flank, so a thin tadpole and a fat froglet both touch the beak and neither sinks into the head (with its middle at the socket, as the card has it, a froglet sank 2 px into the head and a tadpole never touched the beak: the socket is 5.4 px ahead of the beak's tip in `hold_feed`). The young bullfrog is gripped by its limp `death` pose (held 38 s of 40). Lying across was picked over lengthwise (a spike out of its face) and diagonal (the claws short of it) on a picture from a player's eye above the water.
- **The check,** over `hold_feed`'s loop and `strike` from its hold mark, at each kind's smallest and largest size taken (drawn up to 0.35 blocks: tadpole 1.0, barb 0.85 and 1.15, tilapia 0.22 and 0.56, snail 0.25 and 0.87, bullfrog 0.32 and 0.43): at most 0.9 px of prey inside the bug's head or body, the beak at least 0.2 px into every prey, each front claw within 2.6 px of it (a newborn fry; most 0 to 1); 0 of 9 flagged.
- **For step 2:** the bug's renderer reads the holds file and draws the held prey there (as the spider's renderer reads its own); the game's size limit is the tool's `LONGEST`.

### Step 1, as built (2026-12-10, `claude/water-bug`; the user: "Sounds good start step 1")

- **The bug** (`animal/GiantWaterBugEntity`, a small creature that never walks, as the dragonfly): its home the top water nearest where it is put (within 8 blocks); its hang spots within 8 of home, in the top block of the water facing out over water (`hangsNear`): in a reed's own block, its feet 0.2 out from the stems' middle (its tail among them); at a floating mat's or pad's edge (hippo grass, a lily pad, the lotus and its pads), its feet at the edge, its tail under the cover and its head out; by the bank, its feet 0.3 out from the bank's face (its tail tip 0.02 off). Best first: a worse kind counts as 3 blocks farther (a reed 6 blocks farther than a bank still wins); none another bug hangs at or swims to. Its heading off square by up to 15 degrees, fixed for each spot (my pick), so a reed bed of bugs is never in step.
- **The hang:** `hang_breathe` with its feet 0.29 under the surface times its size: Neon's clip puts the tips of its breathing straps 0.29 to 0.32 over its feet (measured with `anim_lab`), so they just break the surface; its lowest point 0.06 under its feet, so it hangs in a block of water a block deep. Arriving it turns round on the spot to face out (9 degrees a tick), paddling (`swim`).
- **Swimming:** on the flight planner taught water (`HoverFlight.Wings` has a `swims` flag: a swimmer's body needs water in every block, nothing solid, and its top at most 0.05 over the surface, `HoverFlight.inWater`); `swim` at 0.6 blocks a second, `swim_fast` above 1 a second; its body tilts to its climb (at most 25 degrees, the small creatures' pitch); the planner's slowest pace is now its route's own when that is slower (for the stalk in step 2: at 0.25 a second it came in at 0.6 and was "late" on any route over 5 blocks). The fliers are unchanged (every one cruises faster than the slowest pace).
- **Moving on:** after 3 empty minutes hanging (always hungry till step 2 brings meals) it swims to one of the 4 best spots that is not its own.
- **Hit in the water:** it darts 3 to 5 blocks away from what hit it along the bottom (`swim_fast`, 1.8 a second), makes its home there and hangs at a spot there (the hit half of step 3's danger; its watch for players and predators stays in step 3).
- **Never drowns, never sinks:** it is in Minecraft's `can_breathe_under_water` entity tag (its straps breathe at the surface; the game's own breathing check cannot be changed in code); in the water its phases place it each tick, no physics, no current. Dead in the water it sinks at 1.2 blocks a second (Minecraft's own half a block a second outlasted its body in water 3 deep) and lies 5 seconds. Put on land it drops and keeps still (`idle`); its crawl and flying back to water are steps 3 and 4.
- **Its clips blend over 6 ticks,** its body plan's `checks.blend`: at the small creatures' 4 the clip checker flags one change (letting go of prey into the hang jumps 4.3 px), at 6 none; so a small creature's blend is now its kind's (`SmallCreature.blend()`, 4 unless it says).
- **Looks:** its renderer draws see-through (`client/GiantWaterBugRenderer`, the wings' membranes and the oars' fringes), coats 35 in 100 mahogany; size 0.9 to 1.1 (`animal_life/giant_water_bug.json`), no breeding. Spawn egg only (group `MISC` till step 5 gives it its own).
- **Tests** (`GiantWaterBugTests`, `river`, under open sky: a test's barrier roof hides the water's top from the bug, which finds it from the sky as in the world): it swims to a reed past a nearer bank and hangs in it, straps at the surface, facing out; it hangs at a pad's edge, its tail under the pad; by the bank with no plants, 0.30 off its face; it hangs 20 seconds in water 4 deep with full air and health, never moving; dead it sinks to the bed; it moves on after 3 empty minutes; hit, it darts off along the bottom and hangs again; on land it drops and keeps still; about 35 in 100 mahogany. Every water test checks each tick that its feet are in the water, its air is full and it never moves faster than its dart.
- **Film** `tools/film/giant_water_bug_frames.film` (its water and land clips on still bugs, and a live bug swimming to a reed) waits for the user's go.

### Step 2, as built (2026-12-10, `claude/water-bug`; the user: "start step 2")

- **Its prey** (`GiantWaterBugEntity.takes`): whatever its holds file holds (tadpoles, barbs, tilapia, snails, bullfrogs), drawn no longer than the file's `longest` 0.35 blocks: every tadpole and barb, tilapia to size 0.56 (fry and small young), snails to 0.87, bullfrogs to 0.43 (froglets); its middle in the water (a frog with only its feet in it is not), free (held by nothing, holding nothing), never named, never from a bucket. The holds file now also says each prey's drawn size (`bpx`, `length`, written by `tools/water_bug_holds.py write`), so the game reads the sizes checked offline; one reader for every holds file, `animal/Holds` (the spider's renderer moved onto it).
- **Hunger:** hungry at first; full 6 game hours (5 minutes) after a small meal, 12 after a big one (a barb, a young frog). A full bug lets prey swim past.
- **The ambush:** hanging hungry, prey whose middle comes within 0.55 blocks of its claws (0.24 ahead of its feet, measured on Neon's clips) and no more than 70 degrees off straight ahead: `strike`; its body lunges at most 0.3 blocks toward it as it turns to it; at the clip's `hold` note (tick 4 of the clip, after its 6-tick blend in: half a second after it decides) the prey is caught if still within 0.8 of the claws, else missed and it swims back to its spot. Each strike startles the barbs and tadpoles within 3 blocks (their own `startle`). A quiet bite sound on a catch (my pick).
- **The stalk:** slow prey (moving under 0.02 blocks a tick: a still tadpole, a snail, a young frog; never a barb or a tilapia, too quick) within 3 blocks: it lets go of its spot and swims at it at 0.25 blocks a second on the planner (re-aimed every half second), striking from the swim; it gives up past 5 blocks or after 30 s.
- **Moving on:** hungry and nothing in reach for 3 minutes, it heads for the prey it sees within 12 blocks: a spot within 3 blocks of that prey (that water its home now, as at a dart's end), else the spot round home nearest it; with none in sight one of the 4 best spots as before.
- **The catch and the meal:** caught, the prey rides it (its will off, kept from harm) and its renderer draws it at the claws' `prey_socket` bone from the holds file, as checked offline (`client/GiantWaterBugRenderer`); the framework's new `Placement.DrawsRider` tells every animal's renderer that its mount draws it (`BoneMeshRenderer`: not drawn on its own, none of its own turn). Each prey plays its own held clip: tadpoles and barbs `struggle`, a tilapia `caught`, a snail `hide`, a froglet `puff`; 2 s in (the venom) the clips slow to a third and the froglet goes limp in its `death` pose (`heldPace`, `venomTook`). It drifts back to its spot with it, or after a stalk up to the top of the water there, and feeds 40 s in `hold_feed`; then the prey is gone in a few bubbles and it is full. Hit while it holds prey it drops it (alive if still thrashing, dead once the venom worked) and darts off. Saved mid-meal it feeds on after a reload (written, not tested).
- **Its clip changes:** `strike` into `swim` (after a miss) added to its body plan's checked list; `clip_check.py giant_water_bug --switches`: 0 of 23 flagged. The holds check (`water_bug_holds.py check`): 0 of 9 flagged.
- **Tests** (`GiantWaterBugTests`, `river`, 7 new, 16 in all): a tadpole put in front of its claws is struck, held (riding it, its will off, unharmed) and eaten, leaving it full and hanging; a full bug leaves it 5 s; a strike at prey gone by its hold misses and it swims back to its own spot, having lunged; a newborn snail still on the bed is stalked, caught, and fed on with its straps at the surface; hit after the venom it drops its catch dead and darts; moving on it heads to a spot within 3 blocks of a tadpole 11 blocks off; a grown tilapia and a named tadpole in front of it are left alone.
- **Film** `giant_water_bug_hunt` (in the same file: `strike` and `hold_feed` on still bugs, then a live bug stalking a newborn snail and feeding) waits for the user's go.

### Step 3, as built (2026-12-10, `claude/water-bug`; the user: "start step 3 in a linked session")

- **One judge of what alarms it** (`GiantWaterBugEntity.alarmReach`, measured from its feet to theirs): a player (never a spectator) within 2 blocks, 1 crouching; while it is in the water only a player in the water counts (their feet in a water block, read from the world, so it holds for every player), and a crocodile, catfish or otter within 3 (in the water or on the bank, my pick). On land the same player rule (the plan said only "not crouching"; crouching 1 as in the water, my pick: one rule).
- **Its watch in the water** (`watch`, each tick while it hangs, swims to a spot or stalks; not on a dart, not mid-strike, not with prey in its claws, so a feeding bug stays put unless hit): first a player's feet at its claws, then anything that alarms it. Alarmed, it lets go and darts off along the bottom (the hit's dart, `dartFrom`, 3 to 5 blocks at 1.8 a second; with no way off it swims to its nearest safe spot, `flee`), then finds a spot there. **It never takes a spot within an alarm's reach** (`freeSpots`), so a dart never ends back beside the player or the catfish, and moving on and hunting never take it there.
- **The toe-bite:** a player in the water whose feet (the bottom half block of their body, toes to shins, my pick) come within 0.6 blocks of its claws, no more than 70 degrees off straight ahead (its strike's arc): it strikes (`strike`, lunging up to 0.3 toward the nearest point of the feet) and at the clip's `hold` note (clip tick 4, as a catch) bites if the feet are still within 0.8: 3 harm, 1.5 hearts (a mob's attack, so Minecraft scales it: 2.5 on easy, 4.5 on hard, none on peaceful); a creative player or spectator is struck all the same but never hurt (as the bees). Then it darts off. Any bug bites, hungry or full (my pick: defence and a mistake, not a meal). **How a player meets it:** wading straight at a bug it darts off first (at 2 blocks, before their feet reach its claws); a player creeping up crouched in front of it (alarming it only at 1) reaches its claws first and is bitten; so is one stepping into the water right in front of it.
- **On land** (put there now; under a light with step 4): a player within 2 (crouching 1), or a hit, makes it play dead: `play_dead_in`, then `play_dead` for 6 to 12 s (a hit while down: its time again; getting up or biting it goes on), then `play_dead_out`. Up, with a player within 1.5 it bites (`bite`, turning to them; at the clip's `hit` note, clip tick 6, if they are still within 1.5: 2 harm, 1 heart, creative never hurt) and crawls off; with nobody that near it just crawls off. **The crawl** (its first walking in the game): to the nearest water within 4 blocks (my pick: it gets back in), else 2 blocks straight away from the nearest player within 12 (or from where the hit came), at 0.14 blocks a second (Neon's clip's own pace; its `pace` is its crawl, so the shared walk turn reads it), at most 30 s; once in the water it settles there and swims to a spot. A player's punch knocks it a block or two (Minecraft's knockback): beside a pond often into the water, where it simply swims off (found by the pond test, which hurts it with no knockback).
- **Killed:** unchanged from step 1 (`death`; in the water it sinks to the bed first); its test passes. Dying while playing dead or crawling blends into `death` (checked below).
- **Its clip changes:** ten added to its body plan's `checks.switches` (Neon's file; noted in `docs/HANDOFF.md`): `hang_breathe`, `strike` and `hold_feed` into `swim_fast` (the darts), `swim_fast` into `hang_breathe`, `crawl` into `play_dead_in`, `play_dead_out` into `crawl` and into `bite`, `bite` into `crawl`, `play_dead` and `crawl` into `death`. `body_plan.py check` OK; `clip_check.py giant_water_bug --switches`: 0 of 33 flagged.
- **Tests** (`GiantWaterBugTests`, `river`, 8 new, 24 in all): a player wading 1.6 beside it sends it darting off to hang out of their reach, never struck; a crouching player 1.5 beside it is left be 5 s and standing up there sends it off; a survival player's feet just in front of its claws are bitten once, for 1.5 hearts at the level's difficulty, and it darts off and hangs out of their reach; a creative player's feet are struck but never hurt; a catfish 2 beside it sends it off to hang out of its reach; on land a survival player 1 block off makes it play dead (still while down), get up, bite once for a heart and crawl off away; hit on land from 4 blocks it plays dead and crawls off away, biting nobody; on the grass beside a pond, hurt, it plays dead, crawls into the pond and hangs. Players are mock players held where the test puts them. The bug's 24 tests passed; the `river` run (6 servers) passed but for two listed flakes that passed alone 3 of 3 (BUGS 537, the otters' roll and tangle; BUGS 332, the tadpole beside four frogs).
- **Balance:** the toe-bite is 1.5 hearts once and the land bite 1 heart once, then it leaves: a sting, not a danger (the bees and the bull shark stay the river's real threats). Seen in play mostly as bugs zipping off along the bottom as a player wades in; the bite is for the player who creeps up on one or steps in on top of it. With 2 bugs near a player at most, nothing here can wear a player down.
- **Film** `giant_water_bug_danger` (in the same file: its land clips on still bugs, then a live bug on the grass beside a pool hurt by the damage command, playing dead, crawling into the pool and hanging; the film's camera is a spectator, which it never minds, so the toe-bite is in the tests only) waits for the user's go.

### Step 4, as built (2026-12-10, `claude/water-bug`; the user: "Start step 4")

- **It flies only for a reason it senses** (the user's rule that every clip plays for a real reason, never a roll: the plan's "once in about 4 nights" at random is replaced). Hanging at its spot on a dry night in the rains (the shared season source, `Seasons`: always the rains till seasons come), 20:00 to 2:00, it looks every 5 s and leaves its water at most once a night: **a light it senses pulls it** when it last left its water 4 nights ago or more (my pick: so about once in 4 nights where a light is near, as the plan meant); else, **hungry a whole game day with no meal in its water** (my pick: its water empty for it), it flies to other water 16 to 48 blocks from its home (the nearest it can come down on, looked for ring by ring), its home from then on. **Out of the water** (put on land, crawled off, or 4:30 come at a light) it flies to the nearest water within 48 blocks on any dry night, 20:00 to 6:00 (none found: it looks again a minute later).
- **The takeoff from the water:** it swims up (`swim`) till its body floats at the surface, then plays `takeoff`: over the clip's 6-tick blend its feet rise 0.075 blocks (the swim clip draws its body 7.5 px over its feet, a ground clip at them, so its body keeps its place), and from clip tick 12 to 18, as the clip lifts its body 11.5 px, its feet rise into the air over the water block (0.16 blocks). From land it takes off where it stands, its flight starting 0.02 blocks clear of the ground (as from the water).
- **The flight:** `fly` on the flight planner in the air (`FLY_WINGS`: 0.35 to each side, 0.3 tall, 3 blocks a second); a flight over 8 blocks goes up to 3 blocks over the highest ground under it, along and down (the moth's long-flight route, moved into the shared `HoverFlight.cruise`, `cruiseWay` and `ground`, the moth now on them; never a copy); turned to its way and tilted to its climb as it swims.
- **Coming down:** its flight ends 0.2 blocks over the ground (or in the air over a water block) and `land` lowers it the rest over the blend and the clip's thump (12 ticks). **By a light:** on dry, firm ground within 2 blocks of the light's column and at most 6 under it (none where a player would alarm it), any one of them (my pick: it thumps down anywhere near), then it crawls in (`crawl`) to the ground nearest the light (on the light block itself never) and keeps still there facing it (`idle`). **On water:** at the middle of the water block, its body at the surface; then into its swim its feet sink 0.075 over the blend, that water becomes its home and it swims to a spot.
- **At the light** till 4:30 (or its light broken or out, or the day come), then back to water. The light is sensed by the moth's rule, moved into the shared `animal/LightSense` (the moth calls it): a torch, a lantern, glowstone or a campfire, never fire. A player near makes it play dead as on any land (step 3).
- **Hit in flight** it comes down in its `land` (its wings folding) on what is under it, playing dead on the ground (on the water it settles); hit taking off or coming down it drops at once (on land it plays dead, in the water it darts). **Killed in flight** it plays `land` as it drops, then `death`: a straight blend from `fly` snapped its open wings shut 164 degrees in 6 ticks (the clip checker flagged `fly` into `death` and into `play_dead_in`), so the shared small creatures got a hook, `SmallCreature.deathAnim`, for a kind that plays more than its `death`.
- **Its clip changes:** eight added to its body plan's `checks.switches` (Neon's file; noted in `docs/HANDOFF.md`): `swim` and `crawl` into `takeoff`, `land` into `swim`, `takeoff` into `swim_fast`, `takeoff` and `land` into `play_dead_in` and into `death`. `body_plan.py check` OK; `clip_check.py giant_water_bug --switches`: 0 of 41 flagged.
- **Saved:** the night it last left its water, how long it has gone hungry, the light it sits by.
- **Tests** `GiantWaterBugTests` (`river`, 4 new, 28 passed): at 21:00 a glowstone on the bank pulls a bug from its pool, it comes down within 2 blocks of it, crawls in beside it, flies back at 4:30 and hangs (`atNightAWaterBugFliesToALightAndBackToWaterBeforeDawn`); by day, or having left its water last night, a light does not pull it, 4 nights on it does (`aLightPullsTheWaterBugOnlyAtNightAndAtMostOnceInFourNights`); hungry a day with no meal it flies to another pool and hangs there, its home there (`aWaterBugWithNoMealForADayFliesToOtherWater`); on the grass at night it flies to water, and hit in flight it comes down and plays dead, then gets up and goes on to the pool (`onLandAtNightTheWaterBugFliesToWaterHitInFlightItDropsAndPlaysDead`); in all four its body in flight is in open air every tick and never moves faster than its flight. **Found by the `river,land` run and fixed:** taking off from the ground, its flight began with its body box resting exactly on the grass, which rounding counted as inside it at some places in the world (the light test failed once beside others); its flight now starts 0.02 blocks clear, as from the water. The `river,land` run (6 servers, 7 minutes): otherwise only known flakes and open bugs, code the step did not touch (lines added to BUGS 525, 537, 539, 574, 621; 650 new, a tortoise test that passed alone 3 of 3). After the fix, a second `river` run: every water bug test passed beside the others; only the otters' two duet flakes (BUGS 523, 537) failed, passing alone 3 of 3.
- **Balance:** most savanna water has no light within 30 blocks, so most bugs fly only when their water is empty for them: a pool with no prey loses its bugs within a day or two to water with prey within 48 blocks (a 16 s flight at most), so bugs gather where the tadpoles and barbs are. By a player's camp with a lantern near a pond, each of the at most 2 bugs near a player comes once in 4 nights: some nights one or two bugs buzz in and thump down by the lantern, most nights none, which keeps it a surprise. Bugs more than 64 blocks from every player go (the insects' rule), so a flight never builds up bugs anywhere. Measuring how often a player sees one is step 5's soak.
- **Film** `giant_water_bug_flight` (in the same file: `takeoff`, `fly` and `land` on still bugs, then at 21:00 a live bug in a pool with a lantern on a fence post 8 blocks off: it flies to the post, comes down and crawls in, and at 4:30 flies back and hangs) waits for the user's go.

### Step 5, as built (2026-12-10, `claude/water-bug`; the user: "Yea start step 5")

- **Its own spawn group** (the spawning check list, `CLAUDE.md`): `antcolonies:water_bug` (`registry/SavannaMobCategories.waterBug`, `META-INF/enumextensions.json`), cap 2 round a player, friendly, tried every tick (as the moths), gone past 64 like the insects; it was `misc` (spawn egg only) till now. Every savanna water biome lists it at weight 10, one at a time (`biome_modifier/giant_water_bug_spawns.json`); one at a spot (`getMaxSpawnClusterSize` 1). The river zones give it the dragonfly's shares (`worldgen/RiverZones`: none at the coast, half on the near river, all on the mid river and in the oxbows and pans, a quarter far inland), and the quiet-savanna gate holds.
- **Where:** Minecraft's spawner draws one height in a column and keeps it, so it may spawn at any height in a column's water (`IN_WATER`) whose top water is still and open above (nothing but a floating plant over it), all water from there up, with a hang spot within 3 blocks (`GiantWaterBugEntity.canSpawn`, `SPAWN_SPOT` 3, my pick: by the banks, reeds, mats and pads, never out in open water); water in its box does not stop it (`checkSpawnObstruction`, as the dragonfly's). The world's own spawns are set down on the best hang spot within 3 blocks of the column drawn (a reed before a mat's edge before the bank, then the nearest) and hang there (`finalizeSpawn`, `spawnSpot`); an egg or a summon is put where it is, as before.
- **Spots (the check list's step 4, `worldWouldSpawn`):** across the middle row of a basin 15 wide and 3 deep the world passes it at 24 of 75 heights (the water within 3 blocks of each bank), 45 with a reed column in the middle; never in the bed, over the water, 4 or more blocks from a spot or under a stone lid. It is the only kind in its group, so its weight stands against nothing.
- **The pond soak** (`stressWaterBugPond`, run only when named): a game day from 6:00 in a pond 19 across and 2 deep with five reed columns, 2 bugs, 8 tadpoles and 10 barbs refilled a minute after each is eaten. **4 catches** (3 tadpoles, 1 barb; 2 by each bug) at 8:00, 9:00, 20:00 and 1:00: each bug hunts at once, then is full 6 or 12 game hours after each meal (step 2), so about 2 meals a game day each, not the plan's "up to about 4". **A player watching the pond** sees the first catch within 2 minutes of the bugs coming hungry, then one about every 5 minutes on average, at worst about 9 (the plan guessed "within about 5 minutes": true on average). The prey never ran short. **Cost:** the two bugs 0.026 ms a tick in all (0.013 each).
- **The spawner's cost** (`whatTheSpawnerCostsForOurGroups`, run only when named): Minecraft's spawner now tries 18 of the mod's groups every tick (20 in all); a group costs about 0.08 ms a tick for one player by a river (1.48 ms for all 18, 20% of the tries in air or water) and 0.03 on land, and none while it is full: with its 2 bugs near a player the group is not tried. The bug's own spawn rule (its hang spots within 3 blocks) runs only for a try in water in a savanna water biome while the group is under its cap.
- **Balance:** 2 bugs near a player eat about 4 prey a game day against 16 tadpoles and 40 barbs the spawner keeps topping up: a pond visibly loses a tadpole now and then, nothing runs out. The share of 0 at the coast and a quarter far inland keeps them to the still and slow water, where the tadpoles and the dragonflies are.
- **Film** `giant_water_bug_view` (`tools/film/giant_water_bug_view.film`: a pond from one camera empty, with 2 bugs and with 20, the frame times in `frames.txt`) waits for the user's go, with the four scenes before it; the frame cost is not measured till then.
- **Test runs:** the bug's 30 tests passed (its 28, the spawn test, the soak); the spawn test's first run failed in the test itself (it asked Minecraft's "in water" flag, set only on a bug's first tick, right after the spawn; it now reads the water at its feet); the `river` run (6 servers, 2 minutes): only the otters' rear spar flake (BUGS 523), passed alone 3 of 3.
- **Check it in a new world** (spawns happen only in new or reloaded land and round a player who is not a spectator).

### The films (2026-12-10, `claude/water-bug`; the user: "Yea do the films")

- **Cameras checked first** (`CLAUDE.md`, cameras clear): a camera straight over a bug hanging at a reed would have sat in the reed's top with two reed blocks in the way, so the reed and hunt scenes look down from 1.5 out, 1.5 back and 3.5 up (`high`); the hunt's low camera would have grazed the bed as the bug stalks along it, so it films from mid-water (`side`), as the reed scene does; the danger scene's three-quarter camera looks from the pool's side. Cameras add up within a scene, so the hunt and danger scenes drop the still clips' cameras first.
- **Filmed:** the five scenes in `tools/film/giant_water_bug_frames.film`, three times (once more after the fixes below, once more to check them; the hunt's catch is filmed every tick, `giant_water_bug_hunt_catch`), and the frame cost (`giant_water_bug_view.film`). Right as made: the hang at a reed and at a bank, the swim, the stalk of a snail on the bed, the strike, the hold and feed at the surface, playing dead when hit, the crawl back to water, the takeoff from the water, the flight and the landing.
- **Fixed from the films:**
  - **A bug new to sight is drawn once its first clip has blended in** (`SmallCreature.blendingIn`, `client/SmallCreatureRenderer`, for every small creature): GeckoLib blends a creature first seen in from its model's rest pose, and the water bug's has its wings open: they flicked shut over its first 3 frames, its legs dipped 0.09 into the bed. Its first clip now blends in over 1 tick and it is hidden 2 ticks, shadow too; it appears already in its clip (hidden for its whole 6-tick blend at first, it popped in 0.3 s late and the films' still clips lost their first 6 ticks; refilmed, now 1 or 2 pictures). A blend of 0 is no way round it: GeckoLib then skips the first clip (read in its controller).
  - **By a light it comes down on the first ground by it it reaches, then crawls in to the ground nearest the light on its side** (was a random ground within 2, then always the same side of the light): it often landed past the lantern and crawled a slow U-turn back round it for 27 s; now down on the pond's side facing the light, 1 block in about 7 s, and the random pick is gone (the user's rule: reasons, not dice).
  - **A catch is drawn pulled into the claws over 3 ticks** (`client/GiantWaterBugRenderer.yank`, eased out) from where the server took it (`GiantWaterBugEntity.caughtFrom`, synced): caught up to 0.8 blocks off at the strike's hold, a snail on the bed jumped 0.3 blocks into the claws in one tick. The first try took the prey's last place from the client, which had already been moved most of the way to the bug; the server's place works (filmed every tick).
  - **At a bank its feet are 0.38 out** (`BANK_OUT`, was 0.30): its straps went 0.05 into the bank as they lay back into its swim on leaving; its tail tip is now 0.10 off the bank.
- **Left for Neon** (BUGS 651, `docs/HANDOFF.md`): the `crawl` lifts each foot only 1.4 px for 3 of its 18 ticks, so the feet come forward along the ground (0.55 to 1.8 px a tick, the planted feet right at its pace); the `death` clip's beak tip lies 1.2 px in the ground; the takeoff from land presses the hind feet up to 3 px into it.
- **The frame cost** (`frames.txt`, median a frame on the user's PC): the pond empty 1.57 ms, with 2 bugs 2.20, with 20 bugs 5.20: about 0.2 ms a bug a frame (its 33 bones, see-through wings and fringes), so 0.4 to 0.6 ms for the 2 a player meets; twenty would be heavy, which the spawn cap of 2 keeps away.
- **Tests:** `river` (6 servers): all passed but `waterBugHangsByTheBankWithNoPlants`, which checked the old 0.30 (it now reads `BANK_OUT`; passed).

Every step: `./gradlew build`, the game tests of the categories it touches (the bug's own tests in `river`, with the
river animals it eats; the moth's `land` tests when its light code moves in step 4), the offline clip checks. The films
(`tools/film/giant_water_bug_frames.film`: the hang, the ambush, the stalk, a catch held, the toe-bite, play dead and bite,
the flight to a lantern) are written as each step goes and **wait for the user's go** (no films till the user says).

**Later, not now:** the eggs and the male watering them (Neon's clips first); spent mayflies as prey (with the mayflies);
who eats the bug; an empty skin left after a meal; the spider catching one under a light.

**My additions, listed so the user can say no:** the stalk of slow prey (real bugs mostly wait; without it the hunt is
rarely seen), moving to a new hang spot after 3 empty minutes, the barb schools bursting at a strike, the toe-bite in the
water, flights also to new water when no light is near, a fed bug letting prey pass.
