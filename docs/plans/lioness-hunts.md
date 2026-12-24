# The lioness's hunts as duets: the impala, the warthog (and the gemsbok, once it is set up)

22 December 2026. How they are made: `docs/plans/hunt-animations.md`. Makers: `tools/hunt_kit.py` (shared: posing, contact, falling),
`tools/lioness_impala_duet.py`, `tools/lioness_warthog_duet.py`. The impala's is in the game (below); the warthog's is not.

## The impala's in the game (22 December; `LionAmbush.java`, all numbers there, all Claude's picks)

- **Who and when** (real hunger, 23 December): the pride's leading lioness: peckish in the pride's hunting hours (dusk once they have drunk,
  dawn to 7:00), hungry at any hour, when no calf or weak buffalo is in reach. Any grown impala within 48 blocks, of any herd; never a
  player's own, one in water or one caught.
- **The creep:** a trot to 34 blocks, then crouched. An impala sees her creep only with its head up and turned to her (within 60 degrees, 12
  blocks, 7 at night: `LionAmbush.seenWithin`, asked by `ImpalaEntity.noticeReach` and `fleeReach`). Watched, she lies flat 1.8 s, inches on
  0.9 s, and so on. Noticed once she waits; noticed twice, or the herd off, she rushes from 14 blocks or nearer, else she has lost it: 175 s
  till the next try (a fresh one 45 s).
- **The rush** (23 December): also where the scene has no room (none standing where it fits for 12 s, within 12 blocks), with one come within 4 blocks of her, or after 70 s by them. A gallop of
  6 s at most at the nearest, cutting its corners; a swat on the run (`gallop_swat`) leaves it stumbling for 2 s, a `bite`, or a `pounce` on
  one that stands, kills. It falls by its own death clip, then lies as a carcass of her pride, who feed at once. With nothing caught she lies
  down panting where she is. No clip was made for it. Measured with a free herd of six on flat ground (8 hunts): 4 caught, 4 got away.
- **Round the herd** (23 December, the user): each second she weighs every impala and seven sides of it: the way round, whose face her last
  blocks cross, how far it must turn, nobody within 4.5 blocks of her spot; she keeps to the one she had unless another is much better. She
  goes round the herd's middle 1.5 blocks out of all their sight, then straight in from outside. Unwatched she hurries in her crouch (1.2
  blocks a second), but for the last 2 blocks.
- **The rustle:** lying the scene's gap (4.9 blocks) from any impala that stands or grazes there, it hears her: its head comes up and it turns,
  as the scene has it, a little past her, not at her (`facing`). Then she springs.
- **Measured** with a free, grazing herd of seven on flat ground, 24 hunts each: the scene played in 0 before, 21 after, 17 to 44 seconds into
  her creep. On real land (`docs/soaks/wild-count-2026-12-23-after-sneak.txt`, four worlds, 6 days): 11 hunts, 6 in the scene, 4 killed after a rush, 1 lost. What had kept it away most: a grazing impala counts as "down" (`ImpalaEntity.down`), so she passed over every one with its head
  in the grass.
- **The family watches** (23 December, the user; `LionHunt.watchHunt`, for the pride's buffalo hunts too): those who stay, within 64 blocks,
  lift their heads one by one and follow her; one turned over 50 degrees from her gets up, turns and settles again. Cubs sit or lie, curious;
  the male glances 6 s in every 25 and dozes. When she springs all are on their feet. With a male and three cubs by the herd: 23 of 24 hunts
  in the scene (9 before the impala took a rustle for nearer than the lions they were staring at).
- **The cub that copies her** (24 December, the user approved the film; `LionCubCopies`, clips `duet_copies_a` / `_b`, made by
  `tools/lion_cub_copies_duet.py`): while the family watches, one cub in five goes over to a lioness lying there (within 14 blocks, the
  hunter within 50 degrees of where she looks) and sits by her left paw. When the hunter creeps in her crouch it creeps too; the paw comes
  down on its back, she never looks; one glance at the end. Cut when she springs. To see it for sure: tag the cubs `play.copies`.
  The game lifts a watching lioness's neck itself (`LionModel.NECK_LIFT`), so the baked clip leaves that out.
- **The end:** the impala becomes its body in `dead_limp` (`RemainsEntity.LIMP`), her pride's own; she pants 10 s, then all feed on it by the
  buffalo feast's code. Its feeding spots: `spots` in `body_plans/impala.json` (4; checked offline, bodies 1.2 px into each other at most for a
  lioness). The first bite changes it to Neon's opened body, made for `dead`: the neck straightens a little at that moment.
- **The warthog, when its scene is made:** "whom", `CATCH` and `over` in `LionAmbush`.
- Game tests: `LionAmbushTests` (category `lion`), four.

## What the footage shows (watched muted, never downloaded)

**Impala.** "Lionesses Hunt Impala" (youtube 0x1Vyp6Yo50, slowed film) and "Lion Catches and Kills Impala Mid-Air" (H8jHWuMtFoI, normal
speed from 0:17, then slowed). Both the same picture, and nothing like a cheetah's trip from behind: the impala does what saves it from
everything else, it leaps, and a lioness it had not seen rises under the leap and takes it out of the air.

| Normal speed | What happens |
|---|---|
| 0.0 | she is flat, gathered, head low |
| +0.2 | she sits back on her haunches, the head comes up first |
| +0.4 | full height on her hind legs, both forelegs out, the paws wide apart |
| +0.6 | the hug: a paw over the shoulders, a paw round the neck; her head beside its neck; its hind legs fly on up past her |
| +0.8 | they come down together, twisting, its legs in the air, she half under it |
| +1.0 | both on the ground, sliding, in dust |
| +1.0 to +2.6 | a tangle; she never lets go, she turns round it on her hips |
| +2.8 to +3.4 | she is up over it, already on the neck, the body behind it, its legs away from her |
| after | a long still hold, she lies or crouches behind the neck, only breathing |

**Warthog.** "Mother Lioness Hunts Warthog" (BBC Earth, youtube U9JXMNVRf-U), 1:50 to 2:22, the best there is: open ground, one against one.
"VLBBvW1fFEc": lions hauling one out of a burrow, braced low, hips high, pulling backward.

| Film time | What happens |
|---|---|
| 110.4 to 111.9 | flat out behind it, her head low, level with its rump, her tail up as a rudder; it runs low, head up, its tail a stiff thin aerial |
| 112.0 to 112.2 | it breaks sideways and turns to face her: the back end skids round, the head comes up |
| 112.3 to 112.6 | she is over it, chest on its shoulders, both still going forward |
| 112.8 to 113.5 | down together in dust; she is thrown right round it and comes out on its other side, still holding |
| 129.3 to 131.0 | the long struggle: it SITS, rump and hind legs down, propped on stiff forelegs spread wide, head forced up and back, tusks beside her cheek; she stands behind its shoulder, jaws in the side of the neck, forepaw over it |
| 131.0 to 132.6 | it swings its head: she is walked round it, small hurried steps, her back end swinging out, never letting go |
| 132.7 to 133.0 | it heaves itself up on the forelegs in one jerk; her head and shoulders are thrown sideways with it |
| 133.2 to 137 | she leans back against it with all her weight, hips low, hind legs braced and stepping, tail out stiff for balance; it slides back down onto its hip |
| 119 to 121 | (cut in) the throat hold: it is on its back, forelegs folded up and slack, she lies behind, eyes shut, shaking a little |

What makes it unlike the impala: nobody flies. It is all shoving, close to the ground, both sets of feet always looking for grip, and it is
strong enough to walk her round.

### The three rivals and the choice (22 December)

| Way in | Its idea | What I took |
|---|---|---|
| The prey's story | it senses something, looks the wrong way, and leaps away from what it imagines, straight at what is real; three bursts, each weaker, each pause longer | the beginning (the head turned away, only one ear on her), the leap's reason, the dying bursts |
| The weight and the ground | she never pulls it down: she is the hinge. Its front stops, its back end does not; they go over in a straight line and it lands beyond her on its neck | the catch, the going over, the slam, the hold; the speeds |
| The hunter's story | it gets up, she is on her side, one paw hooked over its nape is all she has, and she climbs up her own arm | the middle (nearly lost) |

**Joined, not picked**, because each was strongest where the others were thin and all three lie on one line on the stage: the weight's throw
puts it exactly where the hunter's rope begins, and the prey's wrong turn of the head is the reason it leaps at her at all. Left out: the
prey's whirl (two animals turning round each other in 0.4 s hides both) and the hunter's throw over the shoulder (she looked like a wrestler,
not like something that has been hit).

Not like the cheetah's catch: no chase, no trip from behind, she is struck from the front and goes over backward, and the prey gets up again.

### How it is built

`tools/lioness_impala_duet.py`: key poses for each animal, `hunt_kit.Score` carries them (the body as a thing in space, each joint behind the
one that leads it), `hunt_kit.Feet` says what each foot stands on or holds and when, `extra_i` / `extra_l` are the small things (kicks and what
they do to her neck, shoulders, back and tail; breath; an ear), `untangle` eases the bodies out of each other and the ground, smoothly in time.
To change it: edit a key or a time, then `... ease`, `... bake`, `python tools/duets.py write lioness`,
`python tools/clip_check.py lioness --duet lioness_impala_catch`.

### What the critics and the user changed (22 December)

Two rounds of three critics (one saw only black shapes and told the whole story right both times), then the user, who saw it in its real
coats: "insanely good", with two faults, **the paw** and **too mangled**; then "looks great". What it taught, for the next duets:

- A paw brought to its spot is not yet a paw that holds: `hunt_kit.Feet.palm` turns its pads to the hide (`{"sole": [...]}` on a "hide" row).
- Two bodies stay readable at arm's length: `GAP` lands the impala further on, so one stretched arm joins them till she steps in.
- Legs that are not doing anything are folded (`folded()`), by their own joints: a leg solved for a point in the air may bend its knee backward.
- A head that must pass her passes on the side it will lie on.
- The hold needs the prey's kicks to reach her: tugged shoulders, a braced step, the tail, her weight coming back on it.

Left in, on purpose: `clip_check.py --duet` still marks teeth and arms on the neck at 1.0 to 1.3 px (the limits are 1.0 and 1.2) and an ear
and a toe 0.7 px under the ground for a tick. After the duet the game must keep the impala in `dead_limp`, not `dead`.
