# The cheetah: the gold plains' hunter

Fun first, inspired by the real cheetah; every number is Claude's pick. Model, two coats, 23 clips and the three hunting
duets are Neon's (`docs/handoff/cheetah.md`). Code: `animal/CheetahEntity` (body, spawning, fears), `animal/CheetahHunt`
(the hunt), `animal/CheetahGoals` (the meal and the day); the impala's side in `ImpalaEntity` (`noticeReach`, `fleeReach`,
`caught`, `toCarcass`); the carcass is `RemainsEntity.Kind.IMPALA`. Tests: category `cheetah`.

## Built (2026-12-21)

- **Where.** Alone, only on the gold grass plains (`antcolonies:dry_savanna`), one round a player. One in twenty is a king
  cheetah (the blotched coat).
- **Day.** Hunts 5:00 to 11:00 and 14:30 to 19:00. Midday it lies in shade within 20 blocks, at night it sleeps where it
  is. Else it wanders, sits on high ground looking out, and drinks once a day at water within 16 blocks.
- **The hunt.** It sees impala 48 blocks off, trots up to 32, then creeps low, freezing while its prey stands head up and
  facing it. Prey with its head down it takes from the stalk; else it bursts out from 8 blocks, or when noticed within 22.
  The sprint builds from 4.5 to 8.8 blocks a second over 2 seconds and lasts 13.5; an impala gallops at 7.8 and twists
  away. Measured on open flat ground: 52 of 98 hunts ended in a kill (with the first numbers, 3 and 12, 27 of 118). Spent, it brakes, lies panting 30 seconds, and tries again after 3 to 4 minutes.
- **The catch.** One of Neon's three duets by the gait it is in (sprint, canter, stalk), set on the impala where it runs.
  A duet needs flat open ground 9 to 12 blocks across; on rougher ground it leaps (`pounce`) and the impala falls; never through a fence or a wall.
- **The meal.** The impala's body stays as a carcass (16 bites; it rots in a day, its bones crumble in another). The
  cheetah lies panting beside it 15 seconds, then lies down at the rump and eats 8 bites, 40 to 50 seconds; the rest is left for others.
- **Fears.** Grown lions within 16 blocks, a grown hyena within 6 (it leaves its carcass to one), a player walking within 7 (crouching 3; one who keeps still is minded no more),
  and whoever hurts it. It runs, never fights, and may come back to its meal.
- **The impala's side.** It notices a cheetah in the open at 32 blocks and runs at 14; one creeping up, at 14 and 5 (2 with
  its own head down); one chasing, at 24. The whole herd explodes as for a lion.

## Why the herds hold their numbers

A herd is laid with 1 ram, 4 to 7 ewes and some fawns, never respawns, and each ewe bears one fawn in 10 days at most: a
herd of 4 ewes about 0.4 fawns a day, up to 11 impala. Against that:

- one cheetah round a player, full for three days after a kill: at most 0.33 impala a day, and only if every hunt works;
- a new one the world sends has already "eaten" (its first hunt comes after 1 to 3 days), so leaving and coming back
  brings no extra kills;
- it takes only grown impala, never a herd's only ram, and **no herd with fewer than 6 grown ones**. This is the real
  safety: whatever else happens, hunting stops well before a herd can no longer breed itself back.

One from a spawn egg or `/summon` is hungry at once, and until its first kill it minds neither the hour nor the herd's
size: for whoever wants to see a hunt.

## Not built (not for now)

- Cubs (Neon has no cub model), pairs and brothers, breeding.
- Other prey (gemsbok calves, hares, warthog piglets).
- Leaning into its turns (the body plan's `turns.bow`).
- Its own sounds: cat and fox sounds stand in.

## The meal's clips (2026-12-22; in the game: `CheetahGoals.FeedGoal`)

`eat_down` (3 s), `eat` (a loop of 24 s), `eat_up` (2.6 s), made by `tools/cheetah_meal.py`, against the impala's body.

**Three versions were drawn; the meal is joined from them.** "Weight" is the ground of it: the paws keep their marks, one
elbow carries, the long look is a push-up on one arm, its strength runs out with its cheek on the meat. From "meat" come the
mouthfuls that each go differently: teeth that slip, a haul that gives way all at once, a piece too big for its mouth,
tossed and gulped. From "nerves" comes how a fright runs through it (ear, jaw, body, eyes, and the head last), the sound it
decides to risk, and the paw that stays on the haunch while it looks. "Weight" won as the ground because it was the only one
in which you could see from a plain black shape what holds the animal up.

**The loop, second by second.** 0 shears with its right cheek; 3.0 the teeth slip; 3.9 to 5.6 it hauls; 5.6 the piece gives
way; 7.7 a sound; 8.4 looks over its left shoulder, mouth full; 10.1 tosses it down; 12 the left cheek, two pulls, a slip, a
new grip; 16.4 it rests on the meat; 17.3 up, a paw on the haunch; 19.9 looks left; 22 down again.

**How the game plays it.**
- *Where it lies.* Behind the rump, a little to the side of the back: from the body's middle 1.24 blocks backward and 0.67
  to the body's own left, its heading 22 degrees to the right of the body's.
  Both numbers grow with the body's size (a fawn's counts as 0.8). With no level, open, free ground there it takes the next place
  round the body, every 30 degrees, those at its back first; with none level, one with ground under its middle.
- *Bites.* A mouthful comes off at 1.55, 2.85, 5.55, 12.9 and 14.5 seconds of the loop (`BITES`); times the cheetah's own loop pace
  (`loopRate`). On a whole body nothing comes off before 5.55: the haunch goes then, under its head, as it gives way. Full, it
  chews on to 11.42 or the loop's end, where its head is as `eat_up` begins.
- *Down and up.* The body plan has a posture "eating" (`eat_down`, `eat`, `eat_up`), so a change to or from it walks through them.
  Frightened, it goes from any moment straight into the gallop, and comes back to the bites left. Saved in the middle, it loads
  standing at the body and lies down to it again.
- *Would add much:* a strip of meat in its jaws from 5.55 to 11.2 seconds. The model has none, and a clip cannot make one.

## The panting (2026-12-22; in the game: `CheetahGoals.DayGoal.pant`)

`pant` (15 s, lying, from `rest` and back to it) and `pant_stand` (9.5 s, from `sprint_brake` to `idle`), made by
`tools/cheetah_pant.py`. The user saw both on film and liked them; the one fault named, a spinning hind leg, is fixed.
Change the story only for a reason.

**Three versions were drawn, and all three are in it.** "Collapse" is the ground: it falls apart in pieces, front first, ends
with its chin on its own wrist, and wins itself back in pieces. "Bellows" gave the breath: every breath is written singly and
runs from the ribs to the loin and the tongue's tip. "Watcher" gave the turning point: it hears a sound, holds its breath to
listen, and cannot. `pant_stand` keeps a different middle, the foreleg that gives way, so the two never tell one story twice.

**`pant`, second by second.** 0.1 the chest goes; 0.6 the hind feet slip out, the right hip drops; 1.2 to 2.7 the head sinks,
caught twice; 2.7 chin on the wrist, only the breath moves; 4.4 a swallow; 6.3 a sound, ears first; 6.5 to 8.3 the held breath,
the belly kicking under it; 8.3 the mouth bursts open, two huge breaths; 11.3 the front is won back in two pushes; 13.3 the
hind feet come under it one after the other.
**`pant_stand`.** 0 to 0.8 it stops, the head goes on; hangs, now on one hind leg, now on the other; 3.5 the left foreleg gives
way; 4.1 to 5 it pushes up, slips back, pushes; 6.6 a swallow; 7.1 to 8.9 the paws come home; one long breath.

**How the game plays it.**
- After a kill it lies 15 s (`PANT_TICKS` 300): `rest_down`, then `pant` once, exactly that long, then the meal.
- After a failed sprint 30 s (`SPENT_TICKS` 600): `pant` once, then `rest` for the other half.
- `pant_stand` once where the ground is not level and open enough to lie on, after a kill or a failed sprint; then it is rested.
- A fright drops it (up by `rest_up`); saved in the middle, it pants from the start.
- Both play once, never as loops: the breath slows from about 2.8 to 1.2 a second, and a loop would start it over.
- The lying posture in the body plan already holds `pant`, so any change to or from it is walked through.

## The lookout (2026-12-22; in the game: `CheetahGoals.DayGoal`)

`lookout` (25 s, once in each stay, from the first pose of `sit` and back to it), made by `tools/cheetah_lookout.py`. The game
sends the cheetah up the highest ground near it and sits it there (`CheetahGoals`, step `LOOKOUT`, 30 to 45 s).

**Three versions were drawn, and all three are in it.** "Life" is the ground: a war between comfort and attention, the same
sound twice, and a paw forgotten in the air. "Eyes" gave the stare: we never see the prey, only the head that follows it as it
walks, grazes and walks off. "Tall" gave the rule of the body: the head is nailed to the horizon, and the body climbs under it.

**Two ideas were thrown out on the way, both after two tries.** Dozing in the low `sit` pose never read as dozing: the rump
hangs in the air there and the outline is a squat. It now sits down properly first and slumps. And an ending with a second
doze, a second look and a fast way down read as the clip run backwards. Now there is one letting go, into the slump it came from.

**Second by second.** 0.3 to 2 it brings its hind feet under it, one and then the other, and sits down on them; 2 to 2.7 one
honest look over the plain; 3 to 5.2 the head sinks, is caught, sinks, and takes the chest with it; 4.6 the left ear alone turns
to a sound; 5.3 the wind brings something: ears, head, then the chest, nose up, two sniffs; 6.9 to 8.9 the forepaws come in and
the back climbs, a push after each; 9.4 a long stare, a fly at its ear; 11.7 the same sound: ear, eyes, head, then the shoulders;
13.9 turning home its eyes meet something and the head stops dead; 14.5 it leans over the left foreleg and the right paw comes
up by itself; 15 to 17.9 the paw is forgotten, sinks, is caught; 17.6 the prey is gone; 18.4 to 20.2 the breath falls out and
the body after it, in two drops; 20.8 only the eyes go back once; 21.9 an ear, the lids, the head, a look; 22.6 to 24.6 up into
the easy half sit; one ear comes home last.

**How the game plays it.**
- Once in a stay on the lookout, as its first round of `sit` ends, if 25 s of the stay are left; then `sit` again. (The stays
  were 15 to 35 s; they are 30 to 45 now, so each has room for it.)
- While it plays, its head is not turned by `attention` (`CheetahModel`): it looks by itself.
- Anything that ends the sit may break it off anywhere: the body plan's sitting posture holds it, and the changes are checked.
- **Still weak:** the `sit` clip itself, which it must start and end in. Its rump hangs above bunched hind feet, and as a black
  shape it reads as a squat. A `sit` made from the lookout's own sat-down pose would be better, but it is an older clip in use.
