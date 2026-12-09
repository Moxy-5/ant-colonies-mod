# Request for Neon: the mayflies and the giant water bug (2026-12-09)

The user's picks for the river's next flying insects ("Ooo the mayflies and water bug are perfect, I'll have neon
design them"). Animals are fun first, inspired by real life (CLAUDE.md): the real behaviours below are there to make the
clips worth watching, not rules to obey. Everything marked "my pick" is Claude's; the looks are yours and the user's.
Start from the user's inspiration pictures if the user gives some (`references/inspiration/<animal>.png`, the model
workshop). Hand each over as usual: a card `docs/handoff/<animal>.md`, listed under "Ready for Claude" in
`docs/HANDOFF.md`.

What is at the river already, for scale and for the feeding: the dragonfly (0.43 blocks long, 0.58 across the wings),
the death's-head hawk moth (0.34 long), the fly clouds (4 to 12 flies drawn by one mob), bullfrogs and their tadpoles,
barbs and tilapia, the river lily and the blue Nile lotus.

## 1. Mayflies: the evening hatch

**The idea.** On a few evenings a month (my pick: the nights just after the full moon, as the big African lake hatches
follow the moon), thousands of mayflies come up out of the river at dusk at once, dance in swarms over the water, mate,
drop their eggs and die by morning. Spent ones lie flat on the water and everything feeds: fish rise to them, bullfrogs
gorge, dragonflies hawk them in the last light. A feast the player can wait for at the river.

**How the game draws them.** By the hundred, as a swarm, the way the fly clouds and the bees' swarm are drawn: one mob
holds a swarm, the players' computers draw every mayfly from the one model and move each themselves. So the model is
drawn hundreds of times a frame: as few cubes as the look allows (the honey bee worker is a good guide; legs can be single
thin cubes). The swarm code picks a pose or plays a short clip per mayfly; it does not need long clips.

**The look (yours).** Slim curved body; big triangular forewings held up together over the back at rest; tiny hind
wings; two or three very long tail threads (as long as the body or longer); long front legs held forward. My pick for
size: about 0.15 blocks of body plus its tails (small beside the dragonfly but seen from a few blocks away). Two coats:
- **dun** (the first winged stage, just hatched): smoky, dull, opaque wings, dull olive-grey body;
- **spinner** (the grown stage): clear glassy wings, glossy body. Mayflies are the only insects that moult again after
  they have wings: the dun splits its skin and the spinner pulls out. A lovely real detail if it fits.

**Clips or poses wanted** (names are suggestions):
- `emerge`: wriggling up out of the nymph's skin at the water's surface, wings unfolding and lifting it off (about 2 s).
- `dance_rise` (a fast-wingbeat climb, tails trailing) and `dance_float` (wings held up, drifting down with the tails
  spread): the real up-and-down dance of the swarm. Short loops.
- `rest`: on a plant, the lotus pad or the bank, wings up together, tails up.
- `moult` (dun to spinner), if the look allows it; the empty skin left behind can be a second tiny model or nothing.
- `spent`: lying flat on the water, wings spread flat, a feeble twitch now and then.
- The empty nymph skin floating on the water (a tiny model or a picture), if cheap.

**Wanted with it, not blocking:** a `rise` for the barb and the tilapia: nose up to the surface, mouth open to take a
spent mayfly, back down, the ring on the water left by the game. This is what makes the hatch a feeding frenzy.

## 2. The giant water bug ("toe-biter")

**The idea.** A big hunting bug of still and slow water (pans, oxbows, the river's quiet edges): it hangs head down from
a stem or the bank with the tip of its tail at the surface to breathe, front legs open, and snatches tadpoles, barbs and
young frogs that come near, holding the prey and feeding on it with its beak. On warm nights it climbs out and flies,
drawn to lights like the moth (real ones are called "electric light bugs"), landing and walking clumsily under them.
Picked up or hit it plays dead, then bites. My picks for later: the female lays a column of eggs on a stem just above
the water and the male guards them, climbing down to soak himself and drip water on them (real, and worth a clip later).

**The look (yours).** Flat, broad oval body, brown to olive; thick front legs with hooked tips that fold like a
mantis's; flattened, fringed hind legs as paddles; a short beak folded under the head; big eyes; wings lying flat on the
back with their tips crossing; two little breathing straps at the tail tip. My pick for size: about 0.5 blocks long
(palm-sized; a little longer than the dragonfly, the river's biggest insect). One or two coats, your pick.

**Clips wanted** (names are suggestions):
- `hang_breathe`: the idle under water, head down on a stem, tail tip at the surface, legs swaying, a breath now and then.
- `swim` (hind legs in strokes, a loop) and `swim_fast` (a dart after prey or away).
- `crawl`: on stems, the bottom and land (clumsy on land).
- `strike`: the front legs snap shut on prey, quick. With a mark on the hold tick.
- `hold_feed`: prey held in the front legs, beak in, slow pumping (a loop). With a socket for the held prey.
- `play_dead_in`, `play_dead` (stiff, legs drawn in, a loop), `play_dead_out`.
- `bite`: at a player's hand.
- `takeoff` (wings unfold off the back, a heavy buzz up), `fly` (a loop, legs dangling), `land`.
- `death`.
- Later, not now: the male's `guard` and `water_eggs`, and the egg column on a stem.

**Duets wanted** (with `tools/duets.py`), when the clips are approved: the water bug taking a tadpole and taking a barb.

## What Claude does after

Claude plans each into the game with the user once your card is ready (its lives, spawning, who eats it, the hatch
nights), the same way as the dragonfly and the moth (`docs/plans/prey-batch-2-game.md`).
