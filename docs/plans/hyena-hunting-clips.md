# The hyena's hunting clips: how they were made, and how to use them

Made offline (no Java yet) by the path in [hunt-animations.md](hunt-animations.md). The makers: `tools/spotted_hyena_hunt.py`
(the three clips, written as body language), called by `tools/spotted_hyena_anims.py` (Neon's maker, taken from `neon/studio`;
it writes the game's files: `python tools/spotted_hyena_anims.py game`). Films in the real coats: `tools/hunt_film.py`.

## run_bite (1.68 s, three strides of the sprint)

**The story.** At a full gallop she marks the leg (ears up), her hind legs throw her front up, and she spends that height: she
falls on the hock, jaws wide, just as the forefoot under her lands to catch her. She wrenches low, heaves up, and as her
forefeet leave the ground the leg pulls her out long and flat behind it until it tears out of her teeth. Her head flies up,
the landing costs her a dip, she shakes the sting off, ears up again: again.

**Chosen from three.** Weight and ground was the spine (the bite falls on a foot that is there to take it), with the hunter's
"mark" and "again" (without them she bites for no reason) and the prey's drag and shake (the leg moves her, not she the leg).
The critics twice said the hold looked still. The idea behind it was wrong: with a forefoot on the ground nothing can stretch.
So she now holds on a quarter stride longer, until both forefeet are in the air.

**For the game.**
- It plays at the sprint's speed (56.4 px, 3.53 blocks a second at size 1) and starts and ends in step with it: start it when the
  sprint is at 0.00 s of its loop. The hind feet are the sprint's own; the forefeet leave it only while they are in the air.
- The bite goes to her LEFT: the forefoot that carries her then is the left one. For prey on her right the whole clip must be
  mirrored, gait and all.
- The teeth close at 0.58 s (a "hit" note; "bite" at 0.44) and tear loose at 0.86.
- Made for the impala's near hind shank in its `gallop`, which should be at 0.22 s of its loop when the teeth close, the impala
  standing 10.7 px to her left and 29.5 px ahead (root to root). It reads well without that match, as a bite and a drag.
- The prey does not react yet: a stumble or a kick at 0.58 to 0.86 s in the prey's own clip would do more for it than
  anything left to do on the hyena.

## feed_tug (11.34 s, a duet over one leg of meat; `tools/spotted_hyena_tug.py`)

**The story.** The young brown one (A) and the old grey one (B) have the same leg in their teeth. B sits back and A is yanked
flat. A long strain: B hauls once, then shakes it like a dog, while A sneaks her hind feet under her. B gets up to set one
foot better, and in that moment A throws herself back: the old one is towed along like a rug. A has it! She hangs her whole
weight on it, and it slips through her teeth a notch at a time, she sinking lower with every one, until it is gone. Both go
over backward. A sits there; nothing for a moment; then she finds it all very funny, until she sees where the leg is. B tosses
it up and swallows it, with one gulp that sticks. A looks for it under herself. B burps. A goes and smells her breath (phew),
and B looks the other way.

**Chosen from three.** "She giggled" (told from the one who loses) is the spine: the joke comes from what a hyena is, it reads
without a word, and the lead changes twice without tricks. From the version about weight: the leg is stiff and joins the two,
so what one does goes through the other, and the breath check as the ending. From real footage: long strains, feet moved one at
a time, and the lead lost by lifting a foot. The greedy one's trick ("Look, a lion!") was a good joke but needs the viewer to
read a pretended glance, and two whirling turns.

**Five rounds of critics** took out: a leg that let go without throwing anybody, a tow that glided, the one who waits standing
like a statue, and a swallow in even little bites. One idea had to go: she first lost the leg *by* laughing, and in three
rounds nobody could see it, because a mouth shut on meat cannot show a laugh. Now the slip alone costs her the leg, and the
laugh comes after, sitting, with her mouth wide open.

**For the game.**
- Two clips on one stage, `feed_tug_a` and `feed_tug_b`, with the travel in their stage notes, and the duet table
  (`duets/spotted_hyena.json`): both 22 px from the middle, face to face, a clear circle of 63 px at size 1.
- The leg of meat is its own small clip: `spotted_hyena_tug_leg.animation.json` (`feed_tug`) for the model `carcass_chunk_leg`,
  its root at the scene's middle, turned as A's stage. It goes down in two
  last gulps, thinner only once the meat is inside her mouth, and it is gone at 7.12 s.
- Sound notes in the clips: A "laugh" 5.54; B "crunch" 6.27 and "burp" 7.93. Beats in the duet table: yank .74, heave 2.86,
  slips 4.89 (the leg is free), sits 5.15, swallowed 7.12.
- **The leg must lie inside the mouth.** The user saw it go through the grey one's mouth and throat, and a close look found the
  brown one's nose going through the meat too: the leg had an angle of its own while the heads did something else. Now both
  heads turn along with the leg while they hold it (`_turn`), it lies between the teeth (`_GRIP`), it rolls with them, and once
  it is hers alone its line comes from her head (`_mouth_line`). `clip_check.py` does not see this (the leg is not one of the
  two bodies): after a change, look close up at both mouths, from both sides and from below.
- What the check still flags, on purpose: a folded knee dips about 1 px into the ground for a frame or two while they tumble.
- A is the eager one, B the older or stronger one: B always gets the leg.

## Not made: a general `cling_pull`, and the calf's side

The user would rather have a scene of its own for each hunter and prey than one clip that hangs on any animal, so these two were
dropped for now, before anything was animated. The hyena pack and the gemsbok are made as one scene by the gemsbok's session.
