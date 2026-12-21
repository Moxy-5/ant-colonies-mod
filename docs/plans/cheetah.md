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
  cheetah lies panting beside it 15 seconds, then eats 8 bites; the rest is left for others.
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
- An eating clip: it eats with the `drink` clip's lowered head. Asked of Neon.
- Leaning into its turns (the body plan's `turns.bow`).
- Its own sounds: cat and fox sounds stand in.
