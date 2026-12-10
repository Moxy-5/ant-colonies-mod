# Neon's prey batch 2 in the game: the locust, the rhinoceros beetle, the dragonfly and the moth (planned 2026-12-08)

The user, 2026-12-08: "lets start adding the new bugs ive designed into the game look to neons hand off for the
information and come back to me with a plan before starting", then, on this plan: "Yes, start". Neon's four cards, all
user-approved on `neon/studio`: `docs/handoff/savanna_locust.md` (9 clips, two coats), `docs/handoff/rhinoceros_beetle.md`
(8 clips, a horned male and a hornless female, two coats each), `docs/handoff/dragonfly.md` (11 clips, two coats, see-through
wings) and `docs/handoff/deaths_head_hawk_moth.md` (11 clips, two coats). Taken from `neon/studio` file by file (step 0), not
merged: the branch also holds the elephant and the honey badger (not bugs) and the sun beetle's remake (step 5).

Animals are fun first (`CLAUDE.md`): every number here is my pick, inspired by the real insects, no source checking. The
sizes are the user's through Neon, on the scale prey batch 1 set (`docs/plans/tarantula-and-prey-game.md`, "The sizes").

## What I found before starting

- **The sun beetle's remake breaks the spider's beetle catch if taken as it is:** Neon's remake renames its wing bones
  (`wing_l1..3`, `wing_l_hinge` become `wing_l_inner`, `wing_l_outer`) and its clip file lacks the four clips the spider's
  catch plays (`duet_taken`, `duet_taken_small`, `duet_taken_big`, `in_fangs`, made by `tools/spider_take_beetle.py`). So it
  is its own step (5), the catch made again on the new wings.
- **The moth already has a plan:** `docs/plans/lilies-and-moth.md`, steps 5 and 6. Now the bees are in, its hive raid (that
  plan's "Ready for the bees") comes with it.
- **The moth has no warm-up shiver** (that plan's `warm_up`): asked of Neon in `docs/HANDOFF.md`; till then it takes off
  without one.
- **Folding wings and see-through wings:** the locust's and the beetle's hind wings fold by shrinking their bones, the
  dragonfly's are see-through; the eagle and the bees already draw both, checked again on the films.
- **None of the four has block moves:** the cards say they fly over a one-block ledge.

## The steps

0. **Neon's files in** (the four insects only), loaded and checked (`body_plan.py check`, the build's model checks); the
   dragonfly, locust and beetle on `docs/LIVING-THINGS.md`.
1. **The savanna locust** (below, "Step 1").
2. **The rhinoceros beetle:** out at dusk; by day dug in under fallen wood; at night to rotting wood (fallen branches, dead
   trunks) digging at it (`dig_push`); two males at one log face off with their horns (`horn_threat`), the smaller backs
   off; poked, it tosses its horn; over a ledge it flies (`takeoff`, `fly`, `land`). Half females (hornless), about one in 6
   the obsidian coat. Its own rare spawn group.
3. **The dragonfly:** by day over still water (pans, oxbows, slow rivers): patrols its stretch of bank, hovering and
   darting; perches on plant tops and the lotus pads (Neon's `pad_perches`); points its tail at the sun at midday
   (`sun_obelisk`); a female dips her tail in the water to lay eggs (`tail_dip`); males chase rivals off (`dart_fly`); a
   player close and it darts off; at night on a plant. Flown like the bees (smooth curves and hovering: the bees' flight made
   shared, not copied). Its own spawn group by water.
4. **The death's-head hawk moth,** as `docs/plans/lilies-and-moth.md` plans it (step 5 there): by day on tree bark, at dusk
   off to hover and sip at river lilies, ripe raisin fruit and acacia sap (`feed_sip`), circling lights, the yellow-wing
   warning and squeak; and the hive raid: at night it walks into a wild hive for honey, the bees let it be, now and then one
   is stung to death inside.
5. **The sun beetle's new wings,** the spider's beetle catch made again on them.
6. **The check:** a day and night soak, the frames with many locusts, a new world walked by the user.

Every step: game tests (`land`, on 4 servers, the user 2026-12-08), the spawning check list (`CLAUDE.md`), and the films
from three sides at the end of the step's work (the user, 2026-12-08: "run films at the end").

**Later, not now:** the spider catching the new insects (each a duet of its own), dragonflies catching bees, locust swarms
(the golden coat; it changes play, so asked first), the moth's caterpillar.

**My additions, listed so the user can say no:** the locust's leap away, the beetle's horn contests, the dragonfly's
territories and egg-dipping, the moth's hive raid.

## Step 1, the savanna locust (my picks)

The real one: a grasshopper of the open grass; solitary ones (green) live spread out, feed on grass by day, sit still in
the grass at night, and when something comes near they kick off with their hind legs and fly a few metres, often gliding the
last of it, and land in the grass again. Crowded for long they turn into the yellow and black swarming kind (Neon's second
coat), which waits for a swarm step.

- **By day** (7:00 to 18:00, dry) it grazes green grass (`graze_chomp` 10 s at a plant, a rest of 20 s, then the next plant
  within 6 blocks, never one of its last 5); walks to near food (`walk`, 0.08 blocks a second, its clip's pace) and flies to
  food more than 2 blocks off (5 planned; its walk is so slow that 5 blocks took a minute). **At night and in rain** it sits still in the grass.
- **Its escape, the leap:** a player within 3 blocks (crouching 1.5), the spider or a moving big animal within 2.5, a hit,
  and it crouches (`jump_charge`), kicks off (`jump_launch`, the flight carrying it from its first tick), flies
  (`flutter_fly`, 3.5 blocks a second), glides down the last of the way (`swarm_glide`: the line's descent, its real
  reason), and lands (`jump_land`) 6 to 12 blocks away, straight away from the danger give or take 30 degrees. Day or night,
  rain or dry: real grasshoppers jump at any hour. Followed, it leaps again.
- **Over a ledge it leaps:** it has no block moves (the card); a step up or down on its route within its next few steps and
  it takes off and lands past it (the same leap, short).
- **Its flight is the sun beetle's** (`BeetleFlight`'s line up, level and down), the take off, carrying and landing moved out
  of the sun beetle into one shared part for prey that fly (`PreyFlier`), never copied.
- **Coat:** the green one (Neon's "Emerald Solitary"); the golden swarm coat waits for the swarm step.
- **Spawning:** in the insects' group (`savanna_insect`, cap 40) beside the cricket, the shield bug and the sun beetle: weight
  25, in twos to fours, inside a plant it hides in, as they are.
- **Box:** the card's 0.34 by 0.22.

### Step 1, as built (2026-12-08, `claude/prey-batch2`)

- **The shared flier** `animal/PreyFlier` (between `PreyInsect` and the kind): its flight (`BeetleFlight`), the takeoff played
  on the ground, the carried doings, the landing, flying to far food and far cover, flying away from a danger
  (`flyAwayFrom`), never hurt by a fall; the kind says its doings, speed, reach and when it may fly. The sun beetle moved
  onto it with nothing changed (its four tests pass as before).
- **Small creatures with no block moves:** `SmallCreature.moves()` may be null (the rider is built with no edges and never
  starts a move); such a flier leaps over a step on its route (`PreyFlier.pastStep`: a change of level within its next
  steps and within 1.6 blocks, it flies to the step's far level a block past it). A led small creature (a test's or a film's) now hands on a
  played-out one-shot clip as a free one does; only a duet holds it (the first test run: a led locust stood crouched for
  good).
- **Shared prey bits:** the gait it runs on is its kind's (`PreyInsect.fleeGait`, the locust's `walk`); going to cover is
  its kind's way there (`goTo`: a flier leaps to far cover).
- **The locust** `animal/SavannaLocustEntity` as planned above; its glide is played when its line goes down
  (`BeetleFlight.descending`, `inFlight`); with no room for a leap (under a block, hemmed in) it walks off.
- **Body plan:** a `gaits` section (its walk only, 0.4 to 1.6 times) and six more clip changes the game plays in
  `checks.switches` (walk and grazing into the crouch, the glide and a short kick-off into the landing, the landing into a
  walk); `clip_check.py savanna_locust --switches`: 9 clips and 18 changes, none flagged.
- **Tests** `SavannaLocustTests` (`land`): leaps away from a player by day and by night (crouch, kick-off, fly, glide, land in
  order, 5 or more blocks off), grazes by day and sits still in the grass at night, leaps up a step and down again (never a
  climb on foot), walks at its clip's pace; and in `SmallCreatureTests` beside the other three: spawning (weight 25, twos to
  fours), the forty-insect stress test (now 16 crickets, 10 shield bugs, 6 sun beetles and 8 locusts), the walking turns (given 3,200 ticks, the locust walking round the wall in about 2,500).
- **Its walk on the film:** the shared `MoveRider` counted a body as standing below 0.004 blocks a tick and the locust walks
  0.0041, so its walk flicked to its idle every few ticks; the standing line is now the animal's (`MoveRider.Setup.still`,
  a small creature half its walk's pace a tick, at most 0.004: only kinds as slow as the locust change).
- **Tests and film:** the small creatures' 71 tests pass on 4 servers; `tools/film/savanna_locust_frames.film` (its 9 clips
  frozen from three sides, then the leap up a step and down again from three sides, recorded): nothing in a block on the
  move; the crouch, kick-off, flutter, glide and landing each seen; a hind foot 0.02 of a block into the ground in
  `jump_launch` filmed standing (in play the flight has lifted it by then). A film's `step` runs the game ahead faster
  than its recording samples (the game's tick `ft` jumps, then stands): a still stretch there is the film, not the animal.

## Step 2, the rhinoceros beetle (my picks)

The real one: *Oryctes* and its kin, big dynastine scarabs; the adults come out at night, fly heavily between rotting wood,
palms and dung, dig at it and in the soil beside it, and lie dug in by day. Males carry a horn whose length goes with their
size (big majors, small minors); two males at one feeding spot push and pry at each other with their horns and the loser
leaves. Disturbed, they squeak (they rub the abdomen against the wing cases) and push back. Fun first; every number here is
my pick.

- **At night** (18:30 to 5:30, dry) to rotting wood within 12 blocks (fallen branches, dead trunks, bleached logs, rotten
  wood: the tag `rhinoceros_beetle_wood`), standing at the wood's foot facing it and digging (`dig_push`, 40 s), a rest of
  30 s, the next spot (never one of its last 5); wood more than 3 blocks off it flies to (2 blocks a second, the shared
  `PreyFlier`); its walk is 0.16 blocks a second.
- **By day and in rain** it digs itself in beside rotting wood within 12 blocks (else under a plant near it): `dig_push` 5 s
  facing the wood, then still, drawn half its height down in the soil (dirt, grass, mud or sand only), eased in over 2 s and
  out over 0.6 s; dug in, it notices only a touch.
- **Horn contests:** a male digging at wood with another male within 1.3 blocks: both turn to face, two tosses each
  (`horn_threat`, the click of shell at the toss's top), then the smaller (by size) gives way and flies off; for 2 minutes
  it keeps off every spot within 4 blocks of the winner (a short branch whole, a long log's far end still free), even with
  no other wood near; each left in peace 30 s after. (First built as a cost, spots within 2.5 blocks its last choice: on
  its film the loser flew 10.7 blocks off and straight back to the only branch, 2.2 blocks from the winner, 7 s later.)
- **Dangers:** a player within 1.5 blocks (crouching 0.75), the spider 2, a big animal on the move 1.5: it freezes facing it;
  kept near 10 s it leaves; touched or hit, it tosses its horn at it with a squeak, then leaves: flying off 6 to 10 blocks
  when it may (any hour, not in rain), else on foot.
- **Over a ledge it flies** (no block moves, as the locust).
- **Looks:** half females (hornless, Neon's female model), one in 6 the obsidian coat; males 0.8 to 1.15 of their size,
  females 0.9 to 1.05.
- **Spawning:** its own group (`rhinoceros_beetle`, cap 4, gone past 64 as the other insects), weight 10 in ones and twos,
  only at the ground's top within 3 blocks of rotting wood.

### Step 2, as built (2026-12-08, `claude/prey-batch2`)

- **`animal/RhinocerosBeetleEntity`** on `PreyFlier`, as above. Its contest is its own (`rival`, `roundsLeft`; both beetles
  busy while it lasts, so their minds wait), its toss's leaving put off till the toss has played (`fleeAfter`).
- **Shared bits:** a small creature says the model and coat it is drawn with (`SmallCreature.look`, `coat`; the shield bug's
  coat now through it, `SmallCreatureModel` no longer names it) and how far its drawing sinks (`drawnSink`); a prey insect
  says where it hides (`PreyInsect.hideSpot`) and what it does there (`atCover`), the others as before.
- **Body plan:** a `gaits` section (its walk only) and eight more clip changes the game plays (digging and walking, a takeoff
  or toss from a walk, a walk after a landing or toss, a toss while digging, a flight off after a toss); `clip_check.py
  rhinoceros_beetle --switches` on the male and the female model: 8 clips and 19 changes, none flagged.
- **Tests** `RhinocerosBeetleTests` (`land`, 6): its spawning (own group, every savanna, by wood only: 59 of 900 draws round
  a 3-block branch), flies to wood at night, digs at it and digs in by day beside it, two males toss twice each and the
  smaller flies off, a dug-in female tossing at a player who stands against her (0 degrees off) then flying off, flies up a
  step and down again, walks at its clip's pace (0.157 against 0.160); and the walking turns in `SmallCreatureTests` (1.79
  degrees a tick, allowed 1.80). The small creatures' 62 tests pass on 4 servers.
- **Filmed** (`tools/film/rhinoceros_beetle_frames.film`, four scenes, frozen and stepped from three sides, the last
  three recorded): every clip of the male, the female's idle, toss, takeoff and flight in obsidian, both coats on both
  sexes (the females hornless); no part in a block on any clip or on the move, but for the dug-in beetle, drawn 0.10 of
  a block down on purpose; it walks up to the step, takes off, flies over it and lands, then turns round on top (about
  100 ticks on the spot, its walking turn) and flies down; dug in, it pushes at the branch 5 s and sinks into a dark ring;
  the contest: both face, toss twice, the smaller flies 10.7 blocks off. **Found and fixed from the film:** the loser
  came straight back (above), now kept off; kept off with no wood near, it went looking a few blocks off by air again
  the tick it landed, every 1 to 6 s (a hungry prey insect with nothing in sight looks again after 5 s, a walker's wait a
  flier spent in the air): now the wait runs only on its feet (`PreyInsect` FeedGoal), for every flier (the sun beetle,
  the locust, the beetle); the small creatures' 55 tests pass on 4 servers. The film's recording showed the flight down
  held still over the edge 100 ticks, while the film ran 200 ticks fast with no pictures: the step test now checks it
  (at most 1 tick still in the air on a real server), so the hold was the fast run's recording. The film's own faults (white squares in four clips: a film beetle sent into
  the void puffed its death smoke where the camera last drew it, on the stage; the way down filmed before the beetle
  got there; the contest's first frames in the last scene's death smoke) fixed in the film. Seen and left: the first
  picture of a scene draws the beetle in its model's rest pose (wings out) for one frame, before the client catches up
  (the branch is not drawn in it either); a beetle first comes into a player's world 64 blocks off, past its draw
  distance of 32, so no player sees it.

## Step 3, the dragonfly (my picks)

The real one: *Anax* emperors and their kin. A male holds a stretch of bank over still water by day, flying long beats over
it at about knee height, hovering, gliding, and darting out at any other male that comes in; the intruder is seen off and
goes elsewhere. Both catch small flies on the wing. A female, her eggs ripe from her meals, comes down to the water and
dips her tail into it (or into a plant at the surface) to lay. At midday a perched one points its tail at the sun (the
obelisk: the least body to the sun). They roost on plants at night and keep still in rain. Fun first; every number here
is my pick.

- **Its stretch:** where it first came, by still water (a water source open to the sky: pans, oxbows, slow rivers); its
  beats fly to points 0.7 to 1.5 blocks over that water within 10 blocks of home, 3 to 8 blocks a leg, gliding (`glide`)
  at 3.5 blocks a second and slowing to a hover (`hover`) at each leg's end for 1 to 3 s; after 4 to 8 legs it perches.
- **Its perches:** the top of a plant with nothing over it within its stretch (grass, tall and dry grass, flowers, reeds,
  the lilies and the woodland flowers: any plant with no collision), a lotus's floating pads (Neon's `pad_perches`), else
  the bank's ground beside the water; facing its water. Perched 10 to 25 s (`idle_perch`); at midday (11:00 to 15:00, dry)
  40 to 60 s, its tail to the sun (`sun_obelisk_in`, `sun_obelisk`, `sun_obelisk_out` as it leaves).
- **Its hours:** 7:00 to 18:30, dry. Then (or in rain) it flies to a perch in its stretch and keeps still there till
  morning (and the rain stops).
- **Flown like the bees:** the bees' flight made shared (`HoverFlight`, was `BeeFlight`): a route through open air as one
  smooth curve, slowing to a hover at its end; each kind says its body's size and its speed. Takeoff (`takeoff`, 0.85 s)
  and landing (`land`, 0.75 s) are played on the perch.
- **Hawking flies:** hungry (a minute since its last fly) with a fly cloud within 12 blocks, it darts into the cloud
  (`dart_fly`, 9 blocks a second) and takes one fly from it (the cloud's own count: one comes back a minute), then hovers 2 s
  chewing. The fly clouds hang over the same shallows, so a pond with flies has busy dragonflies.
- **Males see rivals off:** a male within 8 blocks of home with another male within 5 blocks of his home darts at it (the
  bigger one chases when both see each other); the one chased darts 10 to 14 blocks away from the chaser and takes the
  still water nearest there as its new home (no water there: it keeps its home and comes back later). Two males at one pond
  settle in a chase or two.
- **A female lays:** after 3 flies her eggs are ripe; she goes to still water in her stretch, comes down to the surface and
  dips her tail (`tail_dip`, one run of the clip, two dips) at 5 spots about 0.7 blocks apart, then goes back up; 3 more
  flies and she lays again.
- **Dangers:** a player within 3 blocks (crouching 1.5), the spider within 2, a big animal on the move within 3: it darts off
  6 to 10 blocks away from it (a perched one takes off first) and carries on from there. Hit, the same.
- **Looks:** 6 in 10 the Blue Emperor coat, 4 in 10 the Emerald Cruiser, either sex; size 0.92 to 1.08; the wings drawn
  see-through. It never walks (no gait) and has no block moves.
- **Spawning:** its own group (`dragonfly`, cap 6, gone past 64 as the insects), weight 10 in ones and twos, by still water
  (**changed 2026-12-09, the user: "a cool solo hunter you see once in a while": cap 1, one at a spot, tried only every 20
  seconds; then one spawn in 2 a couple, a male and a female on one stretch of water**; see HISTORY)
  (the water there or the bank within 2 blocks of it), set down on a perch near; its zone shares: none at the coast, half on
  the near river, all on the mid river, a quarter far inland (fast, narrow), all in the oxbows and pans.

### Step 3, as built (2026-12-09, `claude/prey-batch2`)

- **`animal/DragonflyEntity`**, a `SmallCreature` with no legs to walk on: alive it is placed by its flight each tick (no
  physics, no gravity, as the honey bee), dead it falls. One mind in phases (perched, taking off, flying, holding, dipping,
  landing), each flight with its reason (a beat, to a perch, away, a chase, sent off, hawking, to lay); the clip follows
  its speed (a dart above 2.4 blocks a second, a glide above 2, each held till it slows under 1.6; else the hover), so a clip never
  flickers at a threshold. Its water is the open still water within 10 blocks of home, read again when home moves or a
  minute on; perches are scored by distance, a little chance, and a liking for plants by the water over bare ground.
- **Shared, not copied:** the bees' flight is now `animal/HoverFlight` (was `BeeFlight`): each kind gives its wings (its
  body's half width and height, its cruising speed; `HoverFlight.Wings`, the bee's `HoverFlight.BEE`), the route finder
  and the speed rule read them; the bees fly as before (their 7 tests pass). A small creature that never walks says so
  (`SmallCreature.walks()`): no gaits read, never "walking". The lilies' shapes give their pads' perches
  (`LilyShape.pads`, `GrownLilyBlock.pads`, from Neon's `pad_perches`) for the dragonfly to sit on a lotus pad.
- **Summoned with data** (`{Coat:1b}`, `{Flies:3}`; Minecraft's `/summon` with data skips its spawn set-up), it takes the
  still water within 8 blocks as home on its first tick and perches where it stands if on ground or a plant's top.
- **Body plan:** 10 more clip changes the game plays (the sun pose into takeoff, a landing into a hover or dart, a dart
  out of a dip, death from the air); `clip_check.py dragonfly --switches`: 11 clips, none flagged; the three deaths from
  the air (hover, glide, dart into `death`) flagged a blend jump of 4.9 to 8.1 px against the death clip's own 0.7, looked
  at (`references/anim_lab/dragonfly/sw_hover_death.png`): a smooth settle of the wings and legs, less than one wing beat;
  left (`checks.switches_about` says why).
- **Tests** `DragonflyTests` (`land`, 7): its spawning (its own group, cap 6, every savanna water biome at weight 10 in ones
  and twos; the world spawns it in a pond and the block over it and on the bank 1 to 2 blocks off, never 5 off; spawned
  the world's way it sits on a perch by its pond), beats over its water and perches (gliding, hovering 0.7 to 1.5 over the
  water, never in a block, never more than its stretch from home), the sun pose at noon and out at 9:30, roosting still at
  night, darting from a player, two males settling apart (the bigger chases, the smaller goes to the other pond), a female
  dipping with her feet at the surface and open water 0.44 round her and going back up, a hungry one taking a fly from a
  cloud; every flying tick checked for a block or water in its box, a jump past its dart and a sudden stop (a speed drop
  over 0.2 blocks a tick). With the bees' 7 and the small creatures' 18, 32 pass on 4 servers; after the film's two
  fixes (below) the dragonfly's and the bees' 14 again.
- **Filmed** (`tools/film/dragonfly_frames.film`, four scenes, frozen and stepped from three sides, the last three
  recorded): every clip of the Blue Emperor, both coats; the sun pose at noon (the tail straight up, the wings lowered
  forward); a female laying (down to the middle of her water, 5 dips, up, to a poppy, landing); a hungry male darting 6
  blocks into a fly cloud at up to 8.9 blocks a second (the 9 its own) and taking a fly. No part in a block, but a
  perched foot 0.01 into the grass on the death clip. **Found and fixed from the film:** dipping at the pool's edge row
  put her wing tips and front feet 0.01 to 0.05 into the bank (the bank stands a ninth of a block over the water's
  surface): now each dip spot has open water 0.45 round it (`DIP_CLEAR`), the first one the middle of the block her
  flight was aimed at, and the test checks it; a dart ended by a catch (or a chase given up) stopped dead, 5.7 blocks a
  second to nothing as drawn: now a hold carries on with its speed, losing 0.6 of it a tick (`HOLD_COAST`), drawn
  9 to 2.5 over 8 ticks, then still; the tests check every flying tick for a sudden stop. The film's own fault fixed:
  the three live scenes first ran unfrozen (about 7 ticks a picture). Seen and left: the clip scenes' one-shot clips
  (takeoff, land, death, the sun pose in and out) jump once each, where the film loops them back to their start (in
  the game each plays once and hands on); the moving body "jumps" in the laying scene are its flight speeding up from a
  near-still hover (0.07 to 0.17 blocks a tick); the wings' jumps are their beat.

## Step 4, the death's-head hawk moth (my picks)

The real one: *Acherontia atropos*, the biggest hawk moth over most of Africa. It rests by day on bark with its marbled
forewings folded flat over its body; it flies at night, fast and straight, and comes to lights; its tongue is short and
stout, so it hardly drinks at flowers: it walks into honey bee nests at night and drinks honey (it smells like a bee and
they mostly let it be, but some are stung to death inside), and sips tree sap and the juice of fruit. Grabbed or poked it
squeaks (air pushed out through its throat) and flashes its yellow hindwings. Fun first, as `docs/plans/lilies-and-moth.md`
plans it (its step 5); every number here is my pick, inspired by the real moth, no source checking.

- **Its night:** out from dusk (18:30, each one up to an hour later, fixed for each moth) to 4:30; then it flies to a day
  roost and keeps still there till dusk. In rain at night it rests on the nearest perch till the rain stops. No warm-up
  shiver yet (Neon's `warm_up` is asked for): it takes off straight from its perch.
- **Its day roost: tree bark.** A sturdy side face of a trunk block (`#antcolonies:tree_wood` or `#minecraft:logs`: the new
  acacias' trunks, baobabs, figs, dead trunks and fallen logs) 1 to 3 blocks over the ground within 32 blocks, open air in
  front of it: it clings there head up, its belly to the bark (Neon's `idle_perch` drawn turned onto the bark, as the bees
  cling to their comb). No tree near: the top of a plant or the ground near it.
- **Flown like the bees and the dragonfly** (`HoverFlight`): cruising (`cruise_fly`) at 4 blocks a second, about 3 blocks
  over the ground on flights longer than 8 blocks (up, along, down), hovering (`hover_fly`) when slow; its takeoff
  (`takeoff`, 0.85 s) and landing (`land`, 0.8 s) played on its perch, turning from the bark to level flight and back.
  A hover point needs room for its wings (0.6 blocks across), checked beside blocks as the dragonfly's.
- **Its foods, one list, picked by what it senses** (each a real reason for its `feed_sip`, the tongue uncurled):
  - a **light** it can sense (block light from a torch, lantern, lit campfire, glowstone or any block giving 10 or more;
    never fire or lava) reaching where it is, or a point 12 or 20 blocks round it: it follows the light up to its source;
  - a **wild hive** within 32 blocks, once a night (below, the raid);
  - an **open river lily with nectar** within 48 blocks (its scent carries): it hovers with its tongue at a flower 7 s
    (five runs of `feed_sip`) and takes a sip (`RiverLilyBlock.sip`), 2 or 3 flowers a plant while the nectar lasts;
  - a **raisin bush with fruit** (ripe berries or raisins) within 24: it hovers at an outer berry with its tongue in it
    23 s; it takes no bite (the fruit stays for the impala and the insects);
  - **sap at a living acacia's trunk** within 24: it hovers at the bark of the trunk's lowest two blocks 20 s;
  - nothing: it flies 8 to 16 blocks a new way and looks again.
  Nearest first within a kind, never one of its last 4 spots. After 3 to 5 feeds it rests 1 to 3 minutes on a perch (bark
  within 12 blocks, else a plant's top or the ground).
- **Where its tongue reaches:** measured on Neon's `feed_sip`, the tip uncurls 0.20 blocks ahead of its feet and 0.11 over
  them at the clip's middle; so it hovers with that point at the flower, berry or bark.
- **Lights:** it circles the light 1 to 2 minutes (loops 0.9 to 1.8 blocks round it and up to 0.6 over and under it, 2.5
  blocks a second, one smooth curve through them), then lands on a wall or the ground within 2.5 blocks of it and rests 2 to
  4 minutes; no light within 8 blocks of one it has circled tonight pulls it again. A player's base gets moths at night.
- **The warning:** resting (by day or night), a player within 1.5 blocks (0.8 crouching) or a hit: it throws its wings up
  (`threat_squeak_in`), shivers them with its squeak (`threat_squeak`, once, 1.6 s), folds them (`threat_squeak_out`) and
  flies 6 to 12 blocks away (by day to another bark roost). Hit in the air it squeaks and flies off. It never bites. The
  squeak: two quick rising chirps, made by `tools/moth_squeak.py` (my pick, as the lilies plan said).
- **The hive raid** (the bees' plan's "Ready for the bees"): at night, a wild hive within 32 blocks that is calm (not
  warned, angry or smoked), has honey (0.1 kg or more) and comb (not abandoned or raided), and has no other moth in it, once
  a night for each moth. A **hanging comb:** it lands on the curtain of bees on the comb's side, crawls 0.2 blocks in among
  them (`walk`, its clip's pace), stays a minute still among them drinking (`idle_perch`), and takes off. A **hollow:** it
  lands on the bark just under the slit, crawls up into it and is gone a minute inside (not drawn), then comes out head
  down onto the bark and takes off. Either way it takes 0.01 kg of the hive's honey (the hive book's store). The bees let
  it be (nothing in it angers a hive: only players do). **One raid in 6 it is stung to death inside:** on a comb it drops
  dead to the ground under it; from a hollow its body falls out of the slit; either way it lies there 3 minutes (other
  small creatures' bodies go after their death clip), to be found.
- **Looks:** 3 in 4 the Classic Savanna coat, 1 in 4 the Midnight Obsidian; size 0.9 to 1.1; the card's box 0.42 by 0.28.
  It never walks on routes (no gait): its only walk is the crawl into a hive. No block moves (it flies).
- **Spawning:** its own group (`night_moth`, cap 4, gone past 64 as the insects), weight 10, alone, every savanna through the
  quiet-savanna gate: at night in the air 1 to 4 blocks over dry land, hovering where it comes; by day only on bark (an air
  spot beside a trunk's side face 1 to 3 blocks over the ground), set clinging to it, so a moth can be found resting by day
  too (my addition: the lilies plan spawned it at night only).
- **Balance (to measure in the tests):** a moth's night is about 8 minutes of play: 2 bouts of 3 to 5 feeds, so about 4
  plants' nectar a night (about 10 sips); 4 moths empty a patch of 8 lilies (about 9 sips) early in the night and go on to
  fruit and sap, as the lilies plan meant; fruit untouched; the hives lose at most 0.04 kg a night to 4 moths, under 2 in
  100 of a woodland hive's spare honey a day. A moth's look round it reads each column's top within 48 blocks once a
  decision (every 20 s or more): its cost is measured in a test.

**My additions, listed so the user can say no:** day spawns on bark; the body lying 3 minutes after the bees kill it;
lights circled then rested by; the cruising height on long flights.

### Step 4, as built (2026-12-09, `claude/hawk-moth-20b389`; the user: "start step 4")

- **`animal/DeathsHeadHawkMothEntity`**, a `SmallCreature` that never walks on routes, placed by its flight each tick
  alive (no physics, no gravity, as the dragonfly) and falling dead. One mind in phases (perched, taking off, flying,
  holding, sipping, landing, crawling, in a hive, hidden in a hollow), each flight with its reason (a roam, to food, to a
  perch, away, to a light, round it, to a hive). The clip follows its speed (`cruise_fly` above 2.4 blocks a second, held
  till it slows under 1.6; else `hover_fly`). On bark it clings head up, belly to the bark: its body's turn on what it
  sits on is synced (`surface`) and the renderer (`client/DeathsHeadHawkMothRenderer`) turns it from that to level
  flight over takeoff's 17 ticks and back over the landing's 16; a moth with no perch yet (a film's still) is drawn level
  along its heading. Its look round (`scan`) reads each column's top within 48 blocks, chunk by chunk, once a decision (20
  s, or after 6 blocks moved): measured 2.1 ms in a woodland of 8 trees, 6 lilies and 2 bushes (5.1 before it read the
  chunks directly), 1.0 ms over open grass with one lily.
- **Shared, not copied:** flown on `HoverFlight` (the moth's `Wings`: 0.32 half span, 0.32 tall, 4 blocks a second),
  which gained two methods for it: `through` (a route through points flown as one curve: the long flight's climb, cruise
  and descent, the loops round a light) and `left` (how far it has to go: the next loop is planned before this one ends,
  so it never slows to a hover between loops). `SmallCreature.liesDead` (how long a body lies, the moth's 3 minutes after
  the bees). The dragonfly's `plantTop` for its plant perches; the bees' `turnOf` and `headAt` for its body's turn; the
  hives' book, mood, smoke and slots for the raid; the lilies' flowers and `sip`, the raisin bush's berries, one judge of
  a trunk that weeps sap (`AcaciaTrunkBlock.weepsSap`, new: a living acacia trunk only).
- **Its foods** as planned; its tongue's tip measured within 0.000 blocks of the lily's flower in the test; fruit fed at
  leaves every bite on the bush; sap at a living trunk's lowest two blocks, never a dead trunk's. **Lights:** loops 1.2 to
  1.8 blocks round it (raised from 0.9 by the tests: nearer, its wings caught the light block's corners), each loop drawn
  afresh up to 4 times when walls leave too few of its points clear, else it ends the circle and rests. **The raid:** the
  comb's side slot facing it, or a hollow's apron, then the crawl (0.06 blocks a second, Neon's walk's own pace); in a
  hollow it is drawn hidden, comes out head down. **Spawning:** the world's own check passes it at 861 of 1,800 spots in
  a field at night (the air 1 to 4 over the grass) and at the 12 beside one trunk by day (its 4 faces, 1 to 3 up).
- **Fixed on the way, BUGS 620:** the sun beetle sat eating sap at dead acacia trunks (the dead trunk is a kind of the
  living block); both insects now ask `weepsSap`.
- **Body plan:** 7 more clip changes the game plays (the warning's end into takeoff, a cruise into a landing, the crawl
  out of a landing and into takeoff, deaths from the air and at a flower); `clip_check.py deaths_head_hawk_moth
  --switches`: 11 clips, 22 changes, one flagged: `cruise_fly` into `death`, a 10 px blend jump against 1.5 in the clips,
  looked at (`references/anim_lab/deaths_head_hawk_moth/sw_cruise_fly_death.png`): the wings fold down smoothly over the
  4-tick blend, less than a wing beat; left (`checks.switches_about` says why).
- **Tests** `DeathsHeadHawkMothTests` (`land`, 10): its spawning (its own group, cap 4, every savanna at weight 10 alone;
  at night in the air over dry land, never over water or on the ground; by day only beside bark, spawned clinging to it),
  resting still on bark at noon and off at dusk, sipping a river lily's nectar with its tongue at the flower, feeding at
  ripe fruit without taking it, sipping sap at a living trunk and never a dead one with its tongue on (not in) the bark,
  circling a glowstone and resting by it, warning a player (wings up, one squeak, wings down) and flying to another trunk,
  raiding a hanging comb (in among the bees, a little honey drunk, the hive calm throughout), stung to death in a hollow
  (hidden inside, its body falling out to lie under it), and its look round's cost; every flying tick checked for a block
  or water in its box, a jump past its cruise and a sudden stop. With the bees', the dragonfly's and the small
  creatures' tests (`HoverFlight` and `SmallCreature` changed), 42 pass on 4 servers but one: the dragonfly's chase stops
  short in a tick now and then (BUGS 621, there before this step: the moth's changes do not touch it).
- **Film** `tools/film/deaths_head_hawk_moth_frames.film` written, cameras checked, **not filmed** (the user's rule,
  2026-12-09): every clip of both coats; resting on bark and off at dusk; at a lily; round a light; in a comb.
- **Balance:** a night (18:30 to 4:30, about 8 minutes of play) is 2 or 3 bouts of 3 to 5 feeds with 1 to 3 minute rests,
  so 8 to 12 feeds a moth; a lily feed takes 2 or 3 of a plant's 3 sips, so one moth working only lilies dries 8 to 12
  plants a night, and 4 moths (their cap round a player) about 40. The moths are the only drinkers of the lilies' nectar
  (it fills again each morning), so a dry patch only sends them on to fruit and sap; the fruit is never taken (the impala
  and the insects keep it); the hives lose at most 0.04 kg a night to 4 moths (one raid each), under 2 in 100 of a
  woodland hive's spare honey a day, and the bees' cost does not change (no bee comes out at night for a moth). One raid
  in 6 kills the moth: the group spawns another. The look round at 2 ms once in 20 s for each of at most 4 moths is about
  0.4 ms a second, under 1 in 100 of a tick's time.
- **Under the leaves (2026-12-10, `claude/moth-leaf-roost`; the user asked about moths on treetops, Claude recommended
  under the leaves instead, the user: "That sounds great lets add that"):** a crown's lowest leaf with air under it, 3 or
  more blocks over the ground (my pick: a crown, not a bush), is a roost and a rest as bark is (`underLeaf`, the look
  round's `canopy`); the nearer of the two wins, with the same little chance (`roostPerch`, was `barkPerch`), a free tree
  hole still first. It hangs belly up from the leaf's underside in the middle of the cell, its back to the ground, headed
  the way it came in, on `idle_perch` turned there (the same pose as on bark, turned by its surface: the feet and body
  sit against the leaf as they sit against bark); its landing and takeoff roll it about its length (the renderer's
  surface-to-air turn, unchanged). Only a flat underside the cell wide (a whole leaf, an umbrella thorn rim's plate) with
  air under it (no hanging thorns or pods); a moth put down within 0.6 under a leaf hangs from it. Why not the treetops:
  the real moth hides by day (bark, foliage), the top of a crown is open sky to the birds and our eagle, and a player on
  the ground never sees it there; under the leaves a player standing under a tree looks up and sees it. Not changed:
  spawning by day stays on bark; a player walking under it does not set off its warning (it hangs 3 or more blocks up),
  a hit does. Disturbed on bark by day, the same trunk's bark is too near the danger, so it flies up under its own crown
  (the rule as it was: the nearest roost 6 or more from the danger). The mod's leaves are no Minecraft `LeavesBlock`, so
  the heightmap with no leaves stops on them: the look round reads a crown of them on its way down each column (the first
  soak found none at all; BUGS 641 for the rest of the mod). Tests `aMothHangsUnderACrownsLeavesByDay` (the acacia's own
  canopy, thorns hanging under its edge), `aMothTakesTheNearerOfBarkAndLeaves` (oak leaves), `aMothDisturbedOnBarkFliesUpUnderItsCrown`
  (`land`); film `tools/film/moth_leaf_roost_frames.film` written, cameras checked, **not filmed** (the user's rule).
  **Measured (the tree holes soak, 2 worlds, 2 days, `HoleSoak` now counts the day roosts):** of 14 day roosts out of a
  hole, 2 were under leaves: a moth ends its night sipping sap at a trunk, so at dawn the bark is 2 to 7 blocks off and
  the nearest leaf with open air under it 9 to 16 (the leaves nearer the trunk lie over limbs); leaves win when it ends
  the night away from trunks, and whenever it is disturbed on bark. No other count changed (every hole taken, none
  missed, nothing stale). The look round, alone on one server in `theMothsLookRoundFindsItsFoodsCheaply`: 2.1 to 2.3 ms
  where it was 1.5 without the crowns, once in 20 s a moth (4 moths: about 0.14 ms a second more).
