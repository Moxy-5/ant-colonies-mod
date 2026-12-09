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
