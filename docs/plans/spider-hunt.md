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

**Dusk at the burrow.** At 18:00 the spider climbs up its shaft and sits at the mouth an hour (`burrow_crouch`, its rear
over the hole, front legs spread on the silk collar round it): the king baboon's own look. By day it is down in its
chamber. Last night's chewed leftovers lie a block from the mouth (real tarantulas throw out the ball of what they cannot
eat).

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
- **The burrow, only what the hunt needs (my picks):** a 1 by 1 shaft 2 blocks deep and a 1-block chamber off its foot
  (the spider's box, 0.65 by 0.35, fits); a silk collar drawn round the mouth (a thin silk layer, its own block, on the 8
  blocks round the hole). At the mouth the spider's box lies over the hole's edge, so it stands on the ground beside it.
  For testing a command lays one; digging it (`dig_bulldoze`) and laying burrows with new land come later (part G).
- **Carrying:** the prey stays a real entity, drawn in the spider's fangs in its `carried` pose (as the eagle draws its hare,
  `MartialEagleRenderer`), and is gone once the spider is down in its chamber.
- **Interruptions:** the spider hurt or a player within its display reach during a catch or a carry: the duet is cut, it
  drops the prey (alive if the struggle was not over, then it runs) and goes to its threat display as today. Its route home
  is planned by its own legs (the shared `MoveRider` and block moves of step 1).

## The new clips (made by Claude with the tools)

- Spider: `sense`, `sense_turn_left`, `sense_turn_right`, `creep`, `freeze` (if `creep`'s own still frame does not do),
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

- **A. The burrow mouth and the search:** the shaft, chamber and silk collar (and the command that lays one); up at 18:00,
  out at 19:00, home at 5:30, down by day; the search, `sense` and the turns; the creeping rule in `PreyInsect`. Tests
  (`land`): it goes out and comes home, it turns to an insect within 6 blocks, a creeping spider does not set a cricket
  off and a walking one does.
  *Begun 2026-12-03:* the creeping rule built (`PreyInsect.minds`, `SEEN_MOVING`; the walking-and-creeping test passes);
  the burrow's look on its page (`tools/spider_burrow_preview.py`, the textures by `tools/spider_burrow_blocks.py`), its
  blocks next once the user has looked.
- **B. The stalk and the cricket catch, offline:** more references; `creep`; key poses to the user; both catch clips with
  the grip solved onto the cricket; the duet table with the three size bakes; the offline checks.
- **C. The catch in the game:** the spider's mind stalking and playing it, the carry home, the way down, eating out of
  sight, the bolus; films (`tools/film/spider_hunt_frames.film`, a cricket grazing in front of a burrow); tests: a grazing
  cricket within 6 blocks is stalked, taken and carried down, a fed spider stays down, the cut drops a live cricket, the
  bolus draws a cricket.
- **D. The shield bug spat out:** its references, clips, duet, the one-night memory, films and tests.
- **E. The sun beetle caught:** its clips, duet, films and tests.
- **F. The check:** `verify_animal.py` on the four, the films beside the references, a soak of a few nights with spiders
  and insects; the animation steps trimmed and written as a hard rule.
- **G. Later:** digging the burrow (`dig_bulldoze`), burrows with new land and the insects spawning by themselves (the
  tarantula plan's step 3).

## The game balancer's check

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
