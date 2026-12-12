# The honey badger in the game (planned and step 1 built 2026-12-12, `claude/honey-badger-game`)

The user, 2026-12-12: "yea lets just start putting the honey badger into the actual game". Neon's model, two coats and 23
clips (`docs/handoff/honey_badger.md`, approved by the user on 2026-12-10). Animals are fun first (the `CLAUDE.md` rule):
inspired by the real honey badger or ratel (*Mellivora capensis*); every number here is my pick, no source checking. This is
step 5 of `docs/plans/honey-badger-hive-raid.md`: his own life first, so the raid in the tree has a badger to play on.

## The steps

1. **His life on the ground (below): built 2026-12-12.**
2. **His soft back drawn in the game: built 2026-12-12** (`docs/plans/soft-spine.md`, "Step 5, as built": the framework's
   `client/SoftMesh`, the body plan's `soft`): his curl asleep and the climb bend his spine past where his boxes open a notch.
3. The climb on real trees in the game (the raid plan's way up, `tools/badger_lay.py`'s rule copied into Java): **planned
   2026-12-12, `docs/plans/honey-badger-climb-game.md`** (steps A to D; by command only till the raid is in). **Step A, the
   rule in the game's code, built 2026-12-12;** next B, he climbs by command.
4. The raid at the comb, with the bees' answer (the raid plan; its moves are being made offline in their own session).
5. Later, each its own step: his own burrow; snakes and the spider's burrow dug out; young ones.

## Step 1, what a player sees (my picks)

- **Neon's own size**, 1.75 blocks long, both sexes the same (the climb's clips are made for exactly that size); three in
  four in the silver coat, one in four smoky. Grown ones only.
- **His day, by the shared day clock** (`Colony.dayTimeAt`): out from 16:00, through the night, to 10:00. Through the heat
  (10:00 to 16:00) he walks to shade within 24 blocks (else cover within 16, else where he is), scrapes himself a bed
  (`dig_burrow_rhythm`, about 5 s, dirt flying) and sleeps curled up (`rest_down`, `rest`, up again by `rest_up`). Woken,
  he lies down again in the same bed without digging.
- **A drink once a day** after waking, at water within 24 blocks (`drink`).
- **Digging for grubs, by nose.** Hungry, he walks a short way, puts his nose to the ground and sniffs (`sniff_ground`, 2.5 s);
  what he smells is really there: grubs lie under certain open grass blocks (about one in 60, others each day, worked out from
  the place and the day, nothing stored). He walks to the nearest within 9 blocks, digs it out (`dig_burrow`, 4.5 s, dirt
  thrown out behind him), eats (`eat_honey`, his chewing clip), and the grass there is bare dirt till the grass round it
  grows back over. With `mobGriefing` off the ground stays as it was.
- **Insects:** hungry, he trots after a cricket, shield bug, beetle or locust on the ground he meets, snaps it up (`bite_lunge`,
  on the clip's hit tick 7) and eats it; a rhinoceros beetle dug in beside its log he digs out first. One in the air, up in a
  bush, held by a spider or named he leaves.
- **Full** (30 s after a meal) he only trots on, his tail up, in long legs of 16 to 24 blocks within 56 of where he came.
- **Honey:** honeycomb or a honey bottle thrown on the ground within 12 blocks he trots to and eats (`eat_honey`, one every 2 s,
  6 at most, then he has had enough for 2 minutes; each heals him a heart; the glass bottle is left). Asleep he smells it
  from 6 and gets up for it. Fed, he lets players near him for a minute.
- **Fearless:** he runs from nothing. A player within 7 blocks (3.5 crouching) or a big animal on the move within 3.5 makes him
  stop and look, head and tail up (`mood_alert`), for 3 s; then he minds his own business, and his own ways go round a player
  standing there (added after the tests: he walked up to one and snarled at them for being in his way). A player within 3 (1.5 crouching)
  is snarled at (`snarl_threat`) and, staying, snapped at after 2.5 s, again every 1.5 s. A big animal that close is snarled
  at 3 s.
- **Hit, he charges:** whoever hurt him (any animal, or a survival player) he runs down at 3.6 blocks a second (a walking
  player gets away) and bites (a heart and a half) till they are 16 off or 10 s have passed; a foe in the water he snarls at
  from the bank. Then he shakes himself (`shake_off`). 24 health, 6 armour, half the knockback, and poison does nothing to him.
- **`shake_off`** also when he comes out of water and after a hurt that is nobody's (a cactus, a fall).
- **Up and down a block** on Neon's moves (`MoveRider`: `up`, `down` at a walk, `up_fast`, `down_fast` at a trot; charging,
  Minecraft's own step).
- **Where he looks:** standing or lying, his neck and head turn to what catches his eye.
- **His death:** `death`, or `death_down` where he lay; a leather now and then when a player killed him.

## The Minecraft side

- `animal/HoneyBadgerEntity` (doings and clips, his bite, his temper's memory), `animal/HoneyBadgerGoals` (his day), `client/HoneyBadgerModel`,
  `client/HoneyBadgerRenderer`. Box 0.75 by 0.65 (Neon's card), so insects do not flee him (`PreyInsect.minds` heeds 0.8 and
  wider): he is low in the grass and they notice too late.
- **No dice for clips** (the user's rule): sniffing is how he looks for food, digging is at grubs he smelled or his bed, chewing
  after a catch or at honey, shaking when wet or after a fight. Only where he trots next is drawn at random.
- **Spawning by itself** (the spawning check list): his own group `ANTCOLONIES_HONEY_BADGER`, cap 1 round a player, alone, in
  `#minecraft:is_savanna` through the quiet-savanna gate; on grass, coarse dirt or dirt at the ground's top; kept within 96
  blocks, gone past 128. So about one badger roams round a player in big savannas.
- **How he meets what is there:** lions, crocodiles and the python do not hunt him and he never attacks them first; a cricket or
  beetle he eats leaves its place to the insects' own spawning; bees sting only players, so till step 4 he walks past hives.

## Step 1, checked

- Game tests `HoneyBadgerTests` (category `land`, 10): his spawning by the world's own checks; the scraped bed and the
  sleep in the shade; a grub sniffed out, dug up 0.8 blocks ahead of his middle and eaten; a cricket caught; thrown
  honeycomb eaten and no snarl at who fed him; the drink from the bank; the look, the snarl (2.5 s) and the snap; the charge at who
  hit him (3.5 blocks a second measured), poison refused, the shake after; a block up and down at a walk and at a trot.
- `stressHoneyBadgerDay` (by name only): one whole game day on 128 blocks of grass with plateaus, a pool and canopies. He slept 5 of the
  heat's 6 hours, drank, dug 16 places, went 917 blocks, at most 71 from home, 29 block moves, never in a block, never stood
  idle over 2 s. (A test's arena has an unseen wall 64 blocks wide and its own loaded chunks and clock: the soak takes down
  the wall and covers its whole field, or he is held at its edge.)
- Offline: `clip_check.py honey_badger "*" --switches` 0 flagged, `body_plan.py check` OK.
- **Not seen yet:** the game's pictures. `tools/film/honey_badger_frames.film` (every ground clip from three sides, then the step at a
  walk and a trot) waits for the user's go.
