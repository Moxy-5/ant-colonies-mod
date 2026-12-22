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
