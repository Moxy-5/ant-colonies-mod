# The lioness's hunts as duets: the impala, the warthog (and the gemsbok, once it is set up)

22 December 2026. How they are made: `docs/plans/hunt-animations.md`. Makers: `tools/hunt_kit.py` (shared: posing, contact, falling),
`tools/lioness_impala_duet.py`, `tools/lioness_warthog_duet.py`. Not in the game yet: no Java plays them.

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

## The warthog: the three rivals and the choice (22 December)

| Way in | Its idea | What I took |
|---|---|---|
| The prey's story | she thinks she is catching a pig by the rump and finds she has woken something that wants to fight HER; it stands on its own ground, tail up; its tail is the flag of its will, the last thing to come down | the spine of the story: the fright, the stand (almost a second of stillness), the tail |
| The hunter's story | she takes hold twice: the wrong end, then the right end; the second time she does not meet the charge, she lets it go by | the tow, and letting it run past |
| Weight and ground | whoever is lower wins: its snout goes in under her chest and the small one lifts the big one; she only gets it when she sits | the lift, coming down on its rump, the sitting tug of war, the great heave, the foreleg that slides |

**Joined.** All three had the same shape (wrong end, tusks, a stop, right end, sitting, down) and each was best at a different part. Left out: her jaws on its
nape while it pushes her backward and round half a circle (a heap from every side), and the paw kept on it at the end. Mine: she stands up on her hind feet
as it charges and it runs through under her paws (the footage has nothing like it; it reads at a glance and she keeps her eyes on it all the time).

Built like the impala's; what every duet needs beyond its own poses is now in `hunt_kit.maker_main` (sheet, deep, ease, bake, reach) and `hunt_kit.steps`
(feet that stand still under a running body). Best seen from the side its nose is not leaving: `side2` in the film tool, `side` in the sheets.

### What the critics changed (22 December)

Two rounds. The one who saw only black shapes told the whole story both times and was "on the pig's side". The other two found, and it was changed:
- the tow pumped like a clock: now three lurches, no two alike (big, small, a long strain that goes nowhere, and the one that breaks into the whirl);
- coming down on its rump had no weight: both paws strike, her chest goes on falling, its rump is crushed and stays down;
- they did not really sit, and the tug of war was a still: now her rump is on the ground, with three uneven pulls, its forehooves scraping, her tail swinging against each;
- its tail ran through her: it leans to the free side all the way (measured, moment by moment);
- the dead one's legs stood out like sticks: the upper two sink one after the other.

**Two faults came back after the first fix, so the idea was changed, not the numbers.** The great heave: I had assumed it jumps into its turned stance and she then
walks round it, which made it a post. Now it does the turning itself, hoof by hoof, and she goes with it because her teeth are in it. Her landing after the jump back: I had
assumed a trick with the clock makes any drop heavy; not when the whole drop lies between two poses. Now her forepaws have the ground first and only then does she sink onto them.

**Flags left, and why:** its snout 2.2 px in the ground at the very start (the game's own rooting clip starts so); her teeth and brow 1.2 to 1.4 px in its mane and ear while she holds
the scruff (it is hair, and it is the bite); its tail brushes her neck for one tick at 2.25 s as it whirls; a toe 0.6 px in the ground at 2.4 s.
**My picks:** 11.4 s long; it loses standing on its own ground, not running; nobody is lifted off the ground but her.
**Not mine to change here:** her last pose is the game's own `pant`, in which the far hind knee stands up a little above her back; `rest`, `groom` and `feed` share it.

## The gemsbok: the three rivals and the choice (22 December)

| Way in | Its idea | What I took |
|---|---|---|
| The prey's story | "It lets her come": it has seen her and looks away again; it never runs; the height of its head tells the story; the horns say where she may be | the beginning (the look over its shoulder, and away), its dignity, that it never runs |
| Weight and ground | a gemsbok is a table: hung on at one end it only sits; its horns nail it to the ground on either side of her nose; nailed at one end it can be tipped the narrow way, like a tree | the spine of it all: the hang that fails, NAILED, the rump swinging round like a gate, the tree |
| The hunter's story | the thing that nearly kills her is the thing she takes hold of: a paw on the horns | the end: both swords flat under one paw |

**The story was changed on the same day.** The first whole version was the table: its horns stuck in the ground on either side of her nose, and while it was nailed there she tipped it
over. Then the user's new rule came (the top of `docs/ANIMATION-GUIDE.md` on `master`): a scene shows what normally happens. Each event was asked "would this happen in most such hunts?":

| Event | Most hunts? | So |
|---|---|---|
| it looks round, she freezes, it looks away | yes | stays |
| she hangs on its rump and it stays on its feet | yes, end on it is the stronger one | stays |
| it stabs back over its shoulder, she drops off | yes, that is what the horns are for | stays |
| it does not run: it turns and faces her, head low | yes | stays |
| **the horns stick in the ground beside her face** | **no, a lucky accident** | **out** |
| it slashes from side to side, she is under it or out of the way | yes | came in, twice |
| she gets to its side and pulls it over with both paws over its back | yes | stays; now its head is free and fights back |
| a last lift of the head; the bite in the neck | yes | stays |

**What drives it now:** the same move, both paws over its back and sit down, fails from the end and works from the side; and it is its own second swing, missing her, that turns its side to her.
Nobody runs round anybody: the gemsbok turns round to HER, without any hurry, and halfway it stands full face to the watcher with both horns up.
**Left out:** the horns as a lever (her hanging on them), the rearing, the long walk round to its nose. The hyenas' scene has the whirl, the swing that lifts one of them and the throat bite; none of them here.

**What the first critics changed** (they saw the nailed version; what they said of the rest still held): the fall is now three uneven pulls and then a real fall round the two near hooves, with
her paws on it until it lands and her rump sliding back; its head leads its turn; she drops off quicker and backs away while it is still turning; the hang has tugs in it; its body jolts forward when she lands on it.

### The user on the first whole version (22 December), and what it became

> "I like it and ill let you finish it but its simply not aggresive enough and she should hold there neck down with her mouth and we can also do a chase sequence as well"

- **Two scenes that play as one.** `lioness_gemsbok_chase` (3.2 s, `tools/lioness_gemsbok_chase.py`) ends exactly where `lioness_gemsbok_pulldown` (`tools/lioness_gemsbok_duet.py`) begins, both in full
  gallop. The look round and the stalk at the start are gone: the game has the creep already, and a gemsbok normally runs first and turns to fight when it is caught.
- **For the game:** the chase needs a long strip of flat ground (17 blocks from the stage's middle, only where their bodies pass). Where there is none, run both with the game's own legs in the loops
  `gallop_hunt` and `duet_lioness_b_flee` (the gallops, with the faces of the hunt) and start the pull-down 47 px behind it. The two have to be started one after the other by the code; nothing plays them yet.
- **The chase:** she gains, her paw goes by behind its tail, it breaks off to the right, she shoots past, cuts the corner. Both run in their own gallop clips, played as fast as the ground passes; the way, the
  lean, the faces and the paw are the scene's.
- **Harder:** paws and teeth in the rump at a run, a plunge and a haul back; a feint and a snap at its face while it aims; a blow that knocks its horns aside; no wait before she goes up; her teeth stay in it all
  the way down and she backs off with it, hauling, so it comes down in front of her and not under her.
- **The neck:** half a second after it lands her teeth are in it, and they stay there more than three seconds. It heaves with its ribs, not with its neck alone; each time she drives it down and shakes it, and its neck and
  head go with her teeth. Her right paw is on its shoulder.
- **Its head lies tucked** (nose to the chest): so both horns point away past her left side. Thrown back, as first made, one horn always ran through her cheek; no small turn cured that.
- **Too close makes a hump:** from her hips to her teeth she is 40 px long. Set nearer to what she bites, her neck folds and her back bunches up. Every bite here is posed at about that length.

**What two more rounds of critics changed.** Both said the chase and the neck hold were there and the fight was not hard enough yet, and the reason was one mistake: on the gemsbok, turning a bone's y up turns it to its
RIGHT, and every slash had been written the other way round, so its neck cancelled its horns. Her blow moved the points 4 px; now it is 28. After that: it stabs back past her cheek while she is still biting, and she is
thrown half a block aside; her two arms are no pair (one over the rump, one on its thigh, and that one slips and grabs again); she steps back with every pull, so her neck stays straight; no wait before she goes up.
Last round: "nothing here must stop the filming".

**The flags of `clip_check.py`, and why they stay**
| Flag | Why |
|---|---|
| her head and its neck 1.2 px in each other | the bite: teeth are in it |
| tongue, jaw, a paw, its tail tip up to 1.5 px in the other, a tick or two each | soft parts touching while they fight |
| her jaw 0.6 px, its horns 1.1 px in the ground | she is flat under the swords; a horn lying in the grass |
| the chase: feet "slide" | both run round bends, and one paw is swiping: a run, not a stand |
| the chase: its tail 1.9 px over her face in the last tick | she runs with her nose at its tail |

**Picks:** the chase's length (3.2 s), its break to the right, one miss and not two, three heaves, that she looks up at the watcher before she lies down.
**Known and left:** she lies down in `pant`, the game's own clip, whose knees stick up behind her; that clip is shared with her resting and is not this scene's to change.
