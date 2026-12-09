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
