# The rock python hunts young warthogs (planned 2026-12-10)

The user, 2026-12-10: "Lets add the animations neon made for the eating baby and teen [warthogs] and lets add the
behaviors plan it out". Animals are fun first: every number here is my pick, inspired by the real rock python, no source
checking. The python's plan is `docs/plans/rock-python-game.md`, the warthog's `docs/plans/warthog-game.md`.

## Neon's two duets (taken 2026-12-10, `claude/python-eats-warthogs`)

Two animals playing one move on one stage, made offline by Neon (`tools/python_piglet_duet.py`,
`tools/python_teen_duet.py`), baked into `assets/antcolonies/duets/african_rock_python.json`:

| Duet | Python clip | Warthog clip | Made at | Length | Swallowed at |
|---|---|---|---|---|---|
| `python_eat_piglet` | `hunt_piglet_swallow` | `caught_by_python` (piglet look) | python 1.0, piglet 1.0 | 18 s | 15.0 s |
| `python_eat_warthog_teen` | `hunt_teen_swallow` | `caught_by_giant_python` (sow look) | python 1.25, sow 1.35 | 23 s | 19.1 s |

Each has six acts: the young walks across the waiting python's snout (the first 2 s), the strike and bite, the throw
and the coils with three or four squeezes, the young goes limp, the python lets go and finds its head with its tongue,
swallows it head first (the young gone at the swallow tick), then pushes it down with a wave, yawns and lies with a
swollen middle. Both start from the python's `idle` (stretched out) and the warthog's `idle`, and end in the python's
`idle`.

**Checked offline here:** `clip_check.py african_rock_python --duet` 0 flagged on both (no body through the other, both
clear of the ground, the young's hooves still while it walks, clean starts and ends); `duets.py --check` up to date;
`body_plan.py check` all OK; the build passes; the python and warthog game tests 23 of 23. The warthog's two clips
flag on their own (hooves off the ground while held in the jaws), which the duet check treats as correct.

**What was taken:** the five new python clips only (`hunt_piglet_swallow`, `hunt_teen_swallow` and Neon's new sleep
trio `sleep_in`, `sleep`, `sleep_out`), added to today's clip file; the warthog's `caught_by_giant_python`; the body
plans (the python's `sleeping` posture and `duets` section, the new `warthog_sow` plan); the duet table (its stamp
re-made, every row the same); Neon's makers and the two checker tools. **Left on `neon/studio` for now:** Neon's remake
of the python's other 21 clips (2026-12-03, approved with Neon). It changes the python already approved in the game (its
coil is now a wider loose oval with the chin on the outer rim, so the game's coiled eye spot and hit-box ring, measured on
today's coil, would need fitting again), and that can only be judged on film, which waits for the user. It passes the
offline check (0 of 26 clips, 0 changes flagged). Its own step when films are allowed.

**Nothing changes in play yet:** no game code plays the duets or the sleep clips.

## What a player sees (my picks)

- **At dusk by a warthog burrow.** From 16:00 a hungry python goes out (today's evening ambush). If a warthog family's
  burrow is within 112 blocks of it and the family has a young it can take (the sizes below), it does not pick a random
  ambush spot: it goes right by the burrow's way in, or to the family's way home from where they graze. It creeps the last
  stretch and lies out along the grass (`idle` on its rail, not coiled: the duet starts stretched out), its head to the
  path, nearly square to it (the duet's own angle, 108 degrees). Real rock pythons wait beside game trails and burrows. It
  waits until the family is home (about 18:30); nobody comes, and it tries again the next morning.
- **At dawn by the burrow (since 2026-12-21).** Still hungry, it goes to a sleeping family's burrow from 4:30, lies right
  by the way in, and takes a young one as the family comes out at 7:00. It gives up at 7:50.
- **The strike.** At 17:30 the family walks home. A young of the right size coming within 4 blocks of its start spot
  (the duet's piglet place, just off the python's snout) trots across the python's face, and the duet plays: the strike,
  the coils, the swallow. The rest of the family sees the python move and runs home (today's flight into the burrow); the
  sow looks back from the mouth (today's).
- **Unseen while still.** Today a warthog notices a python within 6 blocks. A python lying still (not moving for 2 s) is
  not seen at all (the real camouflage); it is seen again the moment it moves.
- **Full.** Swallowed, it lies on with its swollen middle. While it digests it does not hunt: it basks in the morning as
  now, and the rest of the day and night it sleeps curled in shade (Neon's `sleep_in`, `sleep`, `sleep_out`, the bun
  with its head tucked in). **3 days after a piglet, 6 after a teen** (my picks; real pythons go a week or more). The
  swelling goes down over those days (Neon's bulge from the clip's last frame, shrinking to nothing).
- **A player stepping in.** Hit while the duet plays, the python lets go (the duet's cut, as every duet) and flees (as
  today when hurt). Before the young went limp (the duet's `piglet_limp` and `teen_limp` beats) it runs home hurt; after,
  it dies where it lies. After the swallow there is nothing to save.
- **Who takes whom (the sizes).** A duet plays only when the two are within 12% of the proportion it was made at (the
  framework's rule). With the life files' sizes (worked out again 2026-12-21; a piglet comes out of the burrow at 2 days,
  is a teen at 4 and grown at 8):

| Python (share of 8 blocks) | Piglet duet takes | Teen duet takes |
|---|---|---|
| males 0.9 to 1.05 | the smaller piglets at 0.9, nearly all at 1.05 | teens of about 4 1/2 to 6 days |
| females 0.95 to 1.15 | most piglets | teens of about 4 1/2 to 7 days |
| river giants 1.25 to 1.5 | the biggest piglets, none past about 1.35 | teens of about 5 1/2 to 8 days |

  So the big snakes take the big young, by the duets' own proportions, with no rule of its own. Only the young are taken,
  never a grown sow or boar. **Accepted:** teens in their first half day or so (to about 5 days for the smallest) are too
  small for every grown python's teen swallow.

## How the numbers meet in play (the balancer's check)

- **Pythons are rare** (a cap of 1 round a player, was 2 till 2026-12-21; 48 blocks apart; giants one
  grown spawn in 15) and **warthog families one to about 110 blocks**, so most families
  have no python near; a python 48 blocks from a burrow is the usual case.
- **Young warthogs are short-lived today:** no warthog is born yet (the warthog plan's step 3). New land lays families
  with 2 to 4 piglets, who grow out of the piglet look in 4 days and are grown 4 days later, and none come after. So this
  hunt is seen in the first days of new land and then never again. **This is the one big call below.** **Answered
  2026-12-10 (the user: births first): warthog births built (`claude/warthog-births`); a family breeds about every 10
  days while under 8, so young of the python's sizes are about most of the time, and a python's meal makes room again.**
- **One meal and 3 to 6 days' rest** keeps a python from emptying a family: at most one young in 4 evenings, and only
  while the family still has one of its size.
- **The duets need flat open ground.** The framework plays a duet only where every block column inside its circle is flat
  at the stage's height and open two blocks up, with no other animal half the young's size in it. Neon set the circles at
  160 px (piglet) and 210 px (teen); the checker measures the bodies reaching only 99 px and 123 px. My pick: set them to
  the measured reach plus 4 px (104 and 127 px: a 13-block-wide circle for a piglet at size 1, about 20 for a teen with a
  giant), and measure on new land how often a family's way home has such a spot (step 4). If too few, the next fix is a
  footprint (only the columns the bodies really cover) for every duet, not a smaller circle. **Too few it was: since
  2026-12-21 the python's two swallows ask only for the ground under the bodies (the last section of "As built").**
- **The family in the circle:** the young's mother and siblings walk beside it. They make room (they run at the strike),
  so they do not stop the duet (the framework's `makesRoom`, as the spider's crowded catch).

## The Minecraft side

- **The stage is set on the python** (the mirror of today's `Stage.onB`, which sets it on the young for the cubs'
  ambushes): the python lies on its first spot, so its place and heading fix the stage, and the young's first spot and
  heading follow. The young is the one that walks to its spot: when it passes within 2 blocks it is steered onto it
  with its first heading (its own legs, as every duet's partners walk to their first spots), which is nearly its way home.
- **Swallowed whole:** the duet table's `consume_b` and `consume_tick` (Neon's new fields): at that tick the young is
  removed (no death, no drops) and the python plays on alone to its clip's end. The framework's player reads the field
  (a neutral socket; today a partner gone cuts the duet).
- **Its rail:** the python lies on its rail while it waits (`idle` is a rail clip); the duet clip is not, so the rail
  hands the body to the clip over its usual blend (as for the strike today). It creeps its last stretch straight so its
  laid body is near the clip's own S.
- **Asleep** is a coil-like doing (the body gathered round its spot, as the coils), its `sleeping` posture already in its
  body plan.
- **The bulge:** a scale on its middle bones read from the duet clip's last frame, shrinking with its digest days (client
  only). If the rail's drawing fights it, it waits.

## Steps

1. **The framework's duet sockets:** `consume_b` read and played (the young removed at its tick, the python on alone); a
   stage set on partner A; the python duets' circles set to the measured reach (and a note for Neon). Unit tests.
2. **The python's side:** hunger and digest days (saved); the ambush on a family's way home (the spot, the circle check,
   waiting stretched out till the family is home); the duet when its young reaches its spot; asleep while digesting (the
   sleep clips as doings); the bulge; `/antcolonies python hunt` to start one by hand.
3. **The warthog's side:** a still python unseen; a young steered onto its first spot; the cut's two ends (runs hurt,
   or dies after going limp).
4. **The check:** game tests in `land` (a python by a family's way takes a piglet walking home and is full; a giant takes
   a teen; a full python sleeps and does not hunt; hit before and after the limp; warthogs walk past a still python; no
   flat spot means today's ambush); a new-land soak counting how many ambushes find a spot and how many young are taken;
   film `tools/film/python_hunt_frames.film` written, waiting for the user's go.

## As built (2026-12-10, `claude/python-hunt`)

What the two sections of 2026-12-21 at the end changed is not repeated here: how far it senses a family, where it lies, the
flat ground it needs, its second hunt a day.

**Step 1, the framework's sockets (`Duets`):** a duet table's `consume_b` and `consume_tick` are read (`Duet.consumesB`,
`consumeTick`): at that tick A's player takes B out of the world (`discard`, no death, no drops) and plays on alone to the
clip's end (`Player.ate`). `Stage.onA` sets a stage on partner A where it lies (the mirror of `onB`). A dancer whose box is
not its model's root (the python's box is its head) says so with `Player.boxAhead`: its root is eased and placed, its box
put that far ahead along its heading. The python duets' circles are 104 and 127 px (were 160 and 210; the checker's
reach plus 4; a note for Neon in `docs/HANDOFF.md`). Unit tests in `DuetsTest` and `DuetTablesTest`.

**Step 2, the python (`animal/RockPythonHunt`, its goal between the warning and its day):**
- **Hungry** unless full; full 3 days after a piglet, 6 after a teen (`FullUntil` saved). From 16:00 to 18:30 a hungry
  python that has not hunted today looks every 5 s for a warthog family's burrow within 48 blocks with a young out of a
  size one of its duets takes (`duetFor`: the piglet look the piglet duet, the sow look, teens and grown sows, the teen
  duet; the duet's own 12% proportion; boars never).
- **The spot:** on the line from the family's leader to its burrow's way in, 5 to 14 blocks out (my pick, was 4 to 10:
  the circle, 6.5 blocks round at size 1, must not take in the trench), the line also tried turned 12 and 24 degrees
  each way; the first where the duet's whole circle is flat and open (`Duets.fits`, the family making room). The young's
  start spot on the line heading home (`Stage.onB`) fixes where the python lies and which way it faces.
- **Getting there:** a slither to a point its body's length behind its place, then a creep straight in (steered straight
  the last 1.6 blocks, at most 2 s); it gives up a spot it cannot reach (three a day at most). Lying there it tastes
  the air and lies still on its rail. The duet plays on the stage it planned (for another young than the planned one,
  set from the same planned lie, `Stage.onA`): where it really lies is within 0.8 blocks and a few degrees of it, and
  the duet eases it the last bit onto its first spot. (First built with the stage set again where it really lay: a
  python 13 degrees off its planned heading then took the burrow's spoil bank into the giant's bigger circle.)
- **The wait:** till 18:30 or till the family is all in, then it tries again at its next hunt. **A young of a size it takes
  within 4 blocks of its start spot** (my pick, was 2, then 3: young walk up to 2.4 off their mother's line) is drawn onto it
  (`WarthogGoals.LureGoal`: walks there, turns its way home) and the duet begins.
- **After:** played out, it lies on swollen (`FULL_PIGLET`, `FULL_TEEN`: the duet clip held on its last frame for its
  length), then rests; full, its evening and night are its midday's (`RockPythonMind.partFor`) and its shade rest is
  Neon's sleep (`SLEEP_IN`, `SLEEP`, `SLEEP_OUT`); it still basks in the mornings. Hit while it eats it lets go and flees
  (a meal after the swallow is kept).
- **`/antcolonies python hunt`** (hungry now, hunting at once at any hour, waiting till a young comes), **`python full
  <days>`**, **`python info`** (`command/PythonCommands`).
- **The bulge waits:** the python's body on the move and lying is drawn on its rail (`RailedBody`), which sets its bones'
  own scale, so a girth scale on them fights it. The swollen middle shows only while it lies on after the meal (the
  clip's last frame). Shrinking over the digest days needs the rail to take a girth a bone: its own step.

**Step 3, the warthog:** a python still 2 s or more (lying, tasting the air, coiled, asleep, lying on full) is not seen
(`WarthogEntity.danger`); moving, or from the strike on in a duet, it is. A warthog in a duet is placed by it and does
nothing of its own; cut before the duet's `piglet_limp` or `teen_limp` beat it gets away with 40% of its health gone and
runs; cut after, it dies where it lies (`death_down`).

**Step 4, the check:** `PythonHuntTests` (`land`, 7): a python by a family's way home takes a piglet walking home and is
full 3 days; a giant takes a teen and is full 6; a full python sleeps and never hunts; hit before and after the limp;
warthogs walk past a still python and see a moving one; broken ground on the way home and it keeps today's ambush. The
soak `tools/python_soak.sh [servers] [days]` (`watch/PythonSoak`): new land with warthog families, a python put down
by its own spawn rule near each of 4 families, the hunt's own tally each morning. Film `tools/film/python_hunt_frames.film`
written, waiting for the user's go.

### The soak's result (2026-12-10): the hunt almost never happens in new land (BUGS 643)

`tools/python_soak.sh 2 4`: 2 worlds, 6 pythons put down 17 to 26 blocks from 6 warthog families' burrows, 4 game
days each, 1.5 to 3.7 ms a tick, no crash or hang. The hunt's own count: **1 evening with a young of a python's size
near, 5 searches with no flat circle on the family's way home, 0 ambushes, 0 young taken.** The cause is sizes: the
piglet swallow is made for a size-1 python and a newborn piglet, but piglets come out of the burrow already 1.4 to 1.8
times a newborn's size, so only giants (1 grown python in 15) could take one; ordinary pythons (0.7 to 1.1) never can.
The game tests passed because they set a newborn out on the grass, which never happens in play. Waiting for the
user's call; my pick: piglets stay small as piglets (`teen_size` 0.45), then more swallow sizes from Neon for the
smaller pythons; then soak again and measure the flat-circle need. Fixed on the way: the hunt takes only young
warthogs (a giant fitted grown sows).

### The sizes changed, the second soak (2026-12-10): still 0 ambushes, the ground the cause

The user's call ("its for young and teen piglets those were the 2 the animations were made for"): both swallows must
be met in the world. The warthog's `teen_size` 0.68 to 0.42: piglets stay a newborn's size, teens do the growing. The
check `PythonHuntTests.everyYoungOutOfItsBurrowFitsSomePython` builds every young out of its burrow (both sexes,
smallest, middle and largest own size, every quarter day from 2 days to half a day before grown) and finds: piglets
out fit pythons about 0.82 to 1.29 (the piglet swallow), young teens the ordinary pythons 0.70 to 1.1 and older teens
the giants (the teen swallow); every ordinary python fits some young. The tests now use real ages (a piglet on its
first day out, an older teen for the giant). The creep to its place asks the route finder for the very block
(`RockPythonEntity.goToExactly`: Minecraft's own route stops up to 2 blocks short).

The second soak (3 worlds, 9 pythons, 6 game days): **1 evening with a young of a python's size near, 16 searches
with no flat circle on the family's way home (about 800 spots, none flat), 0 ambushes.** The size half is fixed; the
ground half is the plan's own assumption: Neon's swallow plays on a flat stage as wide as the python's whole body (13
blocks at size 1), and the ground by a burrow (by mud and water) steps every few blocks. On 2 worlds no python had a
fitting young near at dusk at all; the soak does not count why yet. Two fails on one starting idea: back to the user
with a new one (CLAUDE.md).

### It senses its prey (2026-12-21, the user's idea): the first piglet taken in new land

The user: "the real fix should be fixing the AI to know when there is actual prey to ambush". Measured first: round three
burrows, circles flat enough for the piglet swallow were 0, 9 and 49 in 100 within 15 blocks and 17, 38 and 63 at 35 to
45; and at 16:30 six of ten pythons were too far from the nearest family to notice it, most 70 to 100 blocks off. So now
(`RockPythonHunt`): it senses a family 112 blocks off (was 48), looks for a flat circle along the whole way home (was 5 to 14 blocks out),
takes one only if it can lie there before they come, looks again every half minute, moves when they would pass more than
3 blocks aside, and gives up when no young it can take is outside. A young one is drawn from 4 blocks (was 3).

The soak (`tools/python_soak.sh 5 3`, 15 pythons, 3 game days): 1 ambush, 1 strike, 1 piglet eaten; before, never one.
Still in the way: 137 searches found the family within 12 blocks of its burrow, 67 found no flat circle. More hunts would
need a strike that plays by the burrow's door, or on stepped ground.

### Pythons hunt more (2026-12-21, `claude/python-hunts-more`): bigger, by the burrow, twice a day

The user: 1 catch from 15 pythons in 3 days is wrong, about 10 of 15 is right, and fewer pythons are fine. Measured first:
on about 28 of 45 python-evenings no young warthog of a fitting size was in reach (of 13 grown pythons 5 were too small for
any piglet and 3 fitted only the smallest); on 8 there was prey but no usable flat spot, or the family was already at its
burrow. So now (the numbers are my picks):

- **Bigger grown pythons:** males 0.90 to 1.05 of the model (7.2 to 8.4 blocks, were 5.6 to 7.6), females 0.95 to 1.15 (7.6
  to 9.2, were 6.4 to 8.8). The giants are as they were, and a python already in a world keeps its size.
- **Flat ground only where the two bodies go.** `tools/duets.py` works out the half-block squares the bodies cover over the
  whole clip and writes them into the duet table (`"ground": "bodies"` in the body plan; read by `Duets.misfit`). At the
  sizes they were made at the piglet swallow needs about 65 flat blocks (its circle: 160), the teen's about 100 (230).
  Another big animal anywhere in the circle still stops it; the family makes room.
- **Right by the burrow** (`RockPythonHunt.doorSpot`): 2 to 3 blocks before the way in, where every young one passes. Tried
  first, and only while none of the family is out within 7 blocks to see it come; else a spot on the way home, as before.
- **A second hunt a day:** 4:30 to 7:50, only by the burrow, for the family coming out at 7:00. A meal still means 3 or 6
  days without hunting.
- **Fewer pythons:** at most 1 round a player (was 2).

The count (`tools/python_soak.sh 5 3`): 2026-12-21, 5 worlds, 3 game days: 9 of 12 pythons caught a piglet in the first run, 4 of 12 in the second (two babies and a giant among them), 5 of 12 in the third, cut short on day 3 (after it every spot was tried with the young facing any way): about half, against 1 of 15 before. In
the third run every python with a fitting young one in reach found a spot; the rest never had one in reach (not measured
why: likely piglets too big for them; the soak now notes every young one's size at 6:00). More prey for it (scrub hare,
impala fawn) is the next step, the user's with Neon.

Accepted: no grown python can take a young warthog in its first hours as a teen (0.14 to 0.81 days, 0.4 on average); it
grows through it, and a python still growing (0.55 to 0.90) can take it. Stretching the teen clip to cover it would leave
the bite a quarter of a block off the body.

## The scrub hare: "The Freeze" (made 2026-12-22, `claude/python-hare-64a1a8`; no game code yet)

The third duet, `python_eat_hare` (maker: `tools/python_hare_duet.py`, its poses: `tools/python_hare_kit.py`). Holding still is a hare's
one answer to fear, and the snake is better at it. Its clips: the python's `hunt_python_hare`, the hare's `caught_python_hare`. Made at
python 1.0 and hare 1.0, 16.2 s (the piglet's 18, the teen's 23). Every number is my pick. A first story, "The Lookout" (the hare hops up
on the snake, is tossed and caught), was dropped by the user as unrealistic and rare; it is in this branch's history (`a148b4af7`).

| Second | What happens | For the code: a sound |
|---|---|---|
| 0.3 to 1.0 | the hare hops in and turns its back to the python's snout | a soft landing |
| 1.5 to 2.3 | it feeds; the python's neck draws back a little | nibbling; the snake makes none |
| 2.4 | it looks up, chewing: the python is a log | |
| 3.2 to 4.0 | it feeds again; the neck draws back all the way | nibbling |
| 4.05 | one ear turns to the snake (the beat `ear_turns`) | something small in the grass |
| 4.2 to 5.45 | the hare looks up, drops flat, ears back, and freezes; so does the python (`freeze`) | silence, the wind too |
| 5.9 | one more bite | nibbling |
| 6.06, 6.16 | **the strike; the teeth are in** (`strike`, `bite`) | a hiss and a thud, a short squeak |
| 6.7 | dragged back, the coil is round it (`coil_shuts`) | the body on the grass |
| 7.12, 7.62, 8.22 | it kicks, stops, and the coil draws tighter (`squeeze`, three times) | scales on scales |
| 8.86 | **the hare is limp** (`hare_limp`) | |
| 9.26 to 9.84 | the coil loosens, the teeth let go (`lets_go`), the hare slumps to the ground | a soft slump |
| 10.86 | the head has gone round to its nose, tongue first; the first pull (`swallow_start`) | a wet click each pull, eight; two of them big (11.42, 12.44) |
| 13.55 | **swallowed: the hare is gone** (`swallow_complete`, `consume_tick` 271) | |
| 13.7 to 15.6 | the python turns out and lies straight; the lump runs down; one breath, the tongue | the body on the grass, a long breath |

**What the game code needs:**

- **When it starts.** A hungry python lies still in its `idle`, stretched out, and has not moved for 2 s (then nothing sees it, the
  rule the hunt already has). A grown scrub hare that is calm (idle or grazing, not fleeing) comes within about 3 blocks of the start
  spot. The python never goes to the hare: the hare comes to it.
- **Where each stands.** The hare starts one hop from the snout: 5.44 blocks ahead of the python's own middle point and 1.39 to its
  right, turned 126 degrees left of the python's heading (row 0 of `b` against row 0 of `a` in the duet table). It walks there by
  itself. The stage's middle is 1.6 blocks ahead of the python's, as in the warthog duets the python's place moves during the clip
  (`a`), and it ends 2.5 blocks ahead of where it began.
- **The ground.** Flat, dry, 95 half-block squares under the two bodies (the piglet's needs 167), all within 5.25 blocks of the stage's middle.
- **Sizes.** The hare hangs in the python's mouth and lies in its coil, so the python should be 0.9 to 1.1 of the model.
- **Broken off** (a player hits one of them, or the ground is changed): before `bite` the hare runs, and gets away; between `bite` and
  `hare_limp` the coil opens and it runs, hurt; after it, it drops dead there.
- **After it.** Both clips end in the python's `idle` with the lump in its middle, as the warthog duets do, so the same belly code
  takes over (the lump's place: 57 px back from the snout, 1.45 times as thick). A hare is a small meal: 1 day without hunting
  (a piglet 3).
- **Other hares** near by should sit up and freeze at the strike, then run.

## Later ideas (the user decides)

- Neon's remake of the python's 21 other clips, with its coil spots fitted and filmed.
- The night raid: a python down a warthog burrow for a sleeping piglet (real; a new duet in the tunnel, from Neon).
- Other prey (the round-up plan): an impala fawn or ewe at the water, a bullfrog (each a duet from Neon).
- Harried while full, it brings its meal up and flees (real).
- The sow charging the python to save her piglet before the coils close.
