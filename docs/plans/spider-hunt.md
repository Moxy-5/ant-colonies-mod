# The king baboon spider's hunt: its burrow mouth, the cricket catch and the shield bug spat out (planned 2026-12-03)

The user, 2026-12-03: "I need to make a hunting and catching duet animation for the tarantula and the new insects and I
need it to look as good as possible ... I dont know what insects out of 3 it hunts or all 3 of them but lets just plan
it out". This is the tarantula plan's step 2 (`docs/plans/tarantula-and-prey-game.md`), planned in full. Animals are fun
first: every number is my pick, inspired by the real animals. Neon is out of usage, so Claude makes the clips, with the
tools the eagle's swoop was made with (`tools/eagle_hare_duet.py` is the pattern: one script makes both partners' clips,
the hunter's grip solved onto the prey's posed body every frame).

**This plan is also the first try of the animation steps talked over the same day** (each animation made from a real
reference, key poses first, timing against the reference, the offline checks, every join, the game filmed at real speed
and frozen, the game beside the reference). After this hunt, the steps are trimmed to what helped and made a hard rule.

## Which insects it hunts (my picks)

- **The armored ground cricket: its everyday prey, the full catch.** Both are out at night, both on the ground, and a
  cricket walks plant to plant and onto anything dead. Built first and best: it is the one the player sees.
- **The Picasso shield bug: caught and spat out.** A day insect, met only at dusk as it walks to its night plant (the
  spider now comes up at 18:00, not 19:00: real tarantulas come up as the light goes). The stink makes the spider drop it,
  wipe its fangs on the ground and leave shield bugs alone till the next night (it learns, one night long). A real thing
  (many hunters reject stink bugs) and a funny little story in the grass.
- **The sun beetle: not the spider's prey.** It flies by day and sleeps under a plant at night; the spider hunts at night
  from its burrow. They would almost never meet, and making them meet needs a day strike from the burrow only for it
  (more rules for something rarely seen). Its hunters come later (a mantis or a chameleon, on the master list).

## The real hunt (watched 2026-12-03)

Reference: "King baboon feeding video" (YouTube `TS42N5aGjeI`, a pet king baboon at its burrow on a soil mound, two house
crickets), stepped frame by frame in the browser (frames read by time; the strike at 59.5 to 59.8 s). One pet video with
house crickets, so more are looked for in part B (a wild strike at a burrow, the carry down, a spider dropping a stink
bug).

- **It waits for touch.** The cricket walked about the spider's front for ten seconds, right up under its front legs,
  before it struck: no chase, no stalk. The front legs rest spread on the ground, the spider dead still.
- **The strike is very fast: under a quarter of a second (4 game ticks).** One frame the cricket is under its front
  legs, the next it is gone under the spider: the front legs and palps sweep in and clamp, the front of the body drops
  onto it, and the whole spider turns about 25 degrees toward it as it strikes. Barely any wind-up.
- **Then stillness.** Seconds of nothing: the spider sits over its prey, front legs drawn in round it, the prey hidden
  under its head. Only later does it move off with it.
- What the game needs from this: the tell is tiny (2 ticks at most), the strike 4 ticks, the hold long and still, and the
  prey half hidden between the fangs and front legs (never inside the spider's body).

## What a player sees

**Dusk, the burrow.** At 18:00 the spider climbs up its shaft and settles at the mouth, its rear over the hole, facing
out, front legs spread on the silk collar round it (`burrow_crouch`). By day it is down in its chamber. Its leftovers from
last night's meal lie a block from the mouth: a small chewed ball (real tarantulas throw out the ball of what they cannot
eat).

**The watch.** Anything small walking within 2 blocks of the mouth is felt through the silk and the ground: the spider
turns to face it in quick jerky pivots (`sense_turn_left`, `sense_turn_right`, about 30 degrees each, as real spiders turn
toward a vibration). It may creep a little toward it (`creep`, slow, front legs feeling ahead), never more than a block
from its mouth. A still spider is not seen by the insects: their alarm counts it only when it moves (real insects feel
movement, not a motionless spider).

**The catch (the duet `spider_take_cricket`, about 3.5 s):**
- 0.00: the cricket walks into reach in front of it (its own walk: the seam).
- 0.00 to 0.10: the tell: the front legs lift a hair, the body sinks 1 px.
- 0.10 to 0.30: the strike: front legs and palps sweep in and clamp, the front of the body drops onto the cricket, fangs
  out and down into its back; the spider swings toward it as it strikes. The cricket is yanked under its head.
- 0.30 to 0.50: the cricket's long hind legs kick hard; the spider's front legs wrap tighter.
- 0.50 (beat `squirt`): yellow blood from the cricket's sides (its real defence, the step 1 particle); the spider's palps
  flinch, it holds on.
- 0.50 to 3.00: the kicks come slower and weaker (the venom), the spider still but for its breathing and palps working.
- 3.00 to 3.50: the cricket goes limp; the spider lifts its front a little, the prey hanging in its fangs. Ends in
  `carry_hold` (spider) and the cricket's death pose.

**Home.** It turns round with the cricket in its fangs (`carry_turn`), steps to the hole and goes down head first
(`carry_down`, its crawl down a block's face carrying). It eats in the chamber, out of sight, and stays down the rest of
the night (fed: one catch a night at most). At the next dusk it pushes the chewed ball out of the mouth before it settles
(`push_out`): a new remains kind, the bolus, a few bites, rotting in a day as all remains do. Armored crickets already go
to remains within 8 blocks, so the ball draws the next night's cricket to the mouth: a loop of the real kind, built from
what is already there.

**The shield bug (the duet `spider_spit_bug`, about 3 s):** the same tell and strike; at 0.40 (beat `stink`) the bug's
stink puff; the spider jerks its head up and drops it, backs off a step, and wipes its fangs and palps on the ground
(`wipe_fangs`). The bug lands on its back, rights itself and scuttles off (`walk_fast`, then its stink hunker as usual).
That spider strikes at no shield bug till the next dusk.

## The Minecraft side

- **The burrow, only what the hunt needs (my picks):** a 1 by 1 shaft 2 blocks deep and a 1-block chamber off its foot
  (the spider's box, 0.65 by 0.35, fits); a silk collar drawn on the ground round the mouth (a thin silk layer, its own
  block on the 8 blocks round the hole). The spider sits at the mouth with its box over the hole's edge, so it stands on
  the ground beside it. Digging it (`dig_bulldoze`) and laying burrows with new land come later (part F and the tarantula
  plan's step 3); for testing a command lays one.
- **A new kind of duet start, the hunter waits (the framework, species-neutral):** today a duet is played face to face
  (both walk up) or as an ambush (played where the unaware partner stands, the other walks to its spot). Here the hunter
  stays put and the prey walks in from anywhere in front: the stage is the spider's spot and heading, and the prey is
  pulled onto its first held spot over the strike's ticks (the table's `grab_b`: ticks). A real grab yanks the prey round,
  so a jerk in those 4 ticks reads as the strike itself. Later hunters use it too (a chameleon's tongue, a mantis, a frog).
- **Sizes:** a duet fits two animals whose sizes are within 12% of the proportion it was made for. Adult spiders are 0.75
  to 1.1 and insects 0.9 to 1.1, so each duet is baked at three proportions (spider to prey 0.75, 0.95, 1.18; my pick) and
  the game plays the nearest. Spiderlings take no cricket (too big for them, as for real spiderlings).
- **Carrying:** the cricket stays a real entity, drawn in the spider's fangs in its death pose (as the eagle draws its
  hare, `MartialEagleRenderer`), and is gone once the spider is down in its chamber.
- **Flat ground:** the duet's arena check stands: no flat ground in front of the mouth and it does not strike (burrows are
  dug on flat ground anyway).
- **Interruptions:** the spider hurt or a player within its display reach during the catch: the duet is cut, it drops the
  prey (alive if the kicks were not over yet, then it runs) and goes to its threat display as today.

## The new clips (made by Claude with the tools)

- Spider: `sense_turn_left`, `sense_turn_right`, `creep`, `duet_take` (A of the catch), `carry_hold`, `carry_turn`,
  `carry_walk`, `carry_down`, `push_out`, `duet_spit` (A of the spit), `wipe_fangs`.
- Cricket: `duet_taken` (B of the catch).
- Shield bug: `duet_spat` (B), `right_itself`.
- Remains: the bolus model (`tools/remains_models.py`), three stages as the others.

## Parts

Each animation part goes through the steps: **reference** (frames read and written down, timings in ticks), **key poses**
(a strip of the main poses beside the reference frames), **timing** (against the reference), **offline checks**
(`clip_check.py --duet`, `--switches`, `--pair`), **every join** (each clip it comes from and goes to), **the game**
(frozen three-side films and one at real speed, read as strips), **beside the reference**. The user sees the key poses
of the catch (a looks call) and the finished films.

- **A. The burrow mouth and the watch:** the shaft, chamber and silk collar (and the command that lays one); the spider up
  at 18:00 and down by day; the sense reach, the turn and creep clips; a still spider not seen by insects. Tests (`land`).
- **B. The cricket catch, offline:** more references; key poses to the user; both clips with the grip solved onto the
  cricket; the duet table with `grab_b` and the three size bakes (`tools/duets.py`); the offline checks.
- **C. The catch in the game:** `grab_b` in `Duets`, the spider's mind playing it, the carry, the way down, eating out of
  sight, the bolus; films (`tools/film/spider_hunt_frames.film`, a cricket walked along a set path into reach); tests: a
  cricket walked into reach is taken and carried down, a fed spider stays down, the cut drops a live cricket, the bolus
  draws a cricket.
- **D. The shield bug spat out:** its references, clips, duet, the one-night memory, films and tests.
- **E. The check:** `verify_animal.py` on the four, the films beside the references, a soak of a few nights with spiders
  and crickets; the animation steps trimmed and written as a hard rule.
- **F. Later:** digging the burrow (`dig_bulldoze`), burrows with new land and the insects spawning by themselves (the
  tarantula plan's step 3).

## The game balancer's check

- **Reaches:** the watch 2 blocks (about 3 legspans), the creep 1 block from the mouth, the strike about half a block from
  the middle (the front legs' reach). The cricket's own alarm reach is 2 blocks, the same as the watch: that is why the
  still spider must not count, or every cricket would hunker and flee before it came near.
- **Food:** one catch a night at most. With the bolus drawing crickets from 8 blocks, a spider with crickets near eats most
  nights; the insects' numbers (step 3) must carry that without emptying the grass round a burrow: the soak in part E
  measures it.
- **The server:** a spider at its mouth looks for prey every 4 ticks (as its watch today); the duet costs what the eagle's
  does; nothing new runs by day (it is down in its chamber).
