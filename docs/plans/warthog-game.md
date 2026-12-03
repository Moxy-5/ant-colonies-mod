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
2. **Burrows** (the families with new land are built, "Out in the world and muddy" below): designed in full in "Step 2,
   the burrows (designed 2026-12-03)" at the end, built in its parts A to D.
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

## Step 2, the burrows (designed 2026-12-03, nothing built yet)

The user, 2026-12-03: "It looks great lets design the warthog burrows". Fun first, inspired by real warthogs (no source
checking): they seldom dig their own, they move into old aardvark holes and keep them clean; piglets go in head first,
the grown ones back in last so their tusks face out; they spend the night inside and come out after sunrise, the sow's
head first, then out at a run; chased, the family races to the hole, the piglets dive in and the sow spins round at the
mouth and reverses in. Every number below is my pick.

**Waiting for the user's verdict (2026-12-03): a real tunnel and chamber in place of the painted den face.** The
preview (`references/warthog_burrow_preview.html`, the artifact "The warthog burrow", version 4) now shows the
burrow dug for real: the trench's floor sloping on at the same angle through an arched mouth under a half-block lip
of turf, 4 blocks of tunnel to a chamber 4 wide, 3 long and 2 tall with 2 blocks of earth over it (53 blocks dug, all
on the bank), and every fix from the walk-through of how it would look in Minecraft: the dug-earth block that ages
(the user, 2026-12-03, looks first: it gets lighter and drier through 4 looks and loses a layer at a time, the same
everywhere, so the thin rim goes back into the ground first and the bank shrinks in to the trench; gone after about 90
Minecraft days, my pick; no cracks, no grass specks), no grass tufts on slopes or the bank, trodden ramps, the arch with
roots, shadow air (an invisible block filling the burrow that takes 2 more light levels a block, keeps monsters from
spawning and other animals' routes out; gone once the roof is broken), each body part lit where it is, fixed places in
the chamber with no pushing, a soil lining where it meets stone and only a firm roof, the night's sounds, earth only
coming out of the hole (she backs out with crumbs falling off her and kicks it onto the bank), and breaking in. The
sections below still describe the painted face; they are rewritten once the user has judged the preview.

### What a player sees

- **The burrow, "an old aardvark hole":** a trench 2 blocks wide whose floor slopes down 2 blocks over 4 (half-block
  ramps of the ground's own soil, about 27 degrees), then 1 block level, ending in a dark hole 2 wide and 2 tall under the
  turf: the den's face, its edge earthen and its middle black, set back a little so it reads as a tunnel going on into
  the dark. The dug earth lies heaped on both sides of the trench's top in a horseshoe of loose dug soil (the heap's
  own layered block, below; a block high at most, sloping off), as a real aardvark's spoil does; that heap is what you
  spot first across the grass. (Drawn in the preview `references/warthog_burrow_preview.html` as two arms along the
  trench, a block high beside the upper ramps and half a block further out, open where the trench meets the grass: my
  reading of "horseshoe", 2026-12-03.)
  Footprint about 6 by 7 blocks. The trench is as big as it is because the boar is (2.5 blocks long, 1.4 tall).
- **One burrow a family, one a lone boar** (real families use several; one keeps it simple, more later if the land feels
  empty of holes). Its top is the family's home: they range 40 blocks round it as now.
- **Dusk (from 17:30):** the family walks home. The sow stands beside the trench's top while her piglets go down it one
  after another, head first, and into the dark (about a second apart); then she walks to the top, turns to face out and
  backs down the ramp and in, tusks last. A lone boar backs in the same way. All in by about 18:30.
- **Inside** they are kept by the den as a beehive keeps its bees: nothing of them ticks, nothing can get stuck
  underground. The time they spend inside still passes for them when they come out (they grow, their mud dries and
  flakes).
- **Morning (from 7:00, an hour after sunrise):** the sow's head pokes out of the dark, she looks round and sniffs a few
  seconds, then trots up the ramp and out, stops 4 blocks out and looks round; the piglets come out after her one by one.
- **The flight (part C):** a family in danger runs for its burrow when it is within 40 blocks (it nearly always is: it
  never grazes farther). At the trench the piglets dive straight in head first; the sow spins round at the top and backs
  in at a trot. Inside they wait till nothing has come within their watch of the mouth for 30 seconds, then the sow peeks
  out; clear, they come out and go on with their day; still there, she goes back in and they wait again; after 17:30 they
  stay in for the night.
- **At night (part C):** something coming within 8 blocks of the mouth (a player standing up, a lion), the sow's head and
  shoulders come out of the dark and she watches it; it gone, she backs in again. A survival player stepping into the
  trench, within 2 blocks of the hole, she bursts out (`threat_charge`, a tusk hook as when hit) and backs in again.
  Creative players are ignored, as everywhere.
- **A broken burrow (part D):** a player who breaks into the den lets the family burst out at a run (the sow turning her
  tusks on a survival player within 4). A family whose burrow is broken or filled, or that never had one (a spawn egg's),
  sleeps out at its home as today, and digs a new one near home over a few afternoons, **bite by bite** (the user,
  2026-12-03, in place of the three stages first planned: "dirt clouds plume and go off to the side as she digs and
  than the blocks are placed naturally by the dirt"). She cuts the trench from the grass end toward the den, one
  block-wide piece a bite, left and right in turn, rooting head down with snout and front feet (Neon's `dig`); the piece
  cracks as she roots (Minecraft's own breaking cracks) and gives way to its dug shape; then she kicks its earth out
  behind her and off to the side in plumes, crumbs of the soil itself flying in an arc with a brown dust cloud drifting
  away, and where each plume lands the heap rises a layer. The dark hole opens with the last bite, when the level block
  is out. Scared off mid-dig, the half-dug trench stays as blocks and she goes on the next afternoon from the first piece
  not yet dug; a piece a player fills in is dug again. No warthog carries earth: it is kicked out, never placed by
  hand.

### The Minecraft side

- **The shape is fixed** (one shape for every burrow, so Neon's clips can be made to fit it exactly, the block moves'
  way), turned to one of the four facings. The trench floor is a pair of half-block ramps a block (a new `half` setting on
  the framework's soil ramps: low 0 to 8 px, high 8 to 16 px; the ants' full ramps unchanged), two pairs down, one level
  block, then the den: four blocks (2 wide, 2 tall) at the trench's end, each drawn as its quarter of the face, their tops
  the ground's own (grass or soil, so from above the turf runs on over the hole).
- **Through the face:** going in, an animal's line runs on straight through the face for its own length; Minecraft never
  draws the parts of a mob inside a solid block, so its body slides into the dark rump first (or head first) and is gone
  when the last of it passes the face; then the den takes it. Coming out the same line the other way. On the line it moves
  as on a planned path (no pathfinding, no pushing, no suffocation), its body tilted to the ramp.
- **The den block** (`block/WarthogBurrowBlock`, one of the four holds the block entity) keeps up to 6 animals as their
  saved data and when they went in, as the vanilla beehive does; it checks once a second whether to let them out. The
  keeping itself (holding animals, letting them out, the time passing for them) is a species-neutral piece of the
  framework's animal kit, so a later hyena den, the python sheltering or a meerkat burrow uses the same piece; the
  warthog's burrow and its rules stay in the savanna mod. A chunk saved while an animal is on its line: on loading, that
  animal is put into the den (or out at the top if the den is gone).
- **Laid with new land:** `WarthogFamilyFeature` digs each site's burrow first, facing the way the ground lies flattest
  along the trench (the den into a rise where there is one), then lays the family round its top; a site where no facing
  fits gets its family without a burrow (it digs one, part D). Sites keep 16 blocks from where a termite mound will stand
  (`MoundPlaces`, from the seed: a mound built later would bury the hole) and off the floodplain's lowest ground.
  `/antcolonies warthog burrow` digs one where you stand and gives it to the nearest family without one.
- **The heap's block** (my pick, 2026-12-03, so the plumes can build it): one `spoil` block of the ground's own soil
  with 8 layers as snow has (2 px each), in place of coarse dirt and a half block. New land's heaps use it too (8 layers
  where the heap is a block high, 4 where half), and digging adds 2 layers a plume, so the heap rises a little where the
  earth lands, never a block at once. The earth balances: the trench gives about 12 blocks, the heap holds 13 (dug
  earth is looser). Each side's bites fill that side's arm; the next layer goes to the arm's lowest spot with room, then
  the one nearest the dig, so the heap rises evenly and ends in the fixed shape.
- **Digging, the Minecraft side (part D):** the bites are a fixed list (the trench's ten cells from the grass end, left
  then right); the next bite is always the first cell whose blocks are not yet its dug shape, read from the world (one
  judge, nothing remembered). Cracks with `destroyBlockProgress` while she roots; the piece gives way after 2 to 4 s by
  its depth (my pick). The plumes are particle bursts the server sends (`sendParticles`: Minecraft's block particles of
  the soil, which fall with gravity, aimed to land on the heap spot, and a dust puff; a mod particle if Minecraft's puffs
  look too white), a few packets a second and only while one digs; the layer is set when the plume lands (about 0.7 s
  after the kick) with the soil's place sound and a puff. No thrown block entities (Minecraft's falling blocks break
  into items on half blocks and can land on a player or in the trench). A layer due on a spot with a mob or player in
  it goes to the next spot. Far from players (no particles drawn) the bites still happen and the heap still grows.
- **The dust cloud** (the user, 2026-12-03: "an actual effect of a dirt cloud like real life in the savanna"; tried in
  the preview first): Minecraft's own puffs are white and small, so a mod particle, `dust_cloud`, in the framework's
  animal kit (species-neutral: dust bathing, stampedes and a lion's rush can use it later). Its options carry the colour
  (the soil's dust: paler than the block, the savanna's ochre and red-brown, each puff a slightly different shade),
  the size and the kick (a way and a speed). Each puff is drawn from a set of lumpy cloud sprites, 32 px so a cloud 2
  blocks wide keeps the blocks' 16 pixels a block, lighter on its sunny side; it is kicked out fast and slows at once,
  swells from about half a block to 2 or 3, rises a little, drifts with the breeze, turns slowly and thins away over
  3 to 4 s; translucent and lit by the world's light like other particles (dark at night). Where: a little scratch
  dust at her snout all the while she roots, a ring when a piece gives way, a billow going each plume's way, a low ring
  where it lands, a big cloud out of the hole when it opens. The breeze (my pick): one drift for every cloud, turning
  slowly over the day, kept in one framework place so weather or seasons can set it later. Client only: the server
  sends one packet a burst; at most about 150 puffs alive at once while she digs (the preview counted 151 at the busiest,
  75 on average), well under Minecraft's
  particle cap, and the player's particle setting (all, decreased, minimal) thins them as for every particle.
- **Clips:** Neon's, made to the fixed shape (asked in `docs/HANDOFF.md` when part B starts): `back_in` (backing down the
  ramp and in), `peek` (head and shoulders out, a look round), `burst_out` (out of the hole into a run), `spin_back_in`
  (a run into a quick turn and reverse in), `dig`. Until they come: the walk played backwards (a small switch in the clip
  player), `sniff_grunt` for the peek, `trot` out, the run and a quick turn for the spin; Neon's clips replace them by name.

### The game balancer's check

- **Burrows** as many as families: one to a square about 121 blocks on a side (measured), about 10 within the simulation
  distance round a player. Termite mounds stand 60 to 100 apart, giant trees about 96, pans about 192: the 16-block keep-off
  from mounds costs few sites (I will measure it in the survey test).
- **Flight against reach:** the family grazes at most 40 from its hole and runs for it from 40, at a run of about 6 blocks
  a second (a sprinting player 5.6): a player can chase a family to its hole but rarely catches one.
- **Seen by day only:** out 7:00 to 17:30, a little under half the day; at night every warthog near a player is inside and
  costs the server nothing.
- **Old aardvark holes in dead mounds** (built with the mounds, `NewLandMounds.burrow`): about one dead mound in 60 has
  one, so they cannot house the families; they stay as they are (a later idea below).

### The parts

- **A. The burrow itself:** the half ramps, the den block and its face, the heap's layered `spoil` block, the keeping
  piece, new land's burrows at the
  family sites (the family laid round the top, their home the burrow), the command; tests: the shape dug whole with its
  line clear, every laid family's home its burrow, the mound keep-off in the survey; a film of the look from three sides.
- **B. In and out:** dusk in (piglets first, the sow backing in), morning out (the peek, out, the piglets after), the time
  inside, a chunk saved mid-line; Neon's clips asked; tests and films (the frame-by-frame rule: the backing in from three
  sides).
- **C. The flight and the night:** diving in, the spin, waiting and peeking, the night watch at the mouth, the sow's charge
  at the trench.
- **D. A lost burrow:** breaking in (the burst out), sleeping out, digging a new one bite by bite over a few afternoons
  (the cracks, the plumes, the heap rising a layer at a time); tests: a half-dug trench resumed, a filled piece dug
  again, the heap ending in the fixed shape; a film of a bite from three sides.

### Later ideas (not in the parts; the user decides)

- Burrows in dead termite mounds: families taking over the old humps' aardvark holes, or digging into a dead mound's foot
  (real, and a tie back to the termites; needs the mound built first, so a step of its own).
- Several burrows a family, the nearest used.
- The nursery: with breeding, the sow lines the den with grass and her newborn piglets stay inside their first days.
- Hunters at the hole: the rock python going down a burrow at night for a piglet (real), lions digging a family out,
  hyenas waiting at the mouth at dawn; the den keeps a way in for them ("who is inside", "take one out").
- Other animals sharing the holes (hyenas, mongooses, porcupines).
