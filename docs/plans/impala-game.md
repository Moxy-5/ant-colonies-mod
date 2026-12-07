# The impala in the game (planned 2026-12-04; step 1 built 2026-12-04; step 3, the rams, built 2026-12-06)

The user, 2026-12-04: "lets plan out adding the impala to the game look to neons handoff". Animals are fun first (the
`CLAUDE.md` rule): every number here is my pick, inspired by the real impala (*Aepyceros melampus*), no source checking.
The impala is the land plan's "one antelope (generalized)" row (`docs/plans/land-animal-homes.md`: common, tree edges
and open grass, groups of 5 to 10).

Neon's work (`neon/studio`, commit `b44ababf`, card `docs/handoff/impala.md` there, approved by the user 2026-12-04):
the ram (205 boxes, lyre horns), the ewe (183) and the fawn (183) on one 34-bone rig; two coats each (A natural, B
golden; the user's pick "both, random"); 23 clips shared by all three (walk, trot, gallop, the signature `pronk`,
`snort_alarm`, `mood_alert`, `ear_flick`, grazing and lying postures, `drink`, the ram's `horn_butt` and `spar_lock`,
`death` and `death_down`, the carcass pose, four block moves); offline check clean (0 of 23 clips, 0 clip changes).
Taken from `neon/studio` file by file, not merged: the branch also holds the python's new constriction clips and its
teen-warthog duet, which wait for the user (as the warthog was taken).

## The size (Neon's own, drawn 1.0, not 1.7 like the warthog: the user's OK, 2026-12-04)

Measured on the geos (2026-12-04; "back" is the top of the body without neck, head and tail; "body" its length the same
way), in blocks as drawn today:

| Animal | Back | Body | Highest point |
|---|---|---|---|
| Impala ram (drawn 1.0) | 1.29 | 1.36 | 2.49 (horn tips) |
| Impala ewe | 1.21 | 1.28 | 1.81 (ear tips) |
| Impala fawn | 0.81 | 0.77 | 1.26 |
| Warthog boar (drawn 1.7) | 1.42 | 1.66 | 1.85 |
| Lioness | 1.39 | 2.24 | 1.75 |
| Lion | 1.59 | 2.43 | 2.03 |
| Buffalo | about 2.3 | 2.61 | 2.28 |

Neon built the impala leggy and tall, sized to stand just under the lioness's shoulder (its brief). Drawn 1.7 times, as
the warthog was after the user found it small, its back would be 2.2 blocks (over the lion, level with the buffalo) and
its horns 4.2 blocks up: prey towering over the lions that hunt it. Drawn 1.0, the order is the real one: the impala's
back under the lioness's, the lion's and the buffalo's, its head and horns over a player's. What looks off: its body is
short beside the long-drawn lions, and its back is a little under the warthog boar's (the warthog is drawn big at the
user's word; real impala stand taller than warthogs, here only at the head). The size is one number
(`ImpalaEntity.MODEL_SCALE`, with the box and paces following).

**The user's call (2026-12-04):** on the line-up page (`python tools/size_lineup.py` writes
`references/size_lineup.html`, the artifact "Impala Size Line-up": the lions, the three impala, the warthog and a player,
a size slider each), the user, at the game sizes: "They honestly look perfect as they are now there skinny and tall
thats perfect". So the impala is drawn at Neon's own size, 1.0, for all three models.

## What a player sees (my picks)

- **Herds:** a breeding herd of one herd ram, 4 to 7 ewes and 0 to 3 fawns of one age, or (one herd in 4) a bachelor
  herd of 2 to 5 rams. Real herds are bigger (dozens); these are sized for Minecraft. They graze spread 2 to 4 blocks
  apart, never more than about 8 from a herd mate, drifting slowly over their range (48 blocks round their home), led
  by the lead ewe (the herd's first in order; a bachelor herd's first ram). Fawns keep at their mothers' side.
- **Morning (6:00 to 10:30), grazing:** `graze_down`, `graze_loop`, `graze_up`; a bite every 4 s at a patch (tall grass
  or a fern 4 bites, short grass 3), then a walk of 3 to 6 blocks to the next. Bare ground has nothing for them, so they
  walk on. Grazing changes no block (as the warthog's and the buffalo's): the termites' dry grass is not touched.
- **One head always up** (the real herd's trick, and a reason, never a dice roll): when every mate within 12 has its head
  down, the one that has grazed longest lifts its head and stands watching 3 to 6 s (`idle`, its look-round), those at
  the herd's edge first.
- **Late morning (10:30 to 11:30), water:** they walk together to water within 64 blocks (a river, an oxbow, a pan) and
  drink (`drink`, one to three sips, each sip one clip) while one stands watching (`mood_alert`), then they swap. Water
  where they see a crocodile (on the bank, or its eyes up) within 12: they go 16 blocks along the bank first. The
  crocodile already hunts any animal at the water's edge, so impala drinking at rivers will now and then be taken.
- **Midday (11:30 to 15:00), shade:** under a tree's crown within 32, half lying (`rest_down`, `rest` chewing the cud,
  `rest_up`), half standing; they swap every 2 to 4 minutes so someone is always up. No tree near: where they are.
- **Afternoon (15:00 to 18:30):** grazing again.
- **Night (18:30 to 6:00), in the open:** real impala sleep where they can see a lion coming, so they walk to open ground
  (no tree or bush within 6 blocks), lie 2 blocks apart, one standing at a time in turns.
- **The little things, each for a reason:** `ear_flick` when a fly cloud is within 4, rain falls on it or a herd mate
  snorts; `mood_alert` on noticing danger; `snort_alarm` when it is the first to see it.
- **Danger, the impala's show:**
  - What it notices: a lion within 32 (a crouched, stalking lion only within 12: it hides well), a crocodile out of the
    water within 10, a python within 6, a survival player standing within 16 (crouching within 6, sprinting within 24).
    Creative and spectator players are ignored, as everywhere.
  - First: whoever sees it first snorts and stamps (`snort_alarm`: the snort at tick 13, the stamp at 14); the herd
    lifts its heads and faces it (`mood_alert`); fawns go to their mothers.
  - It comes on (a lion within 16 or running at them, a player within 8 or sprinting within 14, or anyone hitting one):
    **the herd explodes**, as real impala do to confuse a hunter. Each runs its own way, up to 70 degrees off straight
    away: 2 to 4 high bounds first (`pronk`, the white rump and tail flashing), then `gallop` at about 7.5 to 8 blocks a
    second. They meet again 40 blocks off on the far side, stand looking back (`mood_alert`), and go on once nothing has
    been within their watch for 20 s.
  - It never fights a player (a flight animal: a hit impala runs). Rams use their horns only on rams.
- **The rams (step 3):** the herd ram keeps his herd together (a ewe more than 12 blocks out: he trots at her head low and
  she trots back) and sees off a bachelor ram that comes within 16 (trots at it; if it stays, they spar). Bachelors spar
  in play: two just up from resting, within 3 blocks, face each other and lock horns (`horn_butt` into `spar_lock`). The
  rut (roaring, chasing, real fights) waits for the seasons (the shared `Seasons`; today always the rains, where the
  rams hold their herds all year, as East African impala do with two rainy seasons).
- **Coats:** each impala gets look A or B at random when it first appears, kept for good; a fawn wears its mother's.
- **Its death:** `death` (lying: `death_down`); a player's kill drops 1 to 2 raw mutton and 0 to 1 leather (Minecraft
  has no venison). The carcass pose waits for the lions' hunt (step 4).
- **Its life:** the animal life kit, two sexes; fawns are born at the fawn model's own size, grow to the ewe model as
  teens and to the ram's or the ewe's when grown, 5 days each. A young ram wears the ram model as a teen with his
  `horns` bone drawn small, growing to full by the time he is grown (real horns grow over a year or two; no new model
  needed). Births come in step 2.

## The Minecraft side

- **One class, one entity type** `antcolonies:impala` (`animal/ImpalaEntity`, its day in `animal/ImpalaGoals`), the model
  by age and sex. `client/ImpalaModel` turns its head and eyes toward what it watches; `client/ImpalaRenderer` draws on
  `BoneMeshRenderer` (as every animal since R4-18), with the coat texture by look.
- **Sizes on one base, the ram:** rams 0.95 to 1.05, ewes 0.90 to 0.98 (the ewe model is 0.94 of the ram), fawns from
  the fawn model's own size. Each model is drawn at the size divided by its own share of the ram, so the box, the shadow
  and the drawing agree (the warthog's way). The fawn's share is taken from its legs, measured on the geos in step 1
  (its stride sets how fast its clips play).
- **Box:** Neon's suggestion, 0.9 wide and 1.6 tall at size 1 (a ewe about 0.85 by 1.5, a newborn fawn about 0.55 by
  0.95), the horns outside it as the buffalo's are.
- **Gaits** from its body plan: `walk` 1.25, `trot` 2.5, `gallop` 4.0 blocks a second at clip speed 1, each played at
  the speed its stride needs (the gallop up to 2 times, 8 blocks a second); `pronk` its own gait (3.5) for the
  explosion's first bounds.
- **Turns:** held by `HeavyTurn` to 45 degrees a tick (the warthog's 30; an impala is quicker on its feet).
- **Block moves:** `up` and `down` at a walk or trot through the shared `MoveRider`, as the buffalo and lions since
  2026-12-03. Its running moves (`up_fast`, `down_fast`, for trot and gallop) need one neutral socket in the framework
  (step 2): today the rider leaves a running animal to Minecraft's own step; it would take an animal's running move
  when it has one, as it already takes a running move into water. Only size 1.0 is exported; fawns use the same moves.
- **Herd mates by shared home,** the buffalo's rule (a mate is an impala with the same home; order by id; the nearest
  grown member answers for the herd). My pick: lift the buffalo's few lines into one shared helper both use, the
  buffalo tests run to prove nothing changed (one judge of "who is my herd", not two copies). If they do not lift out
  cleanly, the impala keeps its own and the helper waits for the third herd animal.
- **Only short paths:** the lead ewe walks the herd's route; the others each take a spot round her (the buffalo's order
  spots), so ten impala never each plan long routes.
- **Laid with new land, never from the spawner** (`MobCategory.MISC`, kept for good; step 2): `worldgen/ImpalaHerds`, the
  warthog's way (`RiverSites`): a chunk of big-savanna land (open savanna or floodplain, not the river), about one site
  per 160 blocks, with water within 4 chunks (a river, an oxbow or a pan: real impala drink every day), not within 2
  chunks of a pan's middle (the buffalo's and lions' ring), not within 3 chunks of a warthog site (homes keep apart, the
  land plan's "no zoo"). The herd is laid within 6 blocks of the site on ground with room. A spawn egg's impala joins
  the nearest herd within 16, else its home is where it stands; `{young:1b}` makes a fawn.
- **When a third laid land animal comes** (zebra, wildebeest), the land plan's one grid of home sites is built rather
  than every kind keeping off every other kind's sites.
- **Drawn far:** 96 blocks (my pick; Minecraft's own rule would give about 80 for its box), so a herd is seen across the
  plain, as the buffalo's are.
- **Sounds:** Minecraft's own as stand-ins (no new sound files): a goat's calls, its horn clash for the sparring, a
  horse's breath pitched up for the alarm snort (my picks, changed easily).

## The game balancer's check

- **Speeds:** the impala's gallop (7.5 to 8 blocks a second) is just over a lioness's (about 7.5) and well over a
  sprinting player's (5.6). A player never runs one down; a lioness catches one only from a stalk that got close (the
  hunt's step, tuned then against the impala's watch: it sees more than a buffalo does).
- **How many:** one herd per 160 blocks, about 7 animals on average (bachelors 2 to 5, breeding herds 5 to 11), is about
  1.3 times the warthogs by head count (one site per 121 blocks, about 3 each): the commonest big animal, as real impala
  are. Together with the warthogs that is one home
  per about 95 blocks, a little denser than the land plan's budget of one per 110; the user judges it in a new world,
  and `APART` is one number.
- **The server:** at the default 12 chunks of simulation about 6 herds (about 45 impala) tick round a player, beside about
  30 warthogs, the buffalo and the lions. A stress test measures the tick (budget: a few of its 50 ms) and the frame with
  two herds in view (each impala is a 183 to 205 box model).
- **Water and shade in reach:** every site has water within 64 and a herd ranges 48 round home, so no herd waits on water
  it cannot reach; with the new acacias most ranges have shade.
- **Losses:** with no births in step 1, a river herd beside a crocodile shrinks; step 2's births make that up (a ewe with
  her herd ram near carries 3 days and breeds again 10 days later, up to 11 in the herd; my picks), and its soak checks
  that a river herd holds its size.

## Steps

1. **The impala itself:** Neon's files taken from `neon/studio` (geos, textures, clips, the carcass pose, body plan and its
   line in `body_plans/index.json`, block moves, `tools/impala_models.py`, `tools/impala_anims.py`, the workshop folder,
   the brief, the card and its `docs/HANDOFF.md` line); the offline check (`python tools/verify_animal.py impala
   --offline`, `body_plan.py check`); the entity, renderer, registration, spawn egg with its item model, life file, loot
   table, sounds; a line-up film in the game beside the lions to check it matches the approved page. Then its day (grazing, one head always up,
   water with a watcher, shade, the night in the open), danger and the explosion, coats, fawns at their mothers, block
   moves at a walk. Game tests (`land`): its paces against the clips, never every head down, drinking with a watcher,
   midday shade, the explosion scattering and meeting again, a sprinting player never catching one, fawns at their
   mothers, coats kept through a save. Frame films in the game from three sides (walk, trot, gallop, pronk, grazing,
   drink, rest, snort, death).
2. **Out in the world, and young:** herds laid with new land (`worldgen/ImpalaHerds`, a map-seeds test counting sites as
   the warthog's does), the running block moves (the `MoveRider` socket), births (the fawn lies hidden in the grass its
   first day while its mother grazes within sight and comes back to it, then joins the herd's other fawns; young rams
   leave as teens for the nearest bachelor herd), the teen ram's growing horns, the stress test, a soak beside
   crocodiles.
3. **The rams:** the herd ram keeping his herd and seeing off bachelors; sparring, its placement measured offline first
   (two `spar_lock`s face to face, `clip_check.py --pair`); if the horns do not meet cleanly, a baked duet asked of Neon.
4. **Later, with the user (not planned yet):** the hunters, each with Neon's duet: the lionesses (a fawn or a straggler
   from an impala herd), the martial eagle on a hidden fawn (real eagles take them), the python on a fawn or a ewe; the
   carcass as the lions' remains; with the seasons, the rut and the births at the start of the rains.

## Step 1, as built (2026-12-04, `claude/impala-game`)

- **Files:** `animal/ImpalaEntity` (who it is, danger and the explosion, its doings, the clips), `animal/ImpalaGoals` (its
  day: flight, watching, keeping to its mother, the night, the water, the shade, grazing), `client/ImpalaModel`,
  `client/ImpalaRenderer`; `data/antcolonies/animal_life/impala.json`, the loot table, the spawn egg (and its item
  model); tests `gametest/ImpalaTests` (`land`, 10 tests); film `tools/film/impala_frames.film`.
- **Sizes:** each model drawn at its own size times the animal's (rams 0.96 to 1.05, ewes 0.95 to 1.03; the ewe's
  share 1.0, her legs 0.943 of the ram's), the fawn's share 0.6 (a newborn drawn at its model's size); teens 0.8 of
  grown. Box 0.9 by 1.6 (ram), 0.8 by 1.5 (ewe), 0.5 by 0.95 (fawn), times its size. Health 14 for a ram, 0.86 of that
  for a ewe, by size for the young.
- **Paces:** walk 1.25, trot 2.5, pronk 5.0, gallop 7.8 blocks a second (my picks; the gallop measured 6.8 to 8.4 in the
  test); a fawn's top speed held by its legs (8 times its stride), so a fawn can be caught.
- **Changed from the plan (my picks, each for a reason):**
  - A creative player counts as danger, as the warthog's (the plan said creative is ignored); only a spectator is not, so
    the user sees the show in a creative world.
  - One head always up: the one down longest lifts its head (ties by id), not "those at the edge first" (simpler, one
    rule); a head-down impala sees at 0.6 of its reach, so the head up matters.
  - Drinking: a sip only while a grown mate within 12 has its head up (the grazing rule again), so with everyone near at
    a sip one stands alert (`mood_alert`) till one looks up; the done ones stand alert by the water till all have drunk.
    Each mate has its own bank from one shared list (banks within 8 of the leader's, nearest first, 2 blocks apart).
  - Midday: the leader picks the crown's deepest shade (the cell with most shade within 3), so the herd fits under it.
  - Night: the herd's middle spot is clear of cover by 6 plus the herd's own spread, on real ground (soil or sand).
  - Startled while grazing or drinking, its head snaps up in the blend and it goes at once (lying, it gets up first).
  - The flight's legs run straight along its own way (turned 15 degrees at a time only for water or a cliff).
  - Only fawns bleat (`GOAT_AMBIENT`, pitched up); the snort is a horse's breath, the stamp a goat's step.
- **One walk judge:** `ImpalaGoals.Leg` (a route at most every 20 ticks, the last 2 blocks steered by hand, given up after
  5 routes that ended short or 5 s steered) for the bed, the shade, the bank and the meeting after a flight.
- **Bugs found by its own tests while building (fixed in the build):** a chased ewe zigzagged at half her gallop
  (Minecraft's random flight legs); a ewe lay in the sun beside the crown (the nearest shade is the crown's edge); two
  ewes sent to one bank at a pool's corner; a walk given up in 5 ticks on its first tick in the world (no route is planned
  off the ground) or in 6 ticks steering onto a bank; the night's open ground found on a stump's top; three sips counted
  while still drifting onto the bank, none played; all three drinking at once (the watcher picked by id while a sip ran).

## Step 2, in four parts (planned 2026-12-06, the user: "start next step"; my picks, fun first)

- **A. Herds laid with new land** (`worldgen/ImpalaHerds`, the warthog's way): a site is a chunk of savanna land (open
  savanna or floodplain, not the river) in a big savanna, sites {@code APART} 160 apart, with water within 4 chunks (a
  river chunk, an oxbow site or a pan site), no pan site within 2 chunks, no warthog site within 3 (built as 1, their chunks never touching: 3 kept
  impala off about 86% of savanna land, as built below), not a spider's or a
  dry wallow's chunk (laid in the same last step: they keep apart). On a site, inside its chunk: one herd in 4 a bachelor
  herd of 2 to 5 rams, the others a herd ram, 4 to 7 ewes and 0 to 3 fawns of one age, each fawn its own mother's; all
  2 or more apart on open ground (3 by 3 columns, 3 high: the ram's horns), facing about one way, their home the herd's
  middle stand. Tests: the sites on the map seeds (about 160 to 220 blocks a site, every one with water near), a herd laid
  on built land (`land`).
- **B. Births and growing up:** the life file breeds (every 10 days, local limit 11 within 48: the kit's one limit, as the
  buffalo's); a grown ewe with a grown ram of her herd within 16 carries 3 days, and gives birth at the midday rest (real
  impala drop their fawns at midday, when the hunters lie up). **The hidden fawn** (real impala fawns lie out): its first
  day it lies in the grass where it was born (the nearest tall grass or fern within 6, else where it stands), down and
  still (Neon's `hide` asked for; `rest` stands in), never in the herd's explosion: only something within 3 sends it to its
  mother. Its mother keeps within 20 blocks of it (her herd's spots pulled toward it; a herd led by her stays near) and
  comes to it every 2 game hours: it stands at her flank a while (Neon's `suckle` asked for; standing stands in) and lies
  down again. After its day it keeps to her (step 1's rule), with the herd's other fawns. **Young rams** leave as teens
  for the nearest bachelor herd within 160 with fewer than 6 (its home taken, the walk there is his grazing toward home);
  with none, he stays. **The teen ram's horns** grow from 0.45 to full through his teen days.
- **C. The running block moves:** one neutral socket in the framework's `MoveRider` (`RUN_UP`, `RUN_DOWN`: a running
  animal takes its running move when it has one, as it already takes `RUN_IN` into water); the impala's `up_fast` and
  `down_fast` at a trot. **Changed from the plan:** not at a gallop. Neon's running moves carry it 1.75 blocks in 0.8 s
  (2.2 blocks a second, its trot); played at a gallop of 7.8 blocks a second it would stall a third of a second at every
  step, so a gallop keeps Minecraft's own step (a play rate for moves would be its own step).
- **D. The check:** a stress test (tick and frame with herds in view), a soak of a river herd beside crocodiles (births
  make up the losses, the herd holds its size), the whole `land` run.

## Step 2, parts A and B as built (2026-12-06, `claude/impala-world`)

- **A:** `worldgen/ImpalaHerds` (feature `impala_herds`, at the last step); the warthog ring is 1 chunk (my pick: at 3
  chunks the warthog sites, about 121 blocks apart, kept impala off about 86% of savanna land). On the map seeds
  (`impalaSitesComeAbout160BlocksApartNearWater`, `savanna_maps`): 91 sites on 10,187 land chunks, one a 169 blocks, one
  home (impala or warthog) a 99. A per-chunk store of river chunks keeps the count at 86 s. `ImpalaHerds.lay` lays the
  herd inside its chunk; `newLandLaysABreedingOrABachelorHerd` (`land`) lays 8.
- **B:** `ImpalaEntity`'s births part (carrying 3 days, `giveBirth` only from 11:00 to the midday rest's end; the life
  file breeds, every 10 days, local limit 11); the hidden fawn (`HideGoal`, `ImpalaGoals.hidingPlace`, the bolt within 3,
  `ImpalaEntity.tether` pulling its mother's graze, rest and night spots within 20 of it; she comes every 2 game hours,
  `VisitFawnGoal`, and it stands at her left flank 30 s); a young ram leaves for the nearest bachelor herd within 160 with
  fewer than 6 (`leaveForBachelors`); the teen ram's horns grow (`horns()`, synced). Tests (`land`): the birth at midday
  (only with a ram near, none in a full herd), the hidden newborn (lies, stands at her flank, lies again; she keeps within
  20 while the ram follows the lead ewe off), the hidden fawn through the herd's flight and its bolt, the young ram's
  leaving and horns. **Found on the way:** BUGS 600 and 601, grazing herds that hardly moved: a patch's bites were
  counted only in unbroken 4 s spells, and a herd taking turns on watch broke them all; now a patch is eaten by its total
  time grazing (`GrazeGoal`'s `chewed`), so every herd moves on as step 1's plan meant.

## Step 2, part C as built (2026-12-06, `claude/impala-world`)

- The framework's `MoveRider` has two more edges, `RUN_UP` and `RUN_DOWN`: an animal with running moves takes them when
  it goes faster than its `run` speed (its stride noted each tick, `noteMoved`, or in a hurry), else its walking ones; an
  animal with none steps as before. The impala: `up_fast` and `down_fast` from its trot's start in the gait table (1.75
  blocks a second) up to a gallop (Minecraft's own step). The impala had never told its rider its pace (`noteMoved`), so it
  is called each tick now. **A running move goes straight on after (no 2-tick rest)**; it still stands while its clip
  eases in (0.25 s, read as a gather before the bound): started at once, the clip player's blend ends at the clip's first
  frame while the move's clock is 5 ticks on, and the film showed a hoof jump 0.93 blocks in a tick (my pick: keep the
  gather rather than change how every animal's clips blend). Tests (`land`): `anImpalaWalksUpAndDownABlockOnItsMoves`,
  `anImpalaTrotsUpAndDownABlockOnItsRunningMoves` (the shared `StepScene` now names the moves it wants each way); film
  `tools/film/impala_run_steps.film` (three sides, a picture a tick: nothing in a block, no jumps).

## Step 2, part D as built (2026-12-06, `claude/impala-world`)

- **The tick:** `stressImpalaHerds` (run only when named): two breeding herds of 11 and a bachelor herd of 5 (27 impala,
  more than a player meets at once), each impala's own tick timed: grazing at 9:00 1.40 ms a tick in all (0.052 each),
  resting at 12:30 0.42, on watch at 22:00 0.47. The about 45 impala round a player cost about 2.3 ms of the 50 ms tick at
  their busiest. Fits.
- **The frame:** film `tools/film/impala_herds_view.film`, the same field empty and with two herds of 11 in view: 1.37
  against 3.58 ms a frame (middle by time), so 22 impala add about 2.2 ms (0.10 each). Fits 60 frames a second with room,
  but a few herds in view are the biggest single cost on screen; the far animals' cheaper drawing (R4-18) would cut it.
- **The river soak** (`stressImpalaRiverHerd`, run only when named; a ram, 6 ewes and 2 fawns beside a grown crocodile):
  the first run, 20 days, found two bugs. **BUGS 602:** the herd grew to 13, past its limit of 11: on day 3 it stood in two
  halves 41 to 55 blocks apart and each half bred as if alone; now a ewe counts her whole herd wherever its mates are.
  **BUGS 603:** the crocodile took none in 20 days: the herd drank 16 blocks along from every crocodile, even one hidden
  under the water, just out of its 14-block hunt; now only a crocodile showing itself moves the herd along. The second
  run (stopped at day 5, the user: 20 days is way too long; the soak is 6 days now): the herd kept within 12 blocks of
  its leader, never split, one fawn born by day 5 (10 in the herd), the crocodile took none yet. **Not yet known:** how
  often a crocodile takes a drinker now (a hidden one must stalk to its 3.5-block lunge while the impala notice it at 10
  and run at 6), so whether births make up the losses waits for the hunters' step or a longer look in play.
- **The `land` run** (6 servers): every impala test passes; the three failures are old ones on the branch's base, no code
  of theirs changed (BUGS 539, the two eagle nest tests into the arena's barrier; BUGS 574, the warthog newborn's size),
  and the cricket's flake (BUGS 573). The impala's own tests passed again after BUGS 602 and 603's fixes.

## Step 3, the rams, in four parts (planned 2026-12-06, the user: "plan out step 3 before you start it"; my picks, fun first)

What the game has today: a breeding herd has one grown ram who grazes in his spot round the lead ewe like any mate; a
bachelor herd is 2 to 5 rams led by its first ram; a young ram leaves as a teen for a bachelor herd within 160 blocks,
and with none he stays and grows up in his mother's herd (two grown rams in one herd: the soak's herd had some by day
17). Neon's clips for the rams: `horn_butt` (0.85 s, the hit at tick 8) and `spar_lock` (2.4 s: down into locked horns,
two shoves, back up; starts and ends standing). **The balancer's catch:** homes lie about 160 blocks apart and a herd
ranges 48 round its home, so a bachelor herd and a breeding herd almost never meet, and the herd ram would have no one
to see off. So the bachelors must come to the breeding herds (part C), as real bachelor groups hang round the edges of
the herd rams' ground.

- **A. The spar, made offline (Claude, from Neon's two clips; no wait on Neon):** `tools/impala_spar.py` writes the
  duet `impala_spar` (both partners rams, `duets/impala.json` through `tools/duets.py`): **meet** (the last step in and
  the butt, horns clashing at its tick 8), **push** (locked, the two shoves, the pair rocking half a block one way and
  back; played 1 to 3 times), **part** (both spring back up; in the losing version one wheels away into a gallop).
  First measured: two `spar_lock`s face to face at the gap where the horn bases meet, checked that no horn passes
  through a head (`clip_check.py --duet`); the key poses on a page for the user's OK, then the moving version, then the
  usual three-sided check. Sizes 0.96 to 1.05 fit the duet player's size spread.
- **B. The herd ram:**
  - **Herding:** a ewe of his herd farther than 12 blocks from the lead ewe (after a scare, drinking at a far bank,
    walking back from her fawn; not while she stays by a hidden fawn, drinks or flees) is herded: he trots out round to
    her far side, prods her rump with `horn_butt` (no hurt), she trots back to her spot, he follows her in. One ewe at a
    time, at most once every 30 s.
  - **Seeing off a rival:** a grown ram not of his herd within 16 of him or his ewes: he walks at it watching it, trots
    in from 8. A smaller ram (the life kit's size) turns and trots off 24 blocks, looks back (`mood_alert`) and goes;
    one as big or bigger stands, and they spar (A) until the rival breaks off and gallops away. A rival seen off keeps
    away the rest of that day.
  - **His sons:** a young ram of his own herd who found no bachelor herd is seen off the same way once grown, and sets
    up alone 64 to 96 blocks away (his home where he stops), still looking for a bachelor herd within 160 to join.
  - **An empty herd:** a breeding herd with no grown ram (the crocodile took him, or later the lions) is taken by the
    biggest ram of the nearest bachelor herd within 160, who comes over and makes its home his; with none near, a
    grown son stays on as its ram. Births need a ram, so a herd never stops breeding for good.
- **C. The bachelors:**
  - **The visit:** once a day in the afternoon grazing (15:00 to 18:30) a bachelor herd's leader takes it to graze
    towards the nearest breeding herd within 200 blocks, stopping about 20 blocks from its nearest ewe; they graze there
    till its ram sees them off (B) or dusk, then go home. With herds 160 apart, about one rival a day for each herd ram
    near a bachelor herd (measured in D).
  - **Play sparring:** two rams of one herd (a bachelor herd's, or a breeding herd's young rams) grazing within 3 blocks
    of each other after the midday rest spar once that afternoon (meet, 1 or 2 pushes, part; no one runs).
  - The clash: a goat's horn sound at the clash and each shove (Minecraft's own; no new sound files).
- **D. The check:** game tests (`land`): the herding, a small rival fleeing, a big one sparring and losing, a grown son
  seen off and setting up alone, an empty herd taken, the bachelors' visit, play sparring after the rest. Films from
  three sides, frame by frame: the spar, the herding prod, the chase. A short soak (2 game days, a breeding herd and a
  bachelor herd 150 blocks apart: how often the ram sees off rivals and the bachelors spar; their tick cost). The `land`
  run.

**Left for later (my picks):** the herd ram always wins in step 3; a bigger bachelor beating him and taking his herd
belongs to the rut, with the seasons (the plan's "the rut waits for the seasons"), unless the user wants it now. No
hurt in any spar or fight. The roar (a clip Neon would make) and a "proud" posture wait for the rut too. The herd ram
keeps his spot round the lead ewe (no new rule for where he stands).

## Step 3, as built (2026-12-06, `claude/impala-rams-30de9c`)

- **A, the spar (offline, `tools/impala_spar.py`):** five duets from Neon's `horn_butt` and `spar_lock` into
  `duets/impala.json` (`tools/duets.py`): `impala_spar_1` and `_2` (play: 1 or 2 pushes, both stand at the end) and
  `impala_spar_lose_1` to `_3` (the herd ram's fights: 1 to 3 pushes, then the loser wheels right into a gallop). The two
  stand 50 px apart and 2.5 px to the side, so the horns cross past each other; `spar_lock`'s locked stretch is played
  once per push (every other one mirrored), the pair rocking 1.5 px; the last push of a fight is the loser's shove and
  the winner's drive back. `clip_check.py impala --duet 'impala_spar*'`: all five clean (horn in horn at most 0.5 px,
  the clash 0.59 px apart, planted feet, the ring, the seams). The page `references/impala_spar_viewer.html`, the
  artifact "Two Impala Rams Spar" (asked of the user; no answer yet when the step was built).
- **B, the herd ram (`animal/ImpalaRams`):** the herd ram is the biggest grown ram of a breeding herd (my pick: an
  age stops counting once grown, so "grown longest" could not be read; a herd holder is a prime big male). **Herding:**
  a ewe more than 12 from her lead ewe (not by a hidden fawn, at water, resting, running or nursing): he trots round to
  her far side (round her side, not through her), she sets off back at a trot and he tosses his horns after her rump,
  then follows her in; once every 30 s. **Added (my pick):** in a herd with a ram a far ewe walks back by herself instead
  of trotting (`ImpalaRams.walksBack`): before it, a ewe 21 blocks out was back in 5 s and the ram never got to her.
  **Seeing off:** a grown ram not of his herd within 16 of him or his ewes: he walks at it, trots from 8; one smaller
  trots 24 off, looks back and keeps away the rest of the day; one as big or bigger stands and they spar (1 push within
  0.02 of his size, 2 within 0.05, else 3; with no open flat ground for the duet, a horn toss and it trots off). **Sons:**
  a grown son is seen off the same way and sets up alone 64 to 96 blocks away (80 straight on first), a bachelor there.
  **An empty herd:** its lead ewe calls the biggest grown ram of the nearest bachelor herd within 160, who makes its home
  his. No hurt anywhere; the goat's ram knock at the clash and each shove.
- **C, the bachelors:** from 15:00 a bachelor herd's leader heads for a spot 14 blocks short of the nearest ewe of
  another herd within 200 (my pick, not the plan's 20: inside the herd ram's 16, so the visit ends in a see-off), at a
  trot in 16-block legs until 8 blocks from it, then grazing in; dusk finds it there, and the next morning it trots home
  (the same rule takes any herd leader farther than its 48-block home range back home at a trot). **Play spars:** two
  rams of one herd (not its herd ram) grazing within 3 blocks after 15:00 spar once each that afternoon (2 pushes grown,
  1 young).
- **D, the check:** 7 game tests in `land` (`ImpalaTests`, each in its own batch: their herds would join other tests'
  across the 63-block spacing): herding, a small rival trotting off, a bigger one sparring the three-push fight and
  galloping off, a son set up alone, an empty herd taken, the visit, the play spar. **Films**
  (`tools/film/impala_rams_frames.film`, three sides): the fight frozen on its first tick and stepped 2 ticks a picture,
  the loser's gallop, the chase, the herding and the toss a tick a picture; nothing in a block but a hoof 0.07 in one
  gallop picture. **Soak** (`stressImpalaRams`, run only when named, 2 days, a breeding herd and 4 bachelors 150 apart
  on a walled field): the bachelors home by noon, over by 16:30 to 18:00 within 13 to 19 blocks of a ewe, 1 to 3 seen
  off a day, each pair's play spar once a day, 1 or 2 herdings a day; 13 impala 0.24 to 0.26 ms a tick. Fits.
  **Found on the way:** the goals tick every other tick, so a clip's hit at an even tick was never seen (the herding
  never landed); a film's `fill` of more than 32,768 blocks is refused without a word (every animal stood in the ground);
  a test's clock covers only its own arena (`TestClock.movingOver` for a longer field).

## Requests for Neon (into `docs/HANDOFF.md` when their step comes)

- Step 2 (asked in `docs/HANDOFF.md` 2026-12-06): the fawn's `hide` (flat in the grass, chin on the ground, ears back)
  and `suckle` (a duet with its mother); fawn-size block moves (offered on the card).
- Step 3: none: Claude makes the spar duet from Neon's `horn_butt` and `spar_lock` (part A); Neon is asked only if they
  cannot be made to meet cleanly.
- Ideas for later: `allogroom`, two impala grooming each other's necks in turns (real and well known: they trade bout for
  bout); `browse`, head up into low branches and picking up fallen acacia pods (real impala browse in the dry season);
  the rut's roar.

## Ideas not in the steps (the user decides)

- **Middens:** a herd ram drops his dung at the same few spots in his range. Real fungus-growing termites carry
  herbivore dung down under sheets of soil; whether *Macrotermes* itself does, I would check before building, since the
  termites stay strictly real.
- Grooming as a show between herd mates (the `allogroom` duet above).
- Impala following baboons for the fruit they drop (when the baboons come).
