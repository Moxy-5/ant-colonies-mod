# The warthog in the game (planned 2026-12-03)

The user, 2026-12-03: "lets add the warthog to the game the python is getting changed right now from fable so lets not do
the hunting behaviour just yet and I still need to put over the python eating the little warthog first." So: the warthog
itself, its day and its burrow; **no hunting of it yet** (not the python's, not the eagle's, not the lions'), and Neon's
python duet `python_eat_piglet` (`duets/african_rock_python.json`, the python's new clips) stays on `neon/studio` for the
user to bring over. Animals are fun first: every number here is my pick, inspired by the real common warthog
(*Phacochoerus africanus*), no source checking. The user's picks (2026-12-02, `docs/LIVING-THINGS.md`): families of a sow
and her piglets (4 to 6), the males alone, sleeping in old burrows backed in tusks out, kneeling to graze, running tail up,
drinking and wallowing each day.

Neon's work (`neon/studio`, card `docs/handoff/warthog.md`): three models on one 38-bone rig (boar 1.48 blocks long, sow
1.34, piglet 0.91), 27 clips shared by all three, two body plans, four block moves. Taken from `neon/studio` file by file
(not a merge: the branch also holds the python's new clips, which wait for the user).

## What a player sees (my picks)

- **Families and loners:** a sow with 3 to 5 piglets, or a lone boar, each with a burrow of its own (step 2). The piglets
  keep within a few blocks of their mother, trot to catch up, and do what she does: graze beside her, wallow beside her,
  lie down beside her.
- **By day it is out (7:00 to 17:30):** it grazes on its front knees (`kneel_down`, `kneel_graze`, `kneel_up`; the piglets
  standing, `graze_stand`) for 10 to 30 seconds, walks on (`walk`, about 1.1 blocks a second) 3 to 6 blocks to the next
  patch, sniffs and grunts as it gets there (`sniff_grunt`, the real warthog rooting for the next bite). It ranges up to 40
  blocks from its burrow.
- **Its little things, each for a reason** (the user's rule, no dice): `ear_flick` when a fly cloud is within 4 blocks or
  rain starts on it; `sniff_grunt` reaching a new patch or meeting its family again.
- **Midday (11:00 to 14:00), the wallow:** it goes to wet mud (sticky or soupy savanna mud: a pan's wallow, river mud, a
  dry wallow after rain) within 40 blocks, wallows (`wallow_down`, `wallow_roll` for 6 to 12 seconds, `wallow_up` with its
  shake) and comes out coated in that soil's colour (the shared mud coat, dried and flaked off over minutes). No wet mud
  near: it lies down in shade (`rest_down`, `rest`, `rest_up`) under a tree within 24 blocks, else where it is.
- **Drinking:** once a day, when water is within 40 blocks (`drink` at the edge, ears back on watch).
- **Danger:** a player (standing up within 12, crouching within 6), a lion within 24, a crocodile or monitor within 8, a
  python within 6. Noticed, it stops with its tail up and mane raised (`mood_alert`) facing it, the piglets gathering at
  their mother. Coming on (a player within 7, sprinting within 12; a lion within 16): the whole family runs, tails straight
  up (`trot`, then `run_flee` at about 5.5 blocks a second, a sprinting player's pace), to the burrow if it is within 40
  blocks (step 2), else 24 blocks away; then it stops and looks back.
- **Its tusks:** a grown warthog hit by a player, or a sow whose piglet is hit, turns on the player if they are within 4
  blocks: paws and charges (`threat_charge`), hooks with its tusks (`tusk_gore`, 4 damage at the clip's tick 8), then
  runs. Piglets never fight.
- **At dusk, the burrow (step 2):** from 17:30 the family walks home; the piglets go in head first one after another, the
  sow last, turning at the mouth and backing in so her tusks face out. At 7:00 the sow's head comes out first, she looks
  round, comes out, and the piglets follow. Inside they are kept by the burrow (as bees in a hive), so nothing of them can
  get stuck underground.
- **Its death:** the `death` clip (lying down: `death_down`), then raw porkchop and a little leather.
- **Its life:** the animal life kit, two sexes; piglets (the piglet model) grow to the sow's model at teen and to the
  boar's or the sow's when grown, 4 days each. No breeding yet (step 3).

## The Minecraft side

- **One class, one entity type** `antcolonies:warthog` (`animal/WarthogEntity`, its day in `animal/WarthogGoals`), its
  look by its age and sex: young the piglet model, teen the sow model, grown the boar's or the sow's.
- **Sizes on one base, the boar** (the life file's sizes are shares of a boar): males 0.95 to 1.05, females 0.86 to 0.94
  (the sow model is 0.905 of the boar's length), piglets 0.45 growing to 0.68, teens 0.68 to grown. Each model is drawn at
  the size divided by its own share of the boar (sow 0.905, piglet 0.615), so the box, the shadow and the drawing agree.
- **Box** 0.9 wide and 0.85 tall at size 1 (fits a one-block gap; the boar's model is 1.48 long, 0.68 wide). A piglet's
  box is its size of that (0.4 to 0.6).
- **Its gaits** from its body plan (`walk`, `trot`, `run_flee`), each played at the speed its stride needs. The clips are
  shared, but the models' legs are not: measured on the geos, the sow's legs are 0.906 of the boar's and the piglet's
  0.523 (Neon's piglet plan copies the boar's walking speeds), so a model's stride is the boar's times that share and its
  clips play that much faster.
- **The mud coat:** the shared one (`MudCoat`, masks by `tools/mud_masks.py`, tinted by the soil it wallowed in), as every
  other animal; Neon's whole-coat swap textures (`warthog*_mud.png`) are left on `neon/studio` (one rule for every muddy
  animal; theirs had one fixed colour). In `#antcolonies:mud_adapted`: a warthog walks through mud unslowed.
- **Steps up a block on Minecraft's own step** for now, as the buffalo and lions (Neon's four block moves wait for step 3).
- **Its turn** held to 30 degrees a tick (`HeavyTurn`; a 1.5-block body never swings round in one tick).
- **Laid with the land, never from the spawner** (step 2; the land plan's big-animal way, `docs/plans/land-animal-homes.md`):
  `MobCategory.MISC`, kept for good.

## The game balancer's check

- **Reach against the places it uses:** pans about every 192 blocks (each with a soupy wallow), river mud about every 60
  blocks along rivers, dry wallows about every 155 on open savanna (wet only after rain). A family ranging 40 blocks round
  its burrow has wet mud in reach only near a pan or a river: a little under half of new burrows by area (step 2's test
  counts it). Those without lie in shade at midday instead, so nothing waits on mud it cannot reach.
- **Burrows** about one to every 100 by 100 blocks of open savanna (step 2; the land plan's "common" step), at least 40
  from a pan's middle so a pan holds its buffalo and the warthogs walk in to drink. Families do not meet the buffalo or
  lions in a fight: no hunting yet.
- **The server:** 4 to 6 warthogs a family, about 4 families round a player at the default 12 chunks: about 20 animals,
  each a plain mob (one box, no hit beads); a game test measures them.

## Steps

1. **The warthog itself** (this step): `WarthogEntity`, `WarthogGoals` (its day out: grazing, the little things, the wallow or
   shade at midday, drinking, the watch, the flight, the tusks, the piglets with their mother), `client/WarthogModel` (its
   eyes and head toward what it watches), `client/WarthogRenderer` (the model by age and sex, the mud coat), registration,
   the spawn egg, the life file, the loot table, the mud masks; game tests (`land`): its paces, grazing on its knees, the
   piglets keeping to their mother, the flight tail up, the wallow and its coat, drinking; frame films in the game.
2. **Burrows and families laid with the land:** the burrow block and what it keeps (`block/WarthogBurrowBlock`, its block
   entity holding the family by night as a beehive holds bees), the going in (piglets first, the sow backing in on her walk
   played backwards, her hooves planted) and the coming out, home at dusk, out at 7:00, the flight to the burrow; new land's
   burrow sites with a family or a boar each; `/antcolonies` to lay one; game tests and films.
3. **Later (not planned yet):** breeding (piglets born in the burrow), Neon's block moves, rubbing on termite mounds and trees
   after a wallow, a boar visiting the sows; then, with the user: the python's ambush on a piglet (`python_eat_piglet`), the
   eagle's on a piglet, the lions' on grown ones.

## Step 1, as built (2026-12-03, `claude/warthog-game`)

- As planned above, with these changes: grazing goes by reasons, no dice (a bite every 5 s till the patch is eaten: tall
  grass or a big fern 4 bites, short grass or a fern 3, bare ground 2; then it walks on; a sow whose piglet is more than 6
  blocks behind stands and waits for it, up to 10 s). A piglet wallows in wet mud by its own spot at her side, clear of her
  body (it first looked from her own block and kept walking into her). The family runs when the danger is within reach
  of any of them (the nearest one's alarm sets them all off).
- A grown warthog turns its tusks only on a player in survival (as every animal here: creative players are ignored); hit
  by a creative player it runs.
- Measured in the tests: walking between patches 1.07 b/s at its fastest over a second; the sow's run peaked at 4.75 b/s
  (her size, 0.9, and her turns; the plan's 5.5 is a boar's); piglets 2.1 blocks from her on average.
- Offline check passed; BUGS 552: `rest_up` starts with the hind hooves 5.5 px in the ground (Neon's clip, asked; in the
  game it reads as legs folded under, graded C). Filmed in the game (`tools/film/warthog_frames.film`); BUGS 553: running
  up a step, its head goes into the step for 2 ticks (the block moves of step 3 fix it).
