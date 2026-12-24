# Idle moments: the small things an animal does while you watch

The user, 23 December 2026, of the hyenas that sniff, sit and laugh by chance at night: "I love the idle thing they do ... its what makes
them feel alive rather than it having to trigger a cut scene to see". So: short, plain, everyday moments. Films first; no game code until
the user has seen them. The hyenas' own sniff, sit and laugh stay as they are.

**Every one of them** starts and ends in the animal's idle pose at 0.00 s, and may be broken off at any moment (no part turns more than half
way round, so the blend back to idle is short and never spins). Legs under the body; the whole body takes part; one idea each.

## The stories

| Clip | About | The story | What the real one does |
|---|---|---|---|
| `scratch_ear` | 4.7 s | An itch behind the left ear: the ear twitches, she drops onto her haunches, leans her head into her hind foot and kicks away at it in two bursts, her whole body rocking; a blissful stop with the foot still up; foot down, up again, ears flapped | Scratches as a dog does |
| `yawn_stretch` | 4.4 s | She slides her forelegs out, chest low and rump high, comes up through it into a huge yawn, head going up, and it snaps shut; a little shake | The long stretch and wide yawn on getting up |
| `roll_back` | 8.5 s | She smells something wonderful in the dust, goes down on it shoulder first, tips over onto her back, wriggles, lies there a moment with her paws folded in the air, quite happy; back over the same way, up, and shakes the dust out | Rolls in what smells good: shoulder first, then the whole back (Kruuk) |
| `greet_a`, `greet_b` | 7.6 s | The lower one comes up ears back, noses nearly touch, they stand side by side head to tail; it lifts its near hind leg first, she sniffs, then lifts hers; tails up; they part | The spotted hyena's own greeting: head to tail, near hind leg lifted, the lower one first (Kruuk; East and others 1993) |
| `pester_a`, `pester_b` | 8.8 s | The cub (b) bows and hops at a grown one that looks the other way; it gets up on her shoulder and has her ear; she shakes it off, lays her heavy chin on it, and it squirms out backwards, sits, and bounces at her again | Cubs play at patient grown ones, which let them |
| `gemsbok.flies` | 3.8 s | An ear flicks, the other; the tail slaps one flank, then the other; one fly will not go: a stamp, and the head thrown back at its side; it is gone | "wag their ears, shake their heads, swat their backs with their tails or with their heads in a licking motion" (Saiz 1975) |
| `gemsbok.shake` | 3.2 s | It sets its feet, and a shake runs from the nose to the tail: head and ears, neck, shoulders, barrel, rump, the tail last; stands, a little dazed | As a horse or a dog does |
| `gemsbok.scratch_horn` | 5.0 s | The skin twitches on its left flank; it looks AWAY, nose up and to the right, which lays the horns back along the left side, and it rubs the itch with a tip in slow strokes, eyes half shut; one last good one | Scratches itself with the horn's tip or its shaft (Saiz) |
| `gemsbok.nudge_a`, `nudge_b` | 7.2 s | One comes up beside the other and pushes its shoulder with its muzzle; nothing; it leans in harder and the other has to take a step; that one points its horns at it over its shoulder, once; then they stand side by side | They do not groom each other, and keep a horn's length: so it is a "move over", with the horn pointed back as the answer (Saiz; Walther) |
| `gemsbok.calf_play` | 3.0 s | There already (`claude/gemsbok-moves-7acd28`), used as it is | |

## Made (23 December 2026)

All ten, as films; three were shown early and liked ("so cute": `yawn_stretch`, `scratch_horn`, `calf_play`). Makers: `tools/spotted_hyena_idle.py`
(alone), `tools/spotted_hyena_meet.py` (the two hyena pairs), `tools/gemsbok_idle.py`, `tools/gemsbok_meet.py`, with `tools/idle_duets.py`
shared by the pairs; the animals' own makers call them. The pairs are duets (`duets/spotted_hyena.json`, `duets/gemsbok.json`).
From `claude/gemsbok-moves-7acd28`: the gemsbok's three models with two more joints in the trunk (no box moved), its body plans, block moves,
spots, 12 clips and maker. Not taken: that branch's pack hunt and its changes to `gemsbok.md`.

Nose to nose or side by side, the pairs start and end this far apart, middle to middle at size 1: greet 4.0 and 1.6 blocks, pester 2.1 and
1.6, nudge 2.8 and 1.5.

**Left as it is:** the checker still marks the lifted hind leg in `greet` (meant) and a few overlaps of a pixel or so on steps; the calf's
hooves shuffle half a pixel when it plays the grown one's `shake`; `scratch_horn` is measured on the bull, on the cow the tip is up to a pixel off.

## Waits

- The user's yes, film by film. Until then no game code and nothing on `master`.
- Then: by chance while the animal is calm, awake and unhurried, seldom enough to stay a small surprise, `flies` the most often, `roll_back`
  seldom; broken off at once by a fright, a hunt or food. A pair needs flat open ground and a free partner near by. Beside the hyenas' sniff,
  sit and laugh, never instead of them.
- If liked: the same for the other animals.
