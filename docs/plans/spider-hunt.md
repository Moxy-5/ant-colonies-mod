# The king baboon spider's hunt: it stalks the three insects and catches them (planned 2026-12-03)

The user, 2026-12-03: "I need to make a hunting and catching duet animation for the tarantula and the new insects and I
need it to look as good as possible ... I dont know what insects out of 3 it hunts or all 3 of them but lets just plan
it out". This is the tarantula plan's step 2 (`docs/plans/tarantula-and-prey-game.md`), planned in full.

**Rewritten the same day (the user: "filter out the realism to where it actually looks good in game ... in real life
crickets are way more abundant ... all spiders would starve if it just waited for one to come by").** The first version
had a real king baboon's hunt: it waits at its burrow for prey to walk into its legs. A real burrow has hundreds of insects
going past in a night; the game has a handful within a few blocks, so that spider would almost never catch anything and a
player would almost never see a hunt. So it now goes out and stalks (more a wolf spider's hunt than a king baboon's): the
look of the strike and the struggle stays the real one from the video, the way it finds prey is made for the game.
Animals are fun first: every number here is my pick.

Neon is out of usage, so Claude makes the clips, with the tools the eagle's swoop was made with (`tools/eagle_hare_duet.py`
is the pattern: one script makes both partners' clips, the hunter's grip solved onto the prey's posed body every frame).

**This plan is also the first try of the animation steps talked over the same day** (each animation made from a real
reference, key poses first, timing against the reference, the offline checks, every join, the game filmed at real speed
and frozen, the game beside the reference). After this hunt, the steps are trimmed to what helped and made a hard rule.

## Its prey: all three insects

Each is caught where it is busy or asleep at night, so each is met often enough to be seen:
- **The armored ground cricket: the everyday catch.** Out at night grazing; taken while it chews (`graze_chomp`). Built
  first and best.
- **The Picasso shield bug: caught and spat out.** Asleep under its plant at night; taken, it stinks, and the spider drops
  it, wipes its fangs on the ground and leaves shield bugs alone till the next night (it learns, one night long). Many real
  hunters reject stink bugs.
- **The sun beetle: caught though it tries to fly.** Asleep under its plant at night, where it cannot fly off (it scuttles
  at night, step 1): grabbed, it lifts its wing cases to take off and is pinned with them half open. Built last.

## The real strike (watched 2026-12-03)

Reference: "King baboon feeding video" (YouTube `TS42N5aGjeI`, a pet king baboon at its burrow on a soil mound, two house
crickets), stepped frame by frame in the browser (frames read by time; the strike at 59.5 to 59.8 s). One pet video with
house crickets, so more are looked for in part B (a stink bug dropped, a spider carrying prey, a hunting spider stalking).

- **The strike is very fast: under a quarter of a second (4 game ticks).** One frame the cricket is under its front legs,
  the next it is gone under the spider: the front legs and palps sweep in and clamp, the front of the body drops onto it,
  and the whole spider turns about 25 degrees toward it as it strikes. Barely any wind-up.
- **Then stillness.** Seconds of nothing: the spider sits over its prey, front legs drawn in round it, the prey hidden
  under its head.
- What the game takes from this: the tell is tiny (2 ticks at most), the strike 4 ticks, the hold long and still, the prey
  half hidden between the fangs and front legs (never inside the spider's body). The waiting for touch is not taken (the
  reason for the rewrite).
- **Second reference (watched 2026-12-03 for the catch):** "You've NEVER Seen A FEEDING Video Like This! Tarantulas in
  SLO-MO!" (YouTube `eMnMgC9PW44`, filmed at 240 frames a second and played at an eighth, so a video second is 2.5 game
  ticks: slow motion with a known factor does give real timing), 101.3 to 102.6 s: the front swings toward the cricket,
  the front legs and palps arch up and over it and close down round it like a cage, the head dropping onto it, about 1.5
  game ticks from still to closed; the body barely lifts and does not jump (the cricket was within reach).

**The catch as the user saw it (2026-12-03, after the first plan):** the user's own picture, "the tarantula prepares
readying its fangs going up than it jumps onto the insect sinking its fangs and pumping venom", is the catch now: lock on
(palps tap), a wind-up the player can see (front up, fangs out, still), a short pounce, the bite with the front legs as a
cage, the venom squeezes with the yellow blood, still, the lift. The fangs were made 1.5 times bigger for it (the user's
pick on `tools/fang_compare.py`'s page). Made by `tools/spider_cricket_duet.py`; its key poses page
`references/spider_catch_viewer.html` (`python tools/spider_cricket_duet.py page`).

**The carry as made (2026-12-03; the user: "taking it down into its burrow is perfect ... lets make the animation of the
spider carrying it and walking"):** `carry_hold` (2.4 s loop: the catch's last pose breathing, the palps shifting their
hold now and then) and `carry_walk` (Neon's walk at 12 spider px a second, 0.26 blocks a second against its walk's 0.31,
stride 0.92 s, 62 % of the time on the ground, under the carry's raised front, the palps holding). The cricket's carried
pose is the lift's end: its legs curled in as its own `death` clip curls them (`DANGLE_CURL` 0.8; hanging straight, its
feet reached the sand and it looked to be standing under the spider), 0.6 stage px clear of the ground. The game draws
it at the fang tips' middle, turned square across the spider (as the eagle draws its hare). Checked
(`python tools/spider_cricket_duet.py joins` and `carry`): the catch's last frame and the hold's first are the same (the
cricket 0.04 stage px apart), both loops close, the walk's planted feet hold (0.06 to 0.11 stage px a tick only on
touchdown ticks), only the near palp touching the cricket (its grip, as in the catch). **Left:** setting off from the
hold is a plain blend, as the game's clip change will be, and its feet skate for its few ticks (0.47 stage px a tick at
worst; its ordinary walk's start 0.28); two tries to lessen it made it worse or swung legs I through the cricket, so a
start whose feet stay put waits for the Motion Studio's starts and stops (C6), for every animal. No video of a
tarantula walking with prey was found, so the carry is the catch's own pose, not checked against a real one. **An idea
for later (the user's, not built):** a player keeping a captured spider as a pet in their Minecraft home, where it would
take its prey down into its burrow the same way.

## What a player sees

**Dusk at the burrow.** At 18:00 the spider climbs up its shaft and sits in the mouth (replanned after the user's look
at the burrow page: its body down the hole, only its front and front legs out on the silk; "The burrow life" below). By
day it is down in its chamber. Last night's chewed leftovers lie a block from the mouth (real tarantulas throw out the
ball of what they cannot eat).

**The search.** From 19:00, hungry (no catch yet tonight), it walks out within 12 blocks of its burrow, from plant patch to
plant patch (where insects feed and sleep), stopping a few seconds at each with its front legs raised and palps tapping,
feeling for prey (`sense`). Anything it may hunt within 6 blocks and it turns toward it in quick jerky pivots
(`sense_turn_left`, `sense_turn_right`, about 30 degrees each).

**The stalk.** It walks toward its prey till about 2.5 blocks off, then creeps (`creep`, low, slow, front legs feeling
ahead) and freezes whenever the prey moves (a cricket walking to its next plant): it creeps on once the prey is busy or
still again. A creeping spider is not noticed (below). If the prey goes past 6 blocks or is scared off by something else,
it turns to the next one or searches on. At 5:30 it goes home, caught or not.

**The catch (the duet `spider_take_cricket`, about 3.5 s), played where the cricket chews:**
- 0.00: the spider at its spot, the cricket chewing (its own `graze_chomp`: the seam).
- 0.00 to 0.10: the tell: the front legs lift a hair, the body sinks 1 px.
- 0.10 to 0.30: the strike: a short pounce, the body half a length forward, front legs and palps sweeping in to clamp,
  the front of the body dropping onto the cricket, fangs out and down into its back, the whole spider swinging toward it.
- 0.30 to 0.50: the cricket's long hind legs kick hard; the spider's front legs wrap tighter.
- 0.50 (beat `squirt`): yellow blood from the cricket's sides (its real defence, the step 1 particle); the spider's palps
  flinch, it holds on.
- 0.50 to 3.00: the kicks come slower and weaker (the venom), the spider still but for its breathing and palps working.
- 3.00 to 3.50: the cricket goes limp; the spider lifts its front a little, the prey hanging in its fangs. Ends in
  `carry_hold` (spider) and the cricket's death pose.

**The shield bug (the duet `spider_spit_bug`, about 3 s), played where it sleeps:** the same tell and strike; at 0.40
(beat `stink`) the bug's stink puff; the spider jerks its head up and drops it, backs off a step and wipes its fangs and
palps on the ground (`wipe_fangs`). The bug lands on its back, rights itself and scuttles off (then its stink hunker as
usual). The spider hunts on, and strikes at no shield bug till the next dusk.

**The sun beetle (the duet `spider_take_beetle`, about 3.5 s):** the same strike; the beetle's wing cases pop half open
as it tries to take off (beat `wings`), the spider's front legs pin them; it struggles, slower, and goes limp. Ends as the
cricket's catch.

**Home.** It walks home with its prey in its fangs (`carry_walk`), turns at the mouth and goes down head first
(`carry_down`, its crawl down a block's face carrying). It eats in the chamber out of sight and stays down the rest of the
night (one catch a night). At the next dusk it pushes the chewed ball out of the mouth (`push_out`): a new remains kind,
the bolus, a few bites, rotting in a day as all remains do. Armored crickets already go to remains within 8 blocks, so the
ball draws crickets near the burrow.

**It never starves:** hunger only sends it out each night. A spider that caught nothing goes out again the next dusk.

## The burrow life (replanned 2026-12-03 after the user's look at the burrow page)

The user, 2026-12-03, after the page: "yes it looks great but we need to make a proper animation for it in its burrow im
pretty sure tarantulas show agression at there burrows entrance they pop out lets plan it out before starting". So the
burrow gets its own life and its own clips: the spider sits **in** the mouth (not beside it, as the page drew it with
Neon's `burrow_crouch`), defends it, and pops out. Animals are fun first: real behaviour where it makes the game better,
every number my pick.

**The real thing (what is taken).** Burrowing tarantulas spend the day deep in the burrow and come up at dusk to sit just
inside the mouth, the front legs resting out on the rim and the silk, feeling for footsteps through the threads. King
baboons are among the most defensive of all: disturbed, they rear up with the front legs and palps high and the fangs out,
rasp loudly (their hiss, stridulation) and strike down hard; at a burrow the display comes up out of the hole. A tap on
the silk or the mouth (people tickle them out with a grass stem) brings one charging up and out at whatever made it, and
straight back in. Badly frightened, they drop down the hole rear first, fangs to the threat to the last, and come back up
later slowly, the front legs first.

**What a player sees.**
1. **By day:** down in its chamber; only the silk-ringed hole shows.
2. **Dusk (18:00):** it climbs up the shaft head first (`shaft_up`) and settles in the mouth (`mouth_sit`, a loop): its body
   down the hole tilted steeply up, the front of its head and its eyes at the rim, legs I and II spread out over the silk,
   legs III and IV braced on the shaft's walls, the palps resting on the rim. It can face any way in the hole.
3. **Feeling:** anything moving within 3 blocks that is not a threat (an insect, a bird) and it turns to face it in quick
   jerky twists in the hole (`mouth_turn_left`, `mouth_turn_right`, about 30 degrees each), then lifts a front leg and taps
   the silk toward it (`mouth_feel`). The reason is the footsteps: still things are not felt.
4. **The warning, it pops up:** a player (not crouching) or an animal 0.8 wide or more within 3 blocks (a crouching
   player 1.5, as today) and it surges up out of the hole into its rearing display on the rim (`mouth_pop`, about 6 ticks),
   its rear still over the hole, and holds it with its rasps (Neon's `threat_hold`, if its hind feet find the rim round the
   hole; else its own `mouth_threat_hold`). It turns about the hole to keep facing the threat, its rear staying over it.
   The threat past 5 blocks a second and it sinks back into its sit (`mouth_sink`, fangs folding, front legs coming down
   onto the silk).
5. **The strike, it pops out:** a survival player within its fang reach a second, anything stepping on the silk round
   the mouth, a tap on the silk (a player hitting a silk block, the grass stem's way) or a hit, and it lunges half out of
   the hole at it (`mouth_lunge`: out over the rim, front legs slamming down, the fangs striking, back into the sit or the
   display; a heart and 4 s of poison as its strike today), at most once every 2 s.
6. **The bolt:** hurt below half its health, or hurt by what it cannot reach (an arrow), and it drops down the hole rear
   first (`mouth_bolt`, about 5 ticks). It stays down till no threat has come within 5 blocks for 30 s, then comes back up
   slowly (`mouth_peek`: the front legs over the rim first, a pause, the head, then the sit).
7. **Woken by day:** a player or big animal standing within 1.5 blocks of the mouth by day for 2 s (crouching, at the
   mouth's edge) and it comes up the shaft fast (`shaft_up` played at twice its speed, its path with it) and pops up into
   its display, defending its burrow; gone, it backs down again (`shaft_back_down`).
8. **The night:** hungry at 19:00 it climbs out over the rim (`mouth_climb_out`) and searches (as above); with prey it goes
   down head first carrying (`carry_down`), eats in the chamber a minute out of sight, and comes back up to sit in the
   mouth the rest of the night, fed (it strikes and displays as ever, but hunts no more). Coming home from its search with
   nothing, it goes down head first from the rim (`shaft_down`), turns round in the chamber out of sight and comes back up
   to sit. At 5:30 it backs down from the sit into its chamber, rear first (`shaft_back_down`).
9. **Prey on the silk (with part C, once the catch duet is in the game):** hungry and sitting, an insect walking onto the
   silk round the mouth (the creeping rule means a sitting spider is never noticed, so insects do wander there) and it
   bursts out onto it (`mouth_burst`, ending in the catch duet's first pose at its spot), plays the catch, and carries it
   straight down. A bonus moment, not its main hunt (the bolus left by the mouth draws crickets near).

**The Minecraft side.**
- **The blocks, as the approved page:** `spider_burrow_mouth` (the grass layer's block with the 8 px opening, stepped
  corners, the silk rim on top and the silk lining inside drawn in its model; its collision the ring round the opening,
  so a player, 0.6 wide, stands over the 0.5 hole and nothing walking falls in), `spider_burrow_shaft` (the block under it,
  the same ring, open on one side into the chamber), the chamber of the warthogs' shadow air (`burrow_air`), and
  `spider_silk` on the 8 blocks round the mouth (flat on the ground, no collision, one of 8 ways round: a side or a corner;
  grass and flowers there give way to it; breaks to nothing). The models are written by the same maker as the page
  (`tools/spider_burrow_blocks.py`), so page and game draw the same pixels. The ring blocks let light through as the
  shadow air does (light 12 in the mouth, 9 below, 6 in the chamber, as the page), so the spider in the hole is lit as the
  page shows and not drawn black, as an animal inside a solid block would be.
- **Routes go round the mouth:** a guard block over the hole (invisible, no collision, its route type a wall: a block whose
  route type is "blocked" makes the space over it look walkable to Minecraft's route planner, so the guard must sit in the
  air over the mouth, not be the mouth; and two blocks tall, as built: a one-block guard was itself taken for ground, a
  cricket's route hopped onto it and over the hole, and nothing walking jumps two). Insects and animals walk round; a
  player can walk over.
- **In its burrow it rides fixed spots** (`animal/SpiderBurrow`, as the warthogs' `WarthogDen`): the chamber, the shaft's
  foot, the sit (any heading, turning about the hole's middle), the display spot (its rear over the hole, facing the
  threat, 0.46 blocks out from the hole's middle toward it), the rim outside (where it climbs out to). No collision and no
  falling while in it, no pushing; its box slimmed to what shows (in the sit about 0.4 wide and 0.12 high at the rim) so a
  player can hit what they see and nothing else. The moves between spots are clips whose path is baked by the clip maker,
  as the block moves' are (`step_up_1000`): `shaft_up` (chamber to sit, head first: it turns round in the chamber out of
  sight), `shaft_back_down` (sit to chamber, rear first), `shaft_down` and `carry_down` (rim outside to chamber, head
  first), `mouth_climb_out` (sit to rim outside), `mouth_bolt` (sit or display to the shaft's foot, rear first, fast),
  `mouth_peek` (shaft's foot to sit), `mouth_pop` (sit to display), `mouth_sink` (display to sit). From the display the
  strike is Neon's `threat_bite`; `mouth_lunge` is the strike from the sit.
- **Its burrow is remembered** (saved with it: the mouth's place and its state, so a spider unloaded halfway up its shaft
  comes back at the nearest spot). The offline check and the films' check read the ring's real shape (a foot through the
  ring is a fault, a foot in the opening is not). A spider from a spawn egg has none and lives as today (`burrow_crouch` at its home);
  `/antcolonies spider burrow` lays one at the player's feet with a spider in its chamber. A broken mouth or shaft ends the
  burrow, as does a block put over the mouth: the shadow air turns to air (as the warthogs'), the spider comes out and lives as one with none (digging a new
  one is part G).
- **Its watch while in the burrow:** every 4 ticks in the sit (as today), every 20 ticks down by day and only round the
  mouth (1.5 blocks): a burrow costs next to nothing by day.

**The clips (all new, made by Claude with the tools, a new `tools/spider_burrow_clips.py` on Neon's leg solver, the shaft's
walls and the ring as the ground the feet find):** `mouth_sit` (a 3 s loop, a leg now and then lifting and settling),
`mouth_feel` (0.8 s), `mouth_turn_left` and `_right` (0.3 s), `mouth_pop` (0.3 s), `mouth_sink` (0.5 s), `mouth_lunge`
(0.5 s, the strike at its tick 4), `mouth_bolt` (0.25 s), `mouth_peek` (3 s), `mouth_climb_out` (1.5 s), `shaft_up` and
`shaft_down` (2.5 s each), `shaft_back_down` (2 s), `carry_down` (2.5 s), `mouth_burst` (with part C). Each is checked at
the smallest and largest adult (0.75 and 1.1 of its size): the hole is the same for both, so a foot through a wall at
either is fixed by bending the leg, not by a second clip. Neon's `threat_hold` and `threat_bite` are
tried at the display spot first; a burrow version is made only where a foot falls into the hole. Every time above is a
start, set against the reference. Each clip goes through the animation steps (reference, key poses, timing, offline
checks with the burrow as its ground, every join, the game filmed frozen from three sides and at speed, beside the
reference); **the user sees the key poses of the sit, the pop up, the lunge and the bolt first** (a looks call, as the
catch's).

**References to read first (muted, frames by time, in the browser pane):** the king baboon at its burrow already watched
(`TS42N5aGjeI`) for the sit and the way in; then a burrowing tarantula sitting in its mouth at night, a defensive pop-out
strike from a burrow, a king baboon's display and hiss, and one coming back up after a fright (searched for in A2).

## The Minecraft side

- **The stalk and the strike reuse the lion cubs' sneak-up (no new duet start):** a duet whose prey starts busy and
  unaware is already played where the prey stands as it stands (`Duets.Stage.onB`), and only the hunter walks to its first
  spot. So the spider creeps to its spot (just short of its front legs' reach, beside or behind the prey) and the duet
  starts if the prey is still busy there. The first version's new start (the hunter waits, the prey yanked in) is dropped.
- **A creeping hunter is not noticed (one new rule, in the insects' shared alarm, `PreyInsect`):** an animal moving slower
  than 0.2 blocks a second, or standing still, does not set an insect off (the spider walks at 0.31, creeps at about 0.12;
  my picks). Players are counted as today (a crouching player already counts at half reach). It is a rule of the insects,
  not of the spider, so later hunters that creep (a mantis) use it as it is.
- **Sizes:** a duet fits two animals whose sizes are within 12% of the proportion it was made for. Adult spiders are 0.75
  to 1.1 and insects 0.9 to 1.1, so each duet is baked at three proportions (spider to prey 0.75, 0.95, 1.18; my pick; a
  change to `tools/duets.py`, species-neutral) and the game plays the nearest. Spiderlings do not hunt yet.
- **Under plants:** grass, ferns and dead bushes have no collision box, so the duet's arena check (flat ground, open air
  two blocks up) passes under them. A second insect right beside the prey blocks the duet (the arena's rule against a
  third animal in the ring): the spider waits or picks another.
- **The burrow:** its blocks, its fixed spots and its watch are in "The burrow life" above.
- **Carrying:** the prey stays a real entity, drawn in the spider's fangs in its `carried` pose (as the eagle draws its hare,
  `MartialEagleRenderer`), and is gone once the spider is down in its chamber.
- **Interruptions:** the spider hurt or a player within its display reach during a catch or a carry: the duet is cut, it
  drops the prey (alive if the struggle was not over, then it runs) and goes to its threat display as today. Its route home
  is planned by its own legs (the shared `MoveRider` and block moves of step 1).

## The new clips (made by Claude with the tools)

- Spider (the burrow's own in "The burrow life" above): `sense`, `sense_turn_left`, `sense_turn_right`, `creep`, `freeze` (if `creep`'s own still frame does not do),
  `duet_take_cricket`, `duet_spit_bug`, `duet_take_beetle` (its parts in the three duets), `carry_hold`, `carry_walk`,
  `carry_down`, `push_out`, `wipe_fangs`.
- Cricket: `duet_taken`. Shield bug: `duet_spat`, `right_itself`. Sun beetle: `duet_taken`.
- Remains: the bolus model (`tools/remains_models.py`), three stages as the others.

## Parts

Each animation part goes through the steps: **reference** (frames read and written down, timings in ticks), **key poses**
(a strip of the main poses beside the reference frames), **timing** (against the reference), **offline checks**
(`clip_check.py --duet`, `--switches`, `--pair`), **every join** (each clip it comes from and goes to), **the game**
(frozen three-side films and one at real speed, read as strips), **beside the reference**. The user sees the key poses of
the cricket catch (a looks call) and the finished films.

- **A. The burrow and its life** (replanned 2026-12-03, "The burrow life" above). *Done 2026-12-03:* the creeping rule
  (`PreyInsect.minds`, `SEEN_MOVING`; its walking-and-creeping test passes) and the burrow's look, approved by the user on
  its page (`tools/spider_burrow_preview.py`, the textures by `tools/spider_burrow_blocks.py`). Then:
  - **A1. The blocks and the command:** the mouth, shaft, silk and guard blocks from the page's maker, the chamber's
    shadow air, `/antcolonies spider burrow`; filmed beside the page (no spider yet). Tests (`land`): the burrow is laid
    as the page; a walking animal's route goes round the mouth; an insect walking past does not fall in; a broken mouth
    ends the burrow. *Done 2026-12-03:* `block/burrow/SpiderBurrow*Block`, `SpiderSilkBlock`, `SpiderBurrowRing`,
    `registry/SpiderBurrowBlocks`, `animal/SpiderBurrow`, `command/SpiderCommands`; the models and block states written by
    the page's maker (`python tools/spider_burrow_blocks.py`), held to the shapes by `SpiderBurrowModelsTest`; tests
    `SpiderBurrowTests` (`land`); film `tools/film/spider_burrow_look.film`: page and game match, but the mouth's walls are
    a little lighter in the game (Minecraft's smooth light takes the open air's 15 into the top of the walls; the page
    guessed a flat 0.62).
  - **A2. The day and the evening:** the references; `SpiderBurrow`'s spots; the clips `shaft_up`, `shaft_down`,
    `shaft_back_down`, `mouth_sit`, `mouth_turn_left` and `_right`, `mouth_feel`, `mouth_climb_out`; down by day, up at 18:00, out at 19:00
    hungry and the search (`sense` and its turns), home at 5:30. Tests: it comes up at dusk and goes down at dawn, it
    turns to an insect moving within 3 blocks, a spider unloaded in its shaft comes back right. Films. *The clips made
    offline and approved 2026-12-04 (going in, the fanned sit; the climb out on real rim footholds). The game part built
    2026-12-04:* the clips in the game file in the burrow's own frame with their place notes
    (`python tools/spider_burrow_clips.py game`), `animal/SpiderDen` (its day, its box on the body's middle, drawn from
    the hole's middle with its root never blended, saved where it was), `KingBaboonSpiderEntity.BurrowGoal` (the search
    from plant patch to patch, 4 s at each, for 3 game hours, then home facing the hole), the command puts a spider in
    the chamber; tests `SpiderBurrowTests` (up at dusk and down at dawn, out to search and home, saved in its shaft);
    film `tools/film/spider_den_frames.film`. *Left:* `mouth_turn_left`, `_right`, `mouth_feel` and its test (made
    offline first), `sense` and its turns (the search stands still at each patch till then), the clips checked at 0.75
    and 1.1 of its size.
  - **A3. The defence:** key poses of the pop up, the lunge and the bolt to the user first; the clips `mouth_pop`,
    `mouth_sink`, `mouth_lunge`, `mouth_bolt`, `mouth_peek` (and the display's burrow versions if needed); woken by day;
    the tap on the silk. Tests: a player walking up gets the display and one staying in reach the strike, the silk
    stepped on gets the lunge, hurt below half it bolts and peeks up after 30 s quiet, by day a player at the mouth brings
    it up. Films.
    *The user, 2026-12-04:* "a defensive posture at the nest hole where it bares its fangs up when something big walks
    near its hole": the warning ("The burrow life" 4) comes first, in four steps: A3.1 the warning (`mouth_pop`,
    `mouth_threat_hold` and its turns, `mouth_sink`), A3.2 the strike (`mouth_lunge`), A3.3 the dive (`mouth_bolt`,
    `mouth_peek`; also a buffalo or hippo right beside the hole), A3.4 woken by day. **The clips are Neon's to make**
    (the user, 2026-12-04), with A2's `mouth_turn_*` and `mouth_feel`, C's `mouth_burst` and the duets of D and E:
    `docs/handoff/king_baboon_spider_burrow.md`, the tools on `claude/neon-spider-kit`. Claude writes the game's part as
    they come.
    *Neon made two sets 2026-12-04 before running out of usage:* the burst trio (`mouth_burst_near`, `_mid`, `_far`,
    committed on `neon/studio`) and A3.1's warning (`mouth_pop` 0.35 s, `mouth_threat_hold` 1.4 s with `rasp_1` to `_3` at
    ticks 4, 14 and 24, `mouth_threat_turn_left` and `_right` 30 degrees about the hole's middle, `mouth_sink` 0.5 s; left
    uncommitted in Neon's folder). Both taken byte for byte onto `claude/spider-anims` and checked: nothing in the ground
    at 0.75, 1 and 1.1, every seam 0.000 degrees. The rest is Claude's: "The rest of the clips" below.
  - **With part C:** `carry_down`, eating in the chamber and back up fed, `mouth_burst` into the catch.
- **B. The stalk and the cricket catch, offline:** more references; `creep`; key poses to the user; both catch clips with
  the grip solved onto the cricket; the duet table with the three size bakes; the offline checks.
  *Done 2026-12-04:* `sense`, `sense_turn_left` and `_right` (30 degrees in 0.35 s, the heading in the clip's arc note) and
  `creep` (5.5 px a second, 0.12 blocks a second) by `tools/spider_hunt_clips.py`; the catch baked for the game by
  `tools/spider_cricket_duet.py game` at spider-to-cricket proportions 0.79, 1.0 and 1.2 (my pick, where the plan said 0.75,
  0.95 and 1.18: the approved look kept as the middle one), with `carry_hold`, `carry_walk` and the cricket's `in_fangs`; the
  duet table `duets/king_baboon_spider.json`. All 0 flagged offline. The key poses were the user's OK of 2026-12-03.
- **C. The catch in the game:** the spider's mind stalking and playing it, the carry home, the way down, eating out of
  sight, the bolus; films (`tools/film/spider_hunt_frames.film`, a cricket grazing in front of a burrow); tests: a grazing
  cricket within 6 blocks is stalked, taken and carried down, a fed spider stays down, the cut drops a live cricket, the
  bolus draws a cricket. In three steps (my split):
  - **C1. The stalk, the catch and the carry.** *Built 2026-12-04:* `animal/SpiderHunt` (feel within 6, the pivots, the
    walk in to 2.5, the creep, frozen while its prey moves, bending at most 1.5 degrees a tick and pivoting for more, the lead-in half a block behind the catch's first spot, round
    its prey, the catch on a cricket chewing or resting still), the catch played (the beats' sound and yellow blood, the
    cricket dying in its fangs at the end, cut short before `dead` it runs off alive), the cricket carried in its fangs
    (`client/KingBaboonSpiderRenderer` from `holds/king_baboon_spider.json`, the hang worked out offline), home and down
    with the burrow's own clips, eaten in the chamber at once for now, fed the rest of the night; with no burrow it eats
    standing at its home. Tests `SpiderHuntTests` (`land`); film `tools/film/spider_hunt_frames.film`.
  - **C2. Down and eating:** *Built 2026-12-04:* `carry_down` and `chamber_eat` made offline (`tools/spider_burrow_clips.py`; the cricket's body clear of the earth, its limp feelers and lower legs dragging at most 4.5 px round the corner onto the floor), played by the den (`SpiderDen.CARRY_DOWN`, `EAT`), eaten 50 s, up to sit fed; film `spider_hunt_frames.film`. As planned: `carry_down` (made offline from the carry, the cricket clear of the shaft's walls), the den
    playing it when carrying, eating a minute in the chamber, then up to sit in the mouth fed (it displays and strikes as
    ever but hunts no more), as "The burrow life" 8 says.
  - **C3. The bolus:** `push_out` at the next dusk, the bolus a new remains kind; a test that it draws a cricket. *Built
    2026-12-04:* the bolus a remains kind (`RemainsEntity.Kind.BOLUS`, 3 bites, its own small box; four looks by
    `tools/remains_models.py game`: a wet dark ball with a shin and a feeler sticking out and silk over it, crumbled,
    broken, dry husk bits), made at the spider's own size; held in its jaws from its meal's end (drawn by
    `client/KingBaboonSpiderRenderer` at the fang tips, upright), and pushed out as soon as it is up, not at the next dusk
    (my pick: a player watching sees it; a meal ending after 5:30 is pushed out at the next dusk all the same): `push_out`
    made offline (`tools/spider_burrow_clips.py`; from the sit it leans out 8 px, the ball pushed over the silk ahead of its
    jaws, palps either side, fangs open at 1.55 s, a last shove, back to the sit; 3 s, feet on the sit's holds within 0.9 px,
    no part in the ground), the ball left at its "drop" mark (the framework's new neutral clip note `mark`,
    `Clips.mark`) on the silk 0.4 blocks out; with no burrow it is left at its jaws where it ate. Crickets now take a bite
    of remains at each meal there (they stood at them and took nothing); the monitor and crabs leave a bolus alone. Tests
    `SpiderHuntTests` (`aBolusDrawsACricket`, the bolus checked in the hunt and the no-burrow tests); film
    `spider_hunt_frames.film` (the way up and the push).
- **D. The shield bug spat out:** its references, clips, duet, the one-night memory, films and tests.
- **E. The sun beetle caught:** its clips, duet, films and tests.
- **F. The check:** `verify_animal.py` on the four, the films beside the references, a soak of a few nights with spiders
  and insects; the animation steps trimmed and written as a hard rule.
- **G. Later:** digging the burrow (`dig_bulldoze`), burrows with new land and the insects spawning by themselves (the
  tarantula plan's step 3). *Planned 2026-12-05 (but the digging): `docs/plans/spiders-in-the-world.md`, which takes in
  part F's soak.* *The digging planned the same day: `docs/plans/spider-dig.md`.*

## The rest of the clips: the order and how each is made (planned 2026-12-04)

The user, 2026-12-04: "I've run out of usage on antigravity but I was able to make 2 of the hardest animations ... lets
plan out the rest of the animation what we should start with while also thinking about the best steps to maximize the
quality". Neon is out, so Claude makes the rest with Neon's makers (`tools/spider_burrow_clips.py`,
`tools/spider_cricket_duet.py`) on its own branch; a clip made here is struck off Neon's card.

**Left to make:** `mouth_turn_left`, `_right` and `mouth_feel` (A2), `mouth_lunge` (A3.2), `mouth_bolt` and `mouth_peek`
(A3.3), the shield bug's duet with `wipe_fangs` and `right_itself` (D), the sun beetle's duet with its `in_fangs` (E).
The game's part is not written for any of them, nor for Neon's two sets.

**The order (the user, 2026-12-04: "lets make all the animations before putting them into the game"):** every clip
made and checked offline first, shown on "The Spider at Home" page, then all of them into the game in one step. (My first
order put Neon's warning into the game first, to see what the making misses in the real game; the risk of waiting is
small, since every burrow clip is checked against the burrow's real blocks offline and the looks faults so far showed on
the page.)
1. **The sit's turns and the tap** (`mouth_turn_left`, `_right`, `mouth_feel`). Today the sit faces only the burrow's way
   (legs I to III on the silk, legs IV gripping the hole's side walls 3 px down). The mouth repeats every quarter turn and
   mirrors, so sits made at 0, 30 and 60 degrees, turned by quarters, give every heading in 30-degree steps (the same
   grid as Neon's display turns): the fewest turned sits and turns that do it, worked out in the step, then `mouth_feel`
   at each.
   *Built 2026-12-04 (offline; into the game at step 5):* three sits, `mouth_sit`, `mouth_sit_30` and `mouth_sit_60` (the
   approved sit turned about the hole's middle; a foot whose turned hold falls over the hole moved to the nearest ground
   it stands on at every size, legs IV regripping the nearest wall hold), each turned by quarters (the place note's yaw)
   for all 12 headings; six twists of 30 degrees in 0.35 s, `mouth_turn_left` (0 to -30), `_left_30` (-30 to -60),
   `_left_60` (-60 to -90), `mouth_turn_right` (0 to +30), `_right_30` (-30 to 0), `_right_60` (-60 to -30); and the tap
   at each sit, `mouth_feel`, `_30`, `_60` (0.8 s, a front leg lifts and taps the silk twice). **The twist is a ripple (the
   user's pick, 2026-12-04):** each side's legs step one after another the way the feet travel, legs paired across the
   body (IV of the leading side first, then III, II and the far I, then I, the far II and III, the far IV last), the body
   turning as the feet land (`SitTurn.yaw_at`: the mean of the swings' progress). Alternating fours, tried three times
   first, brought legs II and III within 2.6 degrees of each other mid-twist. Checked: the 18 joins 0.000; planted feet
   within 1.5 px of their holds (legs IV on the walls; the approved sit 1.08); the fastest joint 65 degrees in 0.05 s
   (leg IV's tibia folding round the mouth's corner from the side wall to the end wall, out of sight in the hole); nothing
   in the mouth's earth. **Left (A2's size leftover, as the approved sit):** at 0.75 a leg IV up to 5.0 px off its wall
   hold (the sit 3.2), at 1.1 one 2.0 px into the earth (the sit 1.4). On the page: "Twists and taps" (BUGS 578: the
   shared viewer drew the root's swing across the wrong way; worked round on the page).
2. **The strike and the dive** (`mouth_lunge` from the sit and from the display, its `strike` mark at the fang tips about
   tick 4; `mouth_bolt` rear first from both; `mouth_peek` back up). Key poses of the lunge and the bolt to the user on
   one page first (the step's only ask).
   *Made 2026-12-04 (offline; into the game at step 5; its key poses approved by the user on "The Spider at Home": "They look great"):*
   the strike from each sit, `mouth_lunge`, `_30`, `_60` (0.5 s: a dip, thrown 10 px out over the rim nose down, legs I
   and II slammed onto holds round what it strikes, the fangs opened wide then stabbing down and back at tick 4, legs III
   and IV braced in the mouth, back to the sit), its `strike` mark at the fang tips (0.45 blocks ahead of the hole's
   middle, 1.7 px over the silk); the strike from Neon's warning, `mouth_threat_lunge` (0.55 s, the reared body dropped
   forward over the rim and back up into the warning, its strike 0.36 blocks out); the dive, `mouth_bolt` from each
   heading 0 to 150 degrees (`_30` to `_150`, turned half round for the other six) and `mouth_threat_bolt` from the
   warning (7 ticks: rear first, the legs letting go back to front and riding down onto the shaft's side walls); the
   peek, `mouth_peek` (13.7 s: up slowly to its jaws 8 px under the rim, legs I reaching onto the lip one then the other
   and tapping the silk, a 1.9 s wait, then the rest of the way and each leg stepped into the sit). **Changed from the
   plan (my picks):** the shaft's lower block opens on its chamber side, so it hides facing the burrow's way or the
   opposite, never sideways: a dive from a turned sit twists square (at most 90 degrees, in the mouth's block, its front
   legs letting go as the twist starts); it hides a block down (its jaws a block under the rim, its abdomen 6 px off the
   chamber's floor), not deeper. Checked between the keys, every 1/160 s (the quick clips now 80 keys a second: at 40 a
   leg's last joint dipped 3 px into the wall between two keys): nothing in the earth, planted feet within 1.1 px, all
   23 joins exact. The dives from turned sits end with a thigh written another way than the peek begins (the same turn:
   the twists before them passed it near straight up, where its numbers drift; a switch forced inside the dive flicked
   a thigh 26 to 180 degrees for a frame), so **step 5 hands a clip that has played to its end to the next with no
   blend** (every such join is the same pose). Left at sizes: the strikes at 0.75 a leg II 1.6 px into the earth, at
   1.1 a leg IV 3.0 px into the mouth's wall (the sit's own 1.4 and 2.0); the dive and the peek not measured at sizes
   (as the shaft's other clips). Also for step 5: the pop and sink only at the burrow's heading, the bursts only from
   the straight sit; dawn while it hides (the peek, then `shaft_back_down`).
3. **The shield bug spat out** (part D: the duet at its three proportions, `wipe_fangs`, `right_itself`), made from the
   cricket's catch. Key poses of the stink jerk to the user.
   *Made 2026-12-04 (offline; into the game at step 5; `tools/spider_spit_bug.py`, its page
   `references/spider_spit_viewer.html`, the artifact "The Spider Spits Out a Shield Bug"; the user picked "Flung over"
   on the key poses):* the clip map: spider creep / idle → `duet_spit_bug` → `wipe_fangs` → idle; bug idle (asleep under
   its plant) → `duet_spat` → `right_itself` → `walk_fast` (its scuttle, then its usual `stink_hunker`). The references
   (muted, frame by frame, real speed): a jumping spider letting a brown marmorated stink bug go after its spray and
   backing off about 3 of its lengths in 1.2 s (YouTube `syL9dwfvI1k`, 44 to 50 s; the moment of letting go is cut); a
   crevice spider holding a green stink bug 2 s and letting it walk off (`2btRjdh-IzI`); a stink bug on its back on a
   smooth desk flailing half a minute without righting (`yag1TPImXn8`: it needs a grip, so in the game a leg reaches down
   past its edge). No video of the drop itself was found. The duet (2.6 s, 80 keys a second): the catch's own tell,
   wind-up and pounce to the bite at 1.00 (not 0.40 as first planned: the approved catch bites at 1.00), the bug's 2-tick
   tell (its scrabbling legs and thrashing antennae stop dead; a press down was tried first and put its knees into its body twice), beat `stink` at 1.40, the spider's palps flinching a tick
   later, the jerk (3 ticks: front thrown 30 degrees up and 2.6 px back, overshooting 15 % and settling by 1.80, the
   fangs flung wide, the palps and abdomen a tick behind), the bug carried up on the fang tips and let go at 1.50
   (`let_go`), flung over in a little arc turning half round (my pick, so its roll carries it on away), on its back at
   1.80 (`on_its_back`) and rocking; the spider's step back (6 px, its walk's two sets of four, each foot straight from
   hold to hold over 0.34 s, its walk's swing), the fangs folding last (2.20 to 2.55), ending in its idle pose.
   `wipe_fangs` (2 s): the front lowered, the jaws wiped left and right on the sand twice, the palps rubbing the fangs
   (their lift solved each frame to clear the sand by 0.2 px: two guesses left a palp 3.4 and 2.2 px in it).
   `right_itself` (1.1 s): two harder rocks, a lean onto its right edge, the right legs swinging down past the shield's
   edge and pushing as it rolls over that edge (its middle travels 12 bug px, `KX`), nearly upright every foot set down
   on its standing hold from above, ending in `walk_fast`'s first pose; the roll goes to -180 in the air and back to 0
   the other way, so no key reads 360 for 0. **Rethought once (the two-fails rule):** two ideas that planted the right
   feet on the sand through the roll (on their standing holds, then where they touch) flipped legs through their hips
   (680 to 1100 degrees a tick): the shared six-leg solver works only near upright, so in the roll the legs move in the
   bug's own frame and the bug is lifted so no foot goes into the sand. Baked at the catch's three sizes
   (`duet_spit_bug`, `_small`, `_big`; the bug's `duet_spat` likewise), the duet table `spider_spit_bug` (`_small`,
   `_big`; entry `creep` and `idle`, exit `wipe_fangs` and `right_itself`). Checked at all three sizes: `clip_check --duet` 0 flagged (planted feet 0.00 px, seams clean, bodies cut at most 0.1 px), `clip_check --switches` 0 of 8 clips flagged (legs I reared on purpose in the jerk, the plan's `feet_up_ok` `duet_spit_bug*`), every join 0.000 degrees but creep into the duet (29.9, the approved catch's own), the spider's lowest point -0.02 px (the abdomen kept 0.2 px over the sand, worked out each tick, `_abd_clear`), the bug's -0.12 px; the fangs leave the bug touching it 0.1 px for a tick at the small size. Fixed in the checks: the palps snapping at the bite (eased in, `PALP_IN`), legs I slammed down (`CAGE_IN`), the bug stopping dead at the let-go (it keeps the fangs' speed, `_carry_on`); the bug's tell changed from a press down (its knees into its body, two tries) to a sudden stillness. The moving version approved by the user 2026-12-04 ("Looks right").
4. **The sun beetle caught** (part E: the duet, its `in_fangs` and `holds` entry). Key poses of its half-open wing cases
   pinned to the user.
   *Made 2026-12-04 (offline; into the game at step 5; `tools/spider_take_beetle.py`, its page
   `references/spider_beetle_viewer.html`, the artifact "The Spider Takes a Sun Beetle"; the user picked "Only the far
   one" on the key poses, and approved the moving version: "Looks good"):* the clip map: spider creep / idle →
   `duet_take_beetle` → `carry_hold` (then the cricket's `carry_walk` and `carry_down`); beetle idle (asleep under its
   plant) → `duet_taken` → `in_fangs` (drawn at the fang tips from the holds file, as the cricket). The references (muted,
   by time): a dung beetle taking off in slow motion (YouTube `y2owjAJ5hho`, 6.0 to 9.2 s, read as 8 times slowed: it
   braces, the cases rise in about 4 game ticks, the hind wings slide out from under their edges as they rise); pet
   tarantulas holding June beetles (`ZujIculhNps`, `IeVmUj3_4Cc`: held under jaws and front legs, legs waving, never
   free). No video of a spider pinning a beetle's cases was found: the pin is made at the real strike's speed. The duet
   (4.4 s, 80 keys a second): the cricket catch's own tell, wind-up, pounce and bite at 1.00, unchanged; the beetle wakes
   at 0.55 (head up, antennae fanned); its tell (2 ticks, braced, nose up); beat `wings` at 1.20, the far (right) wing
   case popping past half open (overshooting 22 %) with its hind wing sliding out and buzzing; the spider's palps flinch
   a tick later, legs I rise and slam down onto the case (3 ticks, quickest at the end, beat `pin` at 1.40), pressing it
   past half open, settling half open (30, 16, 6 degrees, my pick) by 1.60, the body jolting and the abdomen a tick
   behind; four buzzing bursts, each weaker and shorter (1.45, 1.95, 2.40, 2.72 s), its feet scrabbling less; the wing
   folding back 2.90 to 3.30 and the case sagging ajar; limp (`dead`), its legs curling; the catch's own lift into
   `carry_hold`. The near-and-far-cases version is kept in the maker (`BEETLE_PIN=both`), not baked. Baked at the
   catch's three sizes (`duet_take_beetle`, `_small`, `_big`; the beetle's `duet_taken` likewise), the duet table
   `spider_take_beetle` (entry `creep` and `idle`, exit `carry_hold` and `in_fangs`), the holds entry `prey.sun_beetle`
   (from the carry pose itself). Checked at all three sizes, every 1/160 s: every join 0.000 degrees but creep into the
   duet (29.9, the approved catch's own); the duet ends exactly on `carry_hold` at every size (the cricket's own catch
   does not at `_small` and `_big`: 8.2 and 5.4 degrees off, **BUGS 580**; this one takes the size-1 lift's ending, `_approved`);
   the spider's lowest point -0.01 px, its held feet within 0.33 px of their holds; the two cut each other at most 0.17
   stage px (a palp on the case); `clip_check --switches` 0 of 3 (spider) and 0 of 4 (beetle) flagged; `clip_check
   --duet`: planted feet 0.00 and 0.03 px, ground clean, one seam flag left on purpose, `duet_taken_big -> in_fangs`
   "blend jump 3.0 px (body)": the duet carries the beetle on its root (lifted 15 beetle px at the big size) and
   `in_fangs` has none, but in the game the held beetle is drawn from the holds file, not blended, as the cricket.
   Fixed in the checks: a palp 0.32 px into the sand at the big size (its lift solved each frame about its own bend,
   `_palps_clear`; a first try turned the wrong axis and flipped 60 degrees between keys), the spider sitting low on the
   case (bite raised 6.6 to 7.4 px), the limp beetle floating 1.7 px (sunk by its lowest point), the wing tip popping 4
   px in 1/80 s (the burst's ease-in 0.04 to 0.08 s).
5. **All of it into the game at once.** `SpiderDen` plays every burrow clip for its reason: the warning (a walking player,
   or an animal 0.8 wide or more, within 3 blocks, a crouching player 1.5: `mouth_pop`, `mouth_threat_hold` with the hiss
   on each rasp mark, turning 30 degrees at a time to keep facing it, the clips' place notes turned by the den's heading;
   past 5 blocks it sinks); the turns and the tap at an insect moving within 3 blocks (never a still one); hungry, an
   insect on the silk faced and burst onto (Neon's trio, the nearest) into the catch; the lunge, the bolt and the peek as
   A3.2 to A3.4 (the tap on the silk, a foot on it, hurt below half, a buffalo or hippo beside the hole, woken by day with
   `shaft_up` at twice its speed); the shield bug's and sun beetle's hunts with the one-night memory. Tests (`land`) and
   films, frozen from three sides and at real speed. A full test run.
   *Built 2026-12-05 (`claude/spider-take-beetle`; the films wait for the user's go: "save the films for when I give the
   go ahead but still build it all out in game"):* `SpiderDen` plays every burrow clip for its reason, first come first
   in the mouth. **Dive:** hurt below half, or hit by what it cannot reach, or a buffalo or hippo within 3 blocks (a new
   entity tag, `heavy_tread`: my pick in place of a width, as a buffalo cow is narrower than a bull and a lion's soft
   pads should not count) → the dive made from its heading (`mouth_bolt` to `_150`; from the display
   `mouth_threat_bolt`, after turning to the burrow's way or its opposite, where the shaft opens), hiding till nothing
   has come within 5 blocks for 30 s, then `mouth_peek`. **Strike:** a tap on the silk (a player hitting the threads,
   `SpiderSilkBlock.attack`), anything not a small creature standing on it, a survival player within its fangs' reach
   1 s, a hit within it → twisted to face it, `mouth_lunge` (`_30`, `_60`, turned; from the display
   `mouth_threat_lunge`): what is within 0.45 blocks of its strike mark (my pick) takes a heart times its size, a player
   4 s of poison; at most once every 2 s. **Display:** a player or an animal 0.8 wide or more within 3 blocks (crouching
   1.5) → from a quarter heading (twisted there first: the mouth repeats every quarter turn, my pick where the plan said
   the burrow's heading only) `mouth_pop`, `mouth_threat_hold` rasping on its three marks, turning 30 degrees at a time
   to face it, `mouth_sink` at a quarter once it has been past 5 blocks 1 s. **Feel:** an insect moving within 3 blocks
   (never a still one) → twisted round to it, `mouth_feel` toward it, at most once every 3 s. **Woken by day:** one
   standing within 1.5 blocks of the mouth 2 s → `shaft_up` at twice its pace, then all the above; gone, it twists back
   and backs down. **Its heading:** each clip's own place note carries its heading, and a clip is played turned about
   the hole's middle by what the last one left (`SpiderDen.set`, `rot`; no table of headings); its box rides the turned
   body's middle and faces the turned heading; the burrow's frame had the clips' x on the spider's right (GeckoLib draws
   it on the left; the turned clips are the first to move across: fixed, `SpiderDen.world`). **The hand-on:** a burrow
   clip played to its end hands on with a 1-tick blend (GeckoLib's least: none divides by nothing), every other change
   with the usual 4 (`SmallCreature.ownBlend`); the duets keep their 4. **The catches:** the shield bug's has no `dead`
   beat, so at its end the bug, alive, rights itself (`right_itself`) and runs, and the spider wipes its fangs
   (`wipe_fangs`) and strikes at no shield bug till the next dusk (`KingBaboonSpiderEntity.shuns`); the sun beetle is
   carried and eaten as the cricket (its `in_fangs` hold). Sounds (Minecraft's own, my picks): the spider's hiss pitched
   up on each rasp, its step on a strike, a silverfish's hiss on the bug's stink, a bee's angry buzz on the beetle's
   wings. Tests (`land`): eight new, `SpiderBurrowTests` (the feel and every sit's box and heading, the display and its
   strike, a foot on the silk and a tap, the dive and the peek, the buffalo, woken by day) and `SpiderHuntTests` (the
   shield bug spat out and the night's memory, the sun beetle). **Not built: the burst** (Neon's `mouth_burst_near`,
   `_mid`, `_far` onto an insect on the silk, into the catch): the catch is staged on open ground (`Duets.fits` wants
   full block tops and two open blocks round its stage, which the mouth and its guard are not) and its first spot must
   be within 0.2 blocks of where the burst ends. A real burrowing tarantula seizes prey at its mouth and pulls it down
   the hole, so my pick is a new short duet made for the mouth (burst, bite, drag down), not the open-ground catch: a
   step of its own, the user's call. Till then an insect on the silk gets the tap, and from 19:00 the spider hunts it
   on the ground. Dawn while it hides: it peeks first, then backs down, as planned.
   *Filmed 2026-12-05 (the user's go: "do the films my game is done"):* `tools/film/spider_mouth_frames.film` (the sit,
   the twist and tap at a walking cricket, the display at a pig with its turns and hold, the strike from the display,
   the sink, a chicken struck from the sit, the dive at a buffalo, the peek, woken at noon up the shaft fast, the pop)
   and `spider_catches_frames.film` (the shield bug taken, spat out flung over, righting itself, the fangs wiped; the sun
   beetle taken with its wing case pinned, carried), frozen and stepped from three to five sides, and at real speed
   from the recording (`tools/replay_video.py`: the display, the strikes and the dive, the peek, woken by day). All read as made
   offline. Found and fixed by them: the film's camera, a spectator a block off, held the shield bug's catch a minute
   (`Duets.fits` now leaves spectators out of a duet's ring); a buffalo 1.9 blocks off got the display, not the dive
   (the heavy tread now counts within the display's own reach, 3 blocks, my pick: one reach for both); a test too strict
   at size 0.75 (BUGS 584). Left: the dive's first two ticks drawn 5 to 8 px low at the front, legs II into the lip
   (BUGS 585, small); the clips jump at the time packet in frozen films (BUGS 432, the same as every animal's); a buffalo
   shows the dive about 0.3 s after it comes (the client's 2 ticks and the 4-tick blend).
   **The user's call on prey at the mouth (2026-12-05, BUGS 589, `claude/spider-strike-prey`):** "strike and drag down",
   in place of the burst: sitting, fed or not, prey within its fangs' reach of the mouth (0.75 blocks at size 1) gets
   the twist and `mouth_lunge`, is seized dead in its jaws at the strike mark, dragged down rear first
   (`shaft_back_down`) and eaten in the chamber lying as it rests (out of sight); an insect walking on its silk wakes
   it by day, and it stays up for prey stirring within 3 blocks for 30 s; a shield bug struck there stinks, is let go
   and its kind left alone tonight. Out of its burrow, or with none, it now hunts at any hour, fed or not. Neon's burst
   trio stays unused (an insect further out on the silk gets the tap, and is struck once it comes near).
   **A spider with no burrow searches at night (2026-12-05, `claude/spider-night-search`, the user: "Yes, night search"):**
   from 19:00, hungry, round its home as one with a burrow round its mouth (one shared `Search`), then home to lie low.
6. **The check** (part F), and the steps below trimmed into a hard rule.

**How each clip is made, for its best look** (the animation steps first tried on this spider, with what helped):
- **The clip map first.** Every new clip written as from → to before it is made, each join a seam the checks hold to
  0.000 degrees (Neon's sets join sit → pop → hold ⇄ turns → sink → sit; the pop and sink only at the burrow's heading).
- **A real reference**, read frame by frame by time (muted, in the browser pane), its timing written in ticks: a
  burrowing tarantula's pop-out strike and its drop down the hole, a spider dropping a stink bug, a beetle grabbed.
- **The footholds before the motion:** where each foot plants and when it moves, each leg its own lane, steps straight
  from hold to hold at its own walk's pace (what fixed the jerky shaft moves and the climb out, 2026-12-04).
- **The fast moves** (the pop, the lunge, the bolt, the strikes, 5 to 10 ticks): a tell of 2 ticks at most (the real
  strike's), an overshoot and settle, the palps and abdomen trailing a tick behind the body, the fangs last to fold; and a
  sound on every mark (the hiss on the rasps, a hit on the strike), so a quarter-second move reads.
- **Key poses only for the looks calls**, one page a step, two versions side by side where there is a real choice (as
  the fanned sit was picked).
- **The offline checks:** the burrow's at 0.75, 1 and 1.1 of its size (nothing in the earth, feet within 1 px of their
  holds, the legs' lanes, the seams), `clip_check.py --switches` and `--duet`.
- **"The Spider at Home"** (`python tools/spider_burrow_clips.py page`) with the new clips, so the user sees them moving
  in the burrow before the game.
- **The game:** filmed frozen from three sides and at real speed (`replay_video.py`), the recording read for sliding
  feet and clip changes, then beside the reference.

## The game balancer's check

- **The burrow:** the warning at 3 blocks (1.5 crouching), held to 5, as its display today; the silk lies 1 block round
  the hole, inside its lunge (its fang reach 0.75 plus half its body from the sit), so a foot on the silk is struck and a
  player 2 blocks off only warned. The strike is today's (a heart, 4 s of poison) at most every 2 s: a player who stays
  on the silk keeps being bitten, about a heart a second with the poison, as one staying in reach of its display is today.
  Nothing holds a player there and hurt below half it bolts, so a burrow is a nasty surprise that sends a player back. The sit is still, so insects never notice it and do
  walk onto the silk now and then: a bonus catch, rare unless the bolus draws crickets near (one catch a night still).
- **Reaches:** the search 12 blocks round the burrow, the sense 6 (about 9 legspans), the walk-in to 2.5 blocks, then the
  creep. The insects' alarm reaches (1.5 to 2.5 blocks) all lie inside the creep, which is why the creeping rule is needed.
- **Time:** the night is 10 real minutes. Walking at 0.31 blocks a second the spider crosses its 12 blocks in about 40 s;
  the last 2.5 blocks of creep at 0.12 take about 20 s, while a cricket chews at one plant about 16 s (8 bites) and then
  rests: the creep sometimes freezes as the cricket walks on, and the stalk takes a minute or two. A player watching sees
  it in one sitting.
- **Food:** one catch a night at most, by each spider. The insects come from Minecraft's own spawning (the tarantula plan's
  step 3), which keeps putting new ones back, so spiders cannot empty the grass round a burrow; step 3 makes them common
  enough that a spider finds one within 12 blocks most nights. No spider starves, so a bad night costs nothing.
- **The server:** a hunting spider looks for prey every 4 ticks (as its watch today); a duet costs what the eagle's does;
  by day it is down in its chamber and runs nothing.
