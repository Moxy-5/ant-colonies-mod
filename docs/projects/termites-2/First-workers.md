# Termites 2.0 | The first five workers

12 December 2026 • Design proposal • No gameplay changes

**First milestone** — Watch a founding pair raise workers, follow one piece of dry grass from the plant to the first fungus comb, then see the colony feed its next generation. A player watching the trip should be able to tell what each worker contributed and where the trip went wrong if it failed.

Five adults give us a small group we can follow individually. The [nursery plan](Nursery.md) keeps five founding eggs. Exact timing remains open.

## 1. Decide who does what

Keep the king and queen and two permanent worker forms. Start with the [existing worker proposal](../../plans/astra-macrotermes-work.md) and use *Macrotermes bellicosus* as a provisional reference pending species selection. The following scene is a game design experiment.

| Worker to follow | First thing we want to see | When that job ends |
|---|---|---|
| Minor A | Stays by the royals and tends brood | Helps feed the queen when food is ready |
| Minor B | Opens the sealed exit and explores toward grass | Maintains the route home |
| Minor C | Helps finish the passage | Carries a cut piece back if the cutter is busy |
| Major A | Goes out once a usable route exists and cuts grass | Carries its own piece if no helper comes |
| Major B | Takes returned material into the garden and starts the comb | Helps collect when the garden has no material and the route is safe |

These letters let us track individuals in one example. Workers choose available jobs. Nobody is permanently assigned a station. Try normal age preferences first. If every young worker waits indoors, let the most suitable available worker take an essential outside job early. Keep its caste and age intact.

## 2. Make the first choice about founding

**Founding mix** — Use three minors and two majors if all survive. Keep the reverse mix as a comparison test. Avoid fixing the order of all five births. Check what the very first adult can achieve alone while the others mature.

A guaranteed mix protects the start but cannot solve a later loss. Test a second idea separately. If the last cutter is lost, allow a minor to collect a small amount of loose material until a major emerges. If the last digger is lost, try allowing a major to reopen an existing passage. Check whether the colony can actually produce the missing form with the food it has left. Keep exceptions only where ordinary flexibility fails. Never silently replace a dead worker.

## 3. Record the current game before prototyping

Use a separate test world with a sealed founding chamber, diggable ground and one reachable dry grass patch. Record the seed, layout, starting stores, brood ages, weather and elapsed ticks. Keep a copy before emergence. Run the current single-worker design first. Start with TermiteTests.theFoundingBatchGrowsIntoWorkersWhoOpenTheEntrance and TermiteAwayTests.aFoundingTermitePairRaiseTheirFirstWorkersWhileAway. Use TermiteNestLifeTests for brood limits and reloads. Follow the worker goals in TermiteWorkerEntity.

**Proposed control from the [code review](Code-review.md).** Use one short dry tuft for the interrupted delivery. For the growth trial, give the same patch several counted tufts. One harvest yields four pieces per short tuft. With empty reserves, the next worker needs at least seven nodules across the queen and larva. Record other meals, losses and regrowth separately.

Follow the time of each emergence, opening, first cut, return, actual deposit, comb growth, first meal and next surviving brood. Track the plant, carrier and garden separately. A trip home only counts as a delivery when the material changes hands or enters the garden. Record any initial reserves separately so a meal from stores cannot pass as the first harvest.

## 4. Replay the same scene with one change at a time

| Change | Evidence to look for |
|---|---|
| Swap the 3/2 mix to 2/3 | Which task waits longest, who waits idle and whether the next brood survives |
| Start with only minors, then only majors in a separate trial | Identify the first impossible task and test one exception at a time |
| Block the entrance after pickup, then reopen it | The carrier keeps or visibly drops the piece. Work resumes without duplicate food |
| Remove the only grass patch before the cut | No harvest is credited. Restore the patch and check that searching resumes |
| Save and reload during the return trip | Same worker form, age and cargo. Exactly one eventual deposit |
| Leave the area and return | Compare stores, comb, population and caste counts against the watched run over equal game time |

**Ready to expand** when we can explain each handoff, the mixed group raises a new worker with food from the garden, and an interruption causes a visible delay or loss we can account for. Record failures before tuning hunger or growth. Leave survival times and balance targets open until we have measurements.

## What follows

1. Try both worker sizes and one soldier in a narrow gallery with placeholder art. Check passing, turning and carrying clearance.
2. Expand into a growing nest with excavation, brood rooms, garden space and a young mound. Keep the 13-block above-ground target in view.
3. Introduce a local breach, both soldier forms and repair. Follow one loaded worker through the alarm before adding a full Matabele raid.
4. After the Drylands walk is approved, repeat on real terrain. Judge forage distances, mound placement and raid frequency there.

Keep this first experiment independent of shared world generation, navigation changes, finished assets and old-save conversion.
