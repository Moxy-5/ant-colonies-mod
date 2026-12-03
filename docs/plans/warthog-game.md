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
  (the sow model is 0.905 of the boar's length), piglets 0.38 growing to 0.68, teens 0.68 to grown. Each model is drawn at
  the size divided by its own share of the boar (sow 0.905, piglet 0.615), so the box, the shadow and the drawing agree.
- **Box** 1.3 wide and 1.4 tall at size 1, the models drawn 1.7 times their own size ("The size" below; at their own size
  it was 0.9 by 0.85). A piglet's box is its size of that (0.5 to 0.9).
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

## The size (2026-12-03, `claude/warthog-size`)

The user: "its good but it is really small like there smaller than the otter was that intended?" Not intended: Neon's
models are life size (the boar 1.75 blocks long with its tail, the sow 1.59, the piglet 0.87), while the mod draws its
other land animals 1.7 to 1.9 times life (measured on their geos: the otter 2.73 blocks, the lioness 4.09, the lion 4.64,
the buffalo 3.83). Then: "lets just keep the newborn piglet at its original size and then size up for the rest."

- **All drawn 1.7 times** (`WarthogEntity.MODEL_SCALE`, my pick): the boar about 2.5 blocks long without its tail,
  bigger than the otter, smaller than the lioness. With it the box (1.3 by 1.4), the shadow, the snout's reach for a bite
  and the jaws' for water, the tusks' reach (`goreReach()`, 2.6 at size 1), the piglets' place beside her (2.4 blocks
  out, back to her past 3.5) and the paces (graze 1.2, walk 1.8, trot 3.1, run 6.0 blocks a second: the clips' own
  paces times 1.7, so the legs keep up).
- **The newborn at its model's own size:** the life file's `young_size` 0.38 (was 0.45), so a newborn piglet is drawn at
  0.95 to 1.05 of the piglet model, as Neon's python duet `python_eat_piglet` is baked (`size_b` 1.0); it grows from
  there, to 1.9 times the piglet model by its 4th day, then the sow model as a teen (0.68) and its grown size (1.0).
  The duet fits a newborn only; an older piglet needs the duet drawn bigger (the hunt's step).
- **Measured:** the line-up film (`tools/film/warthog_frames.film`, scene `warthog_sizes`: newborn, teen, sow, boar,
  otter, lioness side by side); the 7 warthog tests at the new size (walking between patches 1.69 blocks a second at its
  fastest, the sow's run peaking at 5.35, piglets 2.33 blocks from her on average, the sizes test checks the newborn's
  drawn size). At 1.7 the lying hind hooves sit 0.48 blocks in the grass (BUGS 552, a line added).
- **A summon's young one:** `{young:1b}` (the kit's own switch). `Life:{Age:0}` alone loads grown (the kit reads an age
  of 0 with no `Grown` mark as an old save made before its kind had young); `Life:{Age:0,Grown:0b,...}` is a newborn.

## Out in the world and muddy (2026-12-03, `claude/warthog-wild`)

The user: "lets continue on adding the warthog to the game 2 things make it so it spawns naturally and gets muddy like the
other animals very important it looks good because they love playing in mud and make it so the egg isnt a missing texture
block".

- **The egg:** its item model file was missing (the purple and black box). Added, with a unit test that every item the
  savanna mod signs up by name has its model (`ItemModelsTest`).
- **Laid with new land** (the plan's way, step 2 without the burrow; `worldgen/WarthogFamilyFeature`, my picks): a site
  is a chunk of savanna land (open savanna or the floodplain, not the river) in a big savanna, about one to every 110
  blocks (`APART`, the land plan's "common"), **with mud in reach**: a river mud site, a pan or a dry wallow within 3
  chunks (about 48 blocks, a family's day out; the plan's first numbers left more than half the families with no wet mud
  ever, and the user's warthogs love the mud), and no pan within 2 chunks (a pan's ring is its buffalo's and lions'). On a
  site: one in 3 a lone grown boar, the others a sow with 2 to 4 piglets of one litter (one age) 1.6 to 3.5 blocks round
  her, all facing about one way, on grass, soil, sand or mud with room for a boar's body (no water, no log, no leaves),
  their home her spot (the burrow comes in step 2). Kept for good (MISC); only new land gets them.
  Measured on the map seeds (`warthogSitesComeAbout110BlocksApartNearMud`): 177 sites on 10,187 chunks of savanna land,
  one family or boar to a square 121 blocks on a side; at the default 12 chunks of simulation about 10 sites (about 30
  warthogs) tick round a player. The test's six laid squares gave 2 lone boars and 4 families.
- **The mud coat drawn in steps** (the shared `MudCoatLayer`, for a model that has step masks; every other animal keeps
  its two see-through masks): the films showed the old coat painting the warthog one flat see-through colour, a recoloured
  warthog rather than a muddy one, grey plastic when dry (and dry is most of the time: about 5 of a coat's 7 minutes).
  Now each of the coat's 7 steps has its own crisp mask (`<model>_mud_1.png` to `_mud_7.png`, made by
  `python tools/mud_masks.py --steps --game warthog warthog_sow warthog_piglet`), drawn whole in the mud's colour: the mud
  comes on patch by patch where a wallowing warthog gets it first (hooves and legs, the belly, the snout and chin it
  pushes into the mud, the flanks it rolls on, last the back and the mane in clumps with skin showing between) and flakes
  off the same way back. Its grey holds the relief: cracked plates of crust with darker cracks, glints, runs down the
  sides; the eyes blink clean (a ring a ninth of the model's height; the old masks' ring, an eye's own size, left a
  piglet's big-eyed head clean), the tusks stay clean. Wading in soupy mud gives it steps 2 to 3 (legs and belly), a
  wallow all 7. Filmed in the game (`tools/film/warthog_mud.film`: the boar clean and at steps 1, 3, 5 and 7, wet and
  drying in each soil's colour, the sow, the piglet, rolling and grazing muddy). Neon's whole-coat swaps stay unused.
- **The mask maker** (`tools/mud_masks.py`): its surface walk is now one function (`_surface`) shared by the old masks
  and the step masks; the old masks come out byte for byte as before (checked on the boar, the piglet and the hippo).
