# Termites 2.0: the workers that starved with food at home

Claude, 2026-12-21, for the user and for Astra. Found by replaying the field test (seed 1701, 240,000 ticks) in a copy, with extra log lines only. Nothing in the termites was changed.

## In plain words

The test colony lives on a slab of soil that floats five blocks over the ground, with a stone underside and an empty hall below. Now and then a termite outside finds its front door shut. It then walks to the nearest spot the nest calls "inside". The nest calls a spot under the slab "inside", so the termite climbs round the rim and hangs from the slab's underside, thinking it is home.

A young nurse then goes out to feed a hungry soldier who is stuck there. She reaches him, and cannot get back.

**On real ground there is no hall under the nest, so this should be rare in play.** It could still happen over a cave.

## What the replay showed

- Minor soldier `a0d70753` was shut out from tick 54,048. At 93,848 it set off home (a way of 77 steps) and ended at `-7957216, -56, 12807917`: under the slab, "in the nest" by the game's own count.
- Newborn worker `eedd2397` (emerged at 155,224) was feeding inside the nest. At 203,074, in `FeedLarvaGoal`, she planned a walk of 103 steps to that very spot. The goal feeds soldiers too.
- From 204,608 to the last look at 228,392 every walk of hers failed (over 400), first of all `StandByQueenGoal`. The two workers that starved in the earlier run failed the same walk, but where they stood was never logged. So it is very likely the same fault, not proven for those two.
- A way home did exist: 95 steps with a search of 60,000 spots. The game's search stops at 6,000 (`AntPathFinder.DEFAULT_MAX_EXPANSIONS`), and the empty hall uses that up.
- Nobody starved in this replay. It ended before she could have.

## Where it is in the code

- `GoInsideGoal` walks to any spot where `Nest.isInside` is true.
- `Nest.buildNestCells` puts in every cell of the nest's plan (`layout.cells()`), dug or not. A planned cell that lies in open air counts as home. This is my reading of the code; which planned room lies at y -56 was not looked up.

## What I would do, after the games are joined

1. Count a planned room as "inside" only once it is dug and joined to the nest. That is a fix of a fault: no termite acts differently in a nest on solid ground.
2. Run the field test on solid ground, not over a hall. The user's plan already asks for a try on natural ground.
3. Leave the search limit alone. Raising it costs time every tick, and with the first fix nobody is sent out there.

## Not explained yet

- Why the front door stayed shut to those outside. Minor soldier `9d870014` stood outside from tick 54,892 and still had no way in at 144,948, while the nest around the queen was whole. Closing the nest may be meant, leaving someone outside for four days surely is not. **Question for Astra:** should a closed nest open for its own?
