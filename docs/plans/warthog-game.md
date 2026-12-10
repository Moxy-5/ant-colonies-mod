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
  round, comes out, and the piglets follow. Inside they sleep in a real chamber, each at its own place (step 2 has the
  burrow as approved; the hive-style keeping first planned here is dropped).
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
2. **Burrows** (the families with new land are built, "Out in the world and muddy" below): designed in full in "Step 2,
   the burrows (designed 2026-12-03)" at the end, built in its parts A to D.
3. **Births** (the user, 2026-12-10: "build the warthogs birth then we will do the hunt"): designed in "Step 3, births"
   at the end. **Later (not planned yet):** Neon's block moves, rubbing on termite mounds and trees after a wallow; then, with the user: the python's ambush on a piglet (`python_eat_piglet`; taken and planned 2026-12-10, `docs/plans/python-hunt.md`), the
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

## Step 2, the burrows (designed 2026-12-03, nothing built yet)

The user, 2026-12-03: "It looks great lets design the warthog burrows". Fun first, inspired by real warthogs (no source
checking): they seldom dig their own, they move into old aardvark holes and keep them clean; piglets go in head first,
the grown ones back in last so their tusks face out; they spend the night inside and come out after sunrise, the sow's
head first, then out at a run; chased, the family races to the hole, the piglets dive in and the sow spins round at the
mouth and reverses in. Every number below is my pick.

**The look, as approved in the preview (2026-12-03):** `references/warthog_burrow_preview.html`, the artifact "The
warthog burrow". Its fix cards say what plain Minecraft would do at each spot and what we do instead; every fix is in the
parts below. The user: "It looks great", then two changes, both in: the dug earth keeps its fresh look while it sinks
away, and the trench, mouth and tunnel are one block wide. The first design's painted den face (and the beehive keeping
behind it) is gone: the burrow is dug for real.

### What a player sees

- **The burrow, "an old aardvark hole":** a trodden trench **one block wide** (the user, 2026-12-03) whose floor slopes
  down 2 blocks over 4 (half-block ramps of packed earth, about 27 degrees), then 1 block level. The floor slopes on at
  the same angle through an arched mouth under a ragged half-block lip of turf with roots hanging from it, then 4 blocks
  of tunnel down to a chamber 3 wide, 3 long and 2 tall with 2 blocks of earth over it. The chamber is set off to the
  tunnel's right (my pick), so the piglets lie out of the tunnel's line. One block wide fits the drawn bodies (the boar
  about 1.0 block wide with warts and tusks, the sow 0.8, a piglet 0.5) and looks right: backed in, her tusked face
  fills the hole as a real warthog's does, where a 2-wide hole read as a mineshaft.
- **The bank** (the user, 2026-12-03: "lets just keep the dirt to whats digged I dont mind there being a smaller
  pile"): only the earth you see dug, about 14 1/2 blocks (6 from the trench, 8 1/2 from the tunnel). The chamber's
  18 blocks are never brought out (it's Minecraft), so nothing piles up round the mouth. It lies in two arms along the
  trench, a block high beside its deep end, lower at its ends, a thin rim outside, nothing behind the mouth. The bank
  is what you spot first across the grass. Footprint about 5 by 13 blocks. No grass grows on the ramps or the
  bank (Minecraft would float its tufts there), and the way in is trodden bare.
- **The dug earth ages** (the user, 2026-12-03, "it's Minecraft": the fresh look all the time). It loses a layer at a
  time, the same everywhere, so the thin rim goes back into the ground first and the bank shrinks in toward the trench.
  It is gone after about 90 Minecraft days (my pick), and the grass and its tufts come back where it has gone.
- **The dark:** the tunnel is black 4 blocks in, so you see them go down into the dark, not along a lit passage. Each
  body part is lit by the light where it is, so the sow comes out of the dark head first.
- **One burrow a family, one a lone boar** (real families use several; one keeps it simple, more later if the land feels
  empty of holes). Its top is the family's home: they range 40 blocks round it as now.
- **Dusk (from 17:30):** the family walks home. The piglets go down the trench one after another, head first, about a
  second apart, and on into the dark. The sow walks to the top, turns to face out and backs down and in, ducking under
  the lip, down to the chamber. A lone boar backs in the same way. All in by about 18:30.
- **Inside**, each has its own place: the sow in the chamber's doorway facing out, her tusks to the tunnel; the piglets
  pressed together off to the side. They sleep there as ordinary animals, no dearer than sleeping in the open is today:
  nobody pushes and nobody moves.
- **Morning (from 7:00, an hour after sunrise):** the sow gets up from the doorway and walks up the tunnel, her head
  coming out of the dark into the light first. She sniffs a few seconds, trots up the ramp and out, stops 4 blocks out
  and looks round. The piglets get up, turn round and follow her one by one.
- **The flight (part C):** a family in danger runs for its burrow when it is within 40 blocks (it nearly always is: it
  never grazes farther). At the trench the piglets dive straight in head first; the sow spins round at the top and
  reverses in at a trot, down to the doorway, facing out. Inside they wait till nothing has come within their watch of
  the mouth for 30 seconds, then the sow walks up and peeks out. If it is clear they come out and go on with their day;
  if not, she goes back down and they wait again. After 17:30 they stay in for the night.
- **At night (part C):** sound does the work, since a dark warthog in a dark hole is close to invisible. You hear
  snoring under your feet. When something comes within 8 blocks of the mouth (a player standing up, a lion), the sow
  walks up to the mouth, snorts a warning and watches it; when it has gone she goes back down. If a survival player
  steps into the trench within 2 blocks of the hole, she bursts out with a squeal (`threat_charge`, a tusk hook as
  when hit) and backs in again. Creative players are ignored, as everywhere.
- **Breaking in (part D):** dig down into the chamber and daylight pours in on the sleeping family for a moment. They
  wake and run out of their own mouth, not your hole; the sow turns her tusks on a survival player within 4. A broken
  roof can't be mended, so they dig a new burrow.
- **A lost burrow (part D):** a family whose burrow is broken or filled, or that never had one (a spawn egg's), sleeps
  out at its home as today and digs a new one near home over a few afternoons.
  - **The trench, bite by bite** (the user, 2026-12-03, in place of the three stages first planned: "dirt clouds plume
    and go off to the side as she digs and than the blocks are placed naturally by the dirt"). She cuts it from the
    grass end in, one block a bite, rooting head down with snout and front feet (Neon's `dig`). The block cracks as
    she roots (Minecraft's own breaking cracks) and gives way to its dug shape. Then she kicks its earth out behind
    her, to the left and right in turn, in plumes: crumbs of the soil itself flying in an arc, with a brown dust cloud
    drifting away. Where each plume lands, the bank rises a layer.
  - **The tunnel and chamber** (the user, 2026-12-03: earth must not float up out of the ground). While she digs inside
    she is out of sight: you hear her and dust drifts out of the hole, but nothing lands. Then she backs out with
    crumbs pouring off her, her snout and front legs caked in earth, and kicks that piece's earth onto the bank, plume
    by plume, a quarter block a kick. At the end of an afternoon she shakes the earth off. About ten trips an
    afternoon for the tunnel's 11 pieces. The chamber she digs from inside over the next two afternoons, heard and
    with dust drifting out, and makes no trips: its earth stays down there (the user, 2026-12-03). The tunnel and
    chamber take about three afternoons (my pick).
  - If she is scared off mid-dig, what is dug stays as blocks and she goes on the next afternoon from the first piece
    not yet dug. A piece a player fills in is dug again. No warthog carries earth: it is kicked out, never placed by
    hand.

### The Minecraft side

- **The shape is fixed**, one shape for every burrow turned to one of the four facings, so Neon's clips can be made to
  fit it exactly (the block moves' way):
  - The trench floor and the tunnel's slope are half-block ramps: a new `half` setting on the framework's soil ramps
    (low 0 to 8 px, high 8 to 16 px; the ants' full ramps unchanged), in a packed-earth `trodden` look, paler and
    smoother than the bank.
  - The mouth is a `lip` block: the turf's top half, a ragged rim drawn in front, roots hanging under it, its top
    corners rounded.
  - The tunnel and chamber are shadow air (below). Its model draws thin soil trims that round the top corners where it
    meets solid sides; its state says which (my pick: no extra block, no entity).
- **Shadow air** (`burrow_air`): an invisible block filling the burrow with no collision, so you can still crawl in.
  It takes 2 more light levels a block (Minecraft's light-blocking value), so the tunnel is black 4 blocks in. Monsters
  can't spawn in it. Other animals' route planning treats it as a wall: the warthogs use their own fixed lines, not
  pathfinding. Once the roof is broken into, it all turns to plain air.
- **Fixed lines in and out:** each animal moves on a planned line to and from its own place in the chamber, with no
  pathfinding, no pushing and no suffocation, its body tilted to the slope.
  - **The slim box:** while in the trench and burrow it has a box under a block wide, the way Minecraft shrinks a
    player's box when crawling. Its own box comes back only out on open grass, where there is room (`refreshDimensions`
    with a room check).
  - Inside, pushing is off and each sleeps at its own place.
  - If a chunk is saved while an animal is on its line, on loading it is set at its place in the chamber, or out at the
    top if the burrow is gone.
  - There is no den block and no beehive keeping: they are ordinary animals in a real chamber. The framework's keeping
    piece waits for an animal that needs it (a later idea below).
- **Lit part by part:** our animal drawer (`BoneMeshRenderer`) lights each body part by the light where it is, near a
  player only. That is a light lookup per part, so I'll measure the cost.
- **Underground catches:** savanna dirt is 3 to 5 blocks deep, so where the burrow meets stone it is lined with soil
  (the framework's Deep Soil). Burrows go only where the roof is firm (no sand or gravel above). The burrow's walls are
  kept off the termites' digging, so their tunnels go round it.
- **Laid with new land:** `WarthogFamilyFeature` digs each site's burrow whole (trench, tunnel, chamber, lining and its
  bank of fresh earth), facing the way the ground lies flattest along the trench, where the soil is deep enough and the
  roof firm, then lays the family round its top. A site where no facing fits gets its family without a burrow, and the
  family digs one (part D). Sites keep 16 blocks from where a termite mound will stand (`MoundPlaces`, from the seed: a
  mound built later would bury the hole) and off the floodplain's lowest ground. `/antcolonies warthog burrow` digs one
  where you stand and gives it to the nearest family without one.
- **The bank's block** (`spoil`): one block of loose, freshly turned earth with 8 layers as snow has (2 px each), always
  with the fresh texture (clods and pebbles). New land's banks use it, and digging adds 2 layers a plume, so the bank
  rises a little where the earth lands, never a block at once. Every layer dug from the trench and the tunnel lands on the
  bank (about 14 1/2 blocks, 58 layers a side; the chamber's earth is not brought out), and the bank ends in the fixed
  shape. The next layer goes to the spot
  furthest below its final height, then the one nearest the dig. **Ageing:** random ticks with a chance set so a layer
  goes about every 11 Minecraft days on every block alike (my pick), so the thin rim goes first. The grass under it
  stays and grows its tufts again when the last layer goes. Like Minecraft's own crops, it ages only near a player.
- **Digging, the Minecraft side (part D):**
  - The pieces are a fixed list: the trench's 5 cells from the grass end, then the tunnel's and chamber's pieces from
    the mouth in (each a layer top down, the chamber left to right). The next piece is always the first whose blocks are
    not yet its dug shape, read from the world (one judge, nothing remembered).
  - It cracks with `destroyBlockProgress` while she roots and gives way after 2 to 4 s by its depth (my pick).
  - The trench's plumes come from the bite, left and right in turn. A tunnel piece's earth comes out with her: a
    trail of crumbs falling off her as she backs out, then 4 kicks a block (2 layers each) from the trench's top.
  - The plumes are particle bursts the server sends (`sendParticles`: Minecraft's block particles of the soil, which
    fall with gravity, aimed to land on the bank spot, and the dust cloud), a few packets a second and only while one
    digs. The layer is set when the plume lands (about 0.7 s after the kick), with the soil's place sound and a puff.
  - No thrown block entities: Minecraft's falling blocks break into items on half blocks and can land on a player or
    in the trench. A layer due on a spot with a mob or player in it goes to the next spot.
  - Far from players (no particles drawn) the digging still happens and the bank still grows.
- **The dust cloud** (the user, 2026-12-03: "an actual effect of a dirt cloud like real life in the savanna"; tried in
  the preview first): Minecraft's own puffs are white and small, so this is a mod particle, `dust_cloud`, in the
  framework's animal kit (species-neutral: dust bathing, stampedes and a lion's rush can use it later).
  - Its options carry the colour (the soil's dust: paler than the block, the savanna's ochre and red-brown, each puff a
    slightly different shade), the size and the kick (a direction and a speed).
  - Each puff is drawn from a set of lumpy cloud sprites, 32 px so a cloud 2 blocks wide keeps the blocks' 16 pixels a
    block, lighter on its sunny side. It is kicked out fast and slows at once, swells from about half a block to 2 or
    3, rises a little, drifts with the breeze, turns slowly and thins away over 3 to 4 s. It is translucent and lit by
    the world's light like other particles (dark at night).
  - Where: scratch dust at her snout while she roots, a ring when a piece gives way, a billow going each plume's way, a
    low ring where it lands, dust drifting out of the hole while she digs inside, a trail as she backs out, a cloud
    when she shakes the earth off.
  - The breeze (my pick): one drift for every cloud, turning slowly over the day, kept in one framework place so weather
    or seasons can set it later.
  - Client only: the server sends one packet a burst, with at most about 150 puffs alive at once while she digs (the
    preview counted 151 at the busiest, 75 on average). That is well under Minecraft's particle cap, and the player's
    particle setting (all, decreased, minimal) thins them as for every particle.
- **Sounds**, with Minecraft's subtitles: snoring under your feet at night, the warning snort, the squeal of the charge,
  digging inside the burrow, scrabbling out backwards, earth landing, the shake.
- **Clips:** Neon's, made to the fixed shape (asked in `docs/HANDOFF.md` when part B starts): `back_in` (backing down
  and in, ducking under the lip), `back_out` (scrabbling out backwards with the earth), `kick_earth`, `shake_off`,
  `peek` (the head out of the mouth, a look round), `burst_out` (out of the hole into a run), `spin_back_in` (a run into
  a quick turn and reverse in), `dig`, and lying asleep in the chamber. Until they come: the walk played backwards (a
  small switch in the clip player), `sniff_grunt` for the peek, `trot` out, the run and a quick turn for the spin;
  Neon's clips replace them by name.

### The game balancer's check

- **Burrows** as many as families: one to a square about 121 blocks on a side (measured), about 10 within the simulation
  distance round a player. Termite mounds stand 60 to 100 apart, giant trees about 96, pans about 192: the 16-block keep-off
  from mounds costs few sites (I will measure it in the survey test).
- **Flight against reach:** the family grazes at most 40 from its hole and runs for it from 40, at a run of about 6 blocks
  a second (a sprinting player 5.6): a player can chase a family to its hole but rarely catches one.
- **Seen by day only:** out 7:00 to 17:30, a little under half the day. At night every warthog near a player sleeps in its
  chamber as an ordinary animal, costing what sleeping in the open costs today.
- **Digging:** about 33 blocks dug over about six afternoons for a lost burrow, 14 1/2 of them on the bank; the bank's
  116 layers go back into the ground in about 90 days, so an old bank and a new one rarely stand side by side.
- **Old aardvark holes in dead mounds** (built with the mounds, `NewLandMounds.burrow`): about one dead mound in 60 has
  one, so they cannot house the families; they stay as they are (a later idea below).

### The parts

- **A. The burrow itself:** the trodden half ramps, the turf lip with its arch and roots, the tunnel and chamber, the
  shadow air with its rounded corners, the `spoil` block that ages, the soil lining; burrows laid with new land at the
  family sites where the soil is deep and the roof firm (the family laid round the top, their home the burrow); the
  command. Tests: the shape dug whole with its lines clear, the tunnel black 4 blocks in, every laid family's home its
  burrow, the mound keep-off in the survey. A film of the look from three sides.
  **As built (2026-12-03, `claude/warthog-burrow-f1b00b`):** `animal/WarthogBurrow` (the shape from the preview's code),
  `registry/BurrowBlocks` and `block/burrow/` (the blocks; the half setting is a savanna block of its own, `trodden_ramp`,
  not the framework's soil ramps: one packed-earth look whatever the soil, my pick), `tools/warthog_burrow_blocks.py`
  (their looks), `WarthogFamilyFeature.dig`, `command/WarthogCommands`; the termites' keep-off is the framework's tag
  `keeps_digging_off`. Shadow air takes 3 light levels a block (air 1): sky light at noon 15 in the trench, 12 at the
  mouth, 9, 6, 3 down the tunnel, 0 to 2 in the chamber. The chamber lies to the frame's +x as in the preview.
- **B. In and out:** dusk in (piglets first, the sow backing in) and morning out (her head out of the dark first, the
  piglets after) on fixed lines, each to its own place in the chamber, with the slim box in the trench and burrow;
  asleep there as ordinary animals, no pushing; each body part lit where it is (its cost measured); a chunk saved
  mid-line. Neon's clips asked. Tests and films (the frame-by-frame rule: the backing in from three sides).
  **As built (2026-12-03, `claude/warthog-burrow-f1b00b`):** `animal/WarthogDen` (the lines, from the preview's `dusk` and `morning` keyframes), `WarthogGoals.NightGoal` (the leader waits beside the top, the young go in a second apart, she backs in 3 s after the last, my pick), the slim box 0.8 by 1.0 (my pick), the walk played backwards (`SteadyController`: a negative play speed plays a loop backwards) and the body tilted to the slope (`WarthogRenderer`) as stand-ins, `BoneMeshRenderer.litPartByPart` (130 to 290 ns a bone). Only the leader (the burrow's grown one first by id) and the young go in; another grown one sleeps out at the top. A fourth piglet's place (2.4, 9.7) is my pick. Tests and film as listed in `docs/HISTORY.md`.
- **C. The flight and the night:** diving in, the spin, waiting and peeking, the night watch at the mouth with its
  warning snort, the snoring, the sow's charge in the trench.
  **As built (2026-12-03, `claude/warthog-burrow-f1b00b`):** in `animal/WarthogDen` (the flight's lines `pigletDive` and `spinIn`, `peekOut`, `nightWatch`, `burst`) and `WarthogGoals.FleeGoal`. My picks: the sow holds at the top at most 3 s for her piglets; hidden, the danger counts within 16 of the mouth; the night watch at 8 counts lions, crocodiles, monitors, pythons and survival players standing up; the charge reaches 2.5 from the hole; snorts every 3 s; back down 3 s after it goes; the sounds are Minecraft's (a hoglin's grunt and growl, a fox's sleep) until the warthog has its own. By day, hidden, she never charges (only at night).
- **D. A lost burrow:** breaking in (daylight in, the run out of their own mouth), sleeping out, and digging a new
  burrow over a few afternoons: the trench bite by bite with its plumes, then the trips out of the tunnel with the
  earth, the bank rising a layer at a time. Tests: a half-dug burrow resumed, a filled piece dug again, the bank ending
  in the fixed shape. A film of a bite and a trip out from three sides.

### Later ideas (not in the parts; the user decides)

- Burrows in dead termite mounds: families taking over the old humps' aardvark holes, or digging into a dead mound's foot
  (real, and a tie back to the termites; needs the mound built first, so a step of its own).
- Several burrows a family, the nearest used.
- The nursery: with breeding, the sow lines the den with grass and her newborn piglets stay inside their first days.
- Hunters at the hole: the rock python going down a burrow at night for a piglet (real), lions digging a family out,
  hyenas waiting at the mouth at dawn; the den keeps a way in for them ("who is inside", "take one out").
- Other animals sharing the holes (hyenas, mongooses, porcupines).
- The framework's keeping piece (animals held as saved data, as a beehive holds bees), first planned for the burrow and
  dropped for the real chamber: for a later hyena den, the python sheltering or a meerkat burrow.

## Step 3, births (designed and built 2026-12-10, `claude/warthog-births`)

The user: "build the warthogs birth then we will do the hunt" (the python's hunt, `docs/plans/python-hunt.md`, needs
young warthogs; today none is ever born, so piglets live only in new land's first days). Fun first, inspired by the real
warthog (a sow drops 2 to 4 piglets in her burrow, which stay below for weeks while she comes back to nurse; a boar
roams to the sows; young males leave at about two years and join bachelor groups, daughters often stay with their
mother). Every number my pick.

### What a player sees

- **A boar comes calling.** On an afternoon (14:00 to 17:30) a grown boar trots over to the nearest sow ready to breed
  within 160 blocks, of another home (never his own mother): 16 blocks a leg at a trot, the last stretch at a walk. Beside
  her they both sniff and grunt; she is bred, and he grazes his way home (the grazing goal already walks a warthog home
  from beyond its range, and at dusk he goes straight home).
- **Who breeds:** the family's leading sow, the one who sleeps in the chamber's doorway (one chamber, one sow's litter):
  a grown daughter never leads, and so never breeds, while her mother lives in the family. A family with no burrow: its
  grown females that are nobody's daughter in it.
- **She carries 4 days**, then gives birth the next time she lies in the chamber (at night), or with no burrow the next
  night at home: **2 to 4 piglets** at the piglets' places round her, each knowing her as its mother.
- **The nursery:** the newborns stay below their first **2 days**; she goes out at 7:00 as always and the whole family
  comes home for the midday heat (11:00 to 14:00) while there are newborns below, the sow backing in to lie with them.
  After that the piglets come out behind her in the morning as the laid ones do.
- **Growing up** (the life file: young 4 days, teen 4): a son, grown, leaves to join the nearest home of boars only
  (a lone boar's, or a bachelor group's) within 160 blocks with fewer than 3 there; with none, he stays with his family,
  sleeping out. Daughters stay with their mother (real sounders are related females) and lead once she is gone.
- **An orphan** keeps to the nearest grown female of its family (real warthog sows take in orphans).

### The Minecraft side

- **One place for it all**, `animal/WarthogBirths` (as the impala's `ImpalaRams`): the visit (a goal), breeding and the
  birth (the sow's tick), the nursery (`outTime` asks it), the sons leaving.
- **Numbers in the life file** where the kit has them: `breeds`, `breed_every_days` 10 (from breeding: a litter about
  every 10 days while there is room), `hatch_days` 4 (her carrying), `clutch` 2 to 4, `local_limit` 8.
- **Room to breed** (the kit's one limit): her whole family wherever its members are and every warthog within 48 blocks,
  each sow carrying counted with her fewest litter (2), must leave room for a litter of 2; at the birth the litter is cut
  to the room left then (a family of 5 has one of 3 at most). So a family never passes 8 and stops breeding once full;
  only losses (the python's hunt next, lions later) make room again.
- **The game balancer's check:** no new homes are ever made (sons only join boar homes with room, or stay), so the
  number of warthogs near a player is bounded: about 7 families of at most 8 and 3 boar homes of at most 3 round a
  player (today's new land: about 10 sites, 30 warthogs, in 12 chunks); with nothing hunting them yet they fill to about
  that in a few weeks of play and stop. A lone boar lies about 105 blocks from the average family (one site in 3 is a
  boar's, sites 121 apart), so the 160-block visit finds one for about 5 families in 6; the rest wait for a grown son.
- **Its mother** is saved by her id (`Mother`), as the impala's and buffalo's; new land's piglets get their sow's.
- **The newborns' stay** is its own saved time (`NestUntil`), so new land's young piglets are never held below.
- **Born in the chamber:** each piglet is added at the sow's spot, then set lying at its place (`WarthogDen.settle`),
  the litter's places counted once all are in.
- **Game tests are kept apart:** the visit, the room count and a son's leaving never reach into another test's arena
  (`TestIsolation.inDifferentTests`).
- **A command:** `/antcolonies warthog due` makes the nearest grown sow's litter due now (she gives birth the next time
  she lies down for the night); `/antcolonies warthog ready` makes her ready to breed at once.

### The parts (one step, built together)

1. `WarthogBirths` and the warthog's new saved fields (carrying, mother, nest time, the visit's day).
2. The life file's breeding numbers; new land's piglets told their mother.
3. The commands.
4. Tests (`land`, `WarthogBirthTests`): the boar's visit and her carrying; the birth in the chamber, the newborns below
   at 7:00 and the family home at midday; a full family not bred; a son leaving for a boar home, and staying with none;
   a daughter not leading while her mother lives.

### As built (2026-12-10)

As designed above, in `animal/WarthogBirths` (the visit `VisitGoal`, `breeder`, `ready`, `room`, `tick`, `giveBirth`,
`nestling`, `nursing`, `leaveHome`), with `WarthogEntity` keeping the saved fields (`Carrying`, `Mother`, `NestUntil`,
`Visited`), `outTime` asking `nursing`, `mother()` asking its own mother first, and `WarthogDen.leader` skipping a daughter
under her mother (and a newborn never following out). The life file: `breeds`, `breed_every_days` 10, `hatch_days` 4,
`clutch` 2 to 4, `local_limit` 8. The life kit got one setter (`AnimalLife.setRestLeft`, for the `ready` command). New
land's piglets know their sow. Tests `WarthogBirthTests` (`land`, 6): the visit (and a son never visiting his mother),
the birth in the chamber with the newborns below at 7:00 and the sow home at midday, a full family not bred and a litter
cut to the room, a son leaving and a son staying, a daughter leading only once her mother is gone; with the warthog and
burrow tests 23 of 23. No new clips: the visit uses `sniff_grunt`; a suckle waits for Neon's duet (the round-up's piece C).
