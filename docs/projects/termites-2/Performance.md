# Termites 2.0 performance plan

[Project index](README.md) · [Source review](Code-review.md) · 12 December 2026 · Proposal for review

**Can a player follow the last carrier through a busy raid without a hitch, then come back to a colony that still makes sense?** Test that scene from the server, the player's camera and the colony's food records. Use the first five workers to prove the records before scaling up.

Keep the agreed 200 workers and 50 soldiers at maturity, the current worker model, the existing raid sequence and exposure rules. Keep the normal 50-body setting shared by workers and soldiers for the first comparison. Royalty, brood and visiting ants add work beyond that setting. Count them separately. The trial sizes, timing targets and optimization choices below are proposals. No new measurements yet.

## What good looks like

| Question | First target | Evidence |
|---|---|---|
| Does the world keep up? | Sustain 20 ticks/s. Aim for the whole server's 95th percentile below 50 ms in normal play. | Median, p95, p99, worst tick, ticks over 50 ms and longest consecutive run over 50 ms. Mark the event at each spike. |
| Can the player watch? | Try the earlier [60 fps raid goal](../../research/crowds-and-performance.md) on a recorded reference machine. A full frame has 16.7 ms at 60 fps. | Whole-frame intervals including the world. Report median, p95, p99 and share over 16.7 and 33.3 ms. Show drawing cost separately. |
| Does the colony still work? | Preserve productive worker time and essential care. | Deposits and feeds per game day, pieces per 100 worker-days, blocked time, successful trips, brood survival and repair progress. Report total output as well as rates. |
| Does leaving change the outcome? | No duplicated or vanished individuals, cargo, reports or meals at a transition. | Reconcile before and after each transition. Compare stochastic growth, mortality and recovery across paired seeds. |

The 50 ms belongs to the entire server. First measure the empty arena, then the ordinary colony and the raid. Report their absolute times and paired differences. Set a colony-specific allowance only after seeing how much time the rest of the world needs. Keep an over-budget baseline visible even if the redesign improves on it.

**First focus agreed.** Start with [worker decisions and pathfinding at a blocked fork](Worker-performance.md). The proposed experiments and limits still need measurement.

## First comparison

Use an isolated, already generated arena with a fixed night, reachable dry grass, known stores, open garden space and a viewer 20 blocks away. Save the setup before starting. Use an identical daytime copy for construction. Hold the camera, seed, age distribution, clock, weather, route lengths and hunger settings constant within each comparison.

| Run | Workers / soldiers | What it isolates |
|---|---|---|
| Empty | 0 / 0 | Same world and camera without colony activity |
| Current | 200 / 20 | Playable behavior with 15 minor and 5 major soldiers |
| Population only | 200 / 50 | Try 38 minor and 12 major soldiers with existing worker behavior. Seed the ranks directly in the fixture. Verify counts throughout. |
| Redesign | 200 / 50 | Compare with the preceding row after each change, starting with worker forms. Try 140/60 workers only as a trial mix. |

Use normal population swaps and active AI. Measure actual visible bodies by form, hidden travelers and distant counts. Keep the counts mutually exclusive when reconciling the total. Record departures from the starting population. A nominal cap does not prove 50 bodies were busy. Do not force 50 bodies to appear.

**Suggested protocol.** Warm the server first. Restore each setup, allow 600 ticks to settle, then capture 2,400 ticks. If populations are still changing rapidly, retain that interval as a transition test and extend settling equally for both runs. Alternate the order of paired runs and repeat three times on each of three seeds. Start with one pair as a dry run. Keep setup, steady play and recovery results separate. Run one measured world at a time with the same machine, build settings, heap, render and simulation distances. Record background load and whether the server is dedicated or integrated.

Use short runs for cost. Use a moving clock for life-cycle checks, starting before emergence and continuing through the next adult or documented failure. Compare mature output over three full game days including nights. Do not extrapolate a fixed midnight into daily production. For raids, capture from discovery through the first later deposit, or log the observation cutoff and unresolved recovery.

## Scenarios in build order

| Scene | Pressure to apply | What would expose a bad shortcut |
|---|---|---|
| [First five](First-workers.md) | Trace one tuft, then repeat with several counted tufts. Block, reload and leave during the return. | A report counts as a deposit, reserves masquerade as garden food, or a lost specialist reappears. |
| [Busy fork](Worker-intelligence.md) | Mirror equal branches, exhaust one, close the other, reopen it. | Searches per completed trip climb, workers queue for one piece, or nursing stops while everyone recruits. |
| [Garden](Fungus-gardens.md) and [nursery](Nursery.md) | Compare settled beds with rapid harvest. Fill the tenth brood place, interrupt a transfer and reload during a molt. | More bed writes than changes, a duplicated reservation, missed feeds or an altered caste. |
| [Cathedral](Construction.md) and [side routes](Underground.md) | Compare unchanged rooms with the proposed bypass. Block a door and a window. Watch the first 40 deposits and jobs 457–458. | Route searches repeat while nothing changes, an outside fallback hides an unreachable job, or a reload creates pellets. |
| [Raid](Matabele.md) | Track a loaded carrier, responding guards, an unaffected nurse and one returning ant. Interrupt retreat and delay the plug. | A faster seal strands an uncounted worker, a whole colony freezes, or a capture is credited before prey reaches home. |
| Leaving and returning | Walk across the 48-block watch boundary repeatedly, then leave loaded land, unload and reload. Repeat after one and ten game days away. | A burst of swaps, a slow first tick, duplicate losses, large saves or growing queues. Measure until normal work resumes. |
| Several colonies | Compare 1, 2 and 4 loaded nests with one watched, then two viewers observing different nests. Trigger rain and simultaneous alarms. | Once-a-second work lands on the same tick, one colony monopolizes searches, or one viewer is charged twice. |
| Later milestones | Repeat with a royal death during absence, a succession attempt and overlapping flights when available. | Repeated attempts, unbounded partner searches, or departing adults counted at both nests. |

Repeat on natural terrain after landscape approval. Measure new chunk generation separately from walking through already generated land.

## What we can measure today

- [Perf](../../../framework/src/main/java/com/antcolonies/debug/Perf.java) reports every 100 ticks. Use the existing whole-server and timed mod averages, maxima, insect counts, walking, crowd, routes, colony work and failed searches. These cover all colonies. Avoid adding overlapping breakdowns. **Averages and maxima cannot reconstruct p95 or p99.** For the benchmark, collect individual tick durations in a bounded buffer and write once after the run. Align the last completed server tick with the correct event. Compare recording on and off.
- [TermiteStressTests](../../../savanna/src/main/java/com/antcolonies/savanna/gametest/TermiteStressTests.java) is opt-in under the [testing guide](../../TESTING.md). It seeds 400 workers and 40 soldiers, switches between 60 and 100 requested bodies over four 1,800-tick phases and logs the last report per phase. [Population](../../../framework/src/main/java/com/antcolonies/colony/Population.java) speeds up swaps in stress mode. Keep this as an overload comparison. Capture all windows, including the ramp up.
- [Film scenes](../../../tools/perf_scenes.py) isolate drawing with AI disabled. Keep empty, 50 termites, 75 Matabele and 125 combined as references. The 50-termite film uses 35 workers and 15 soldiers. Add a matched scene using the actual observed mix and the current playable assets. [FilmFrameMeter](../../../framework/src/main/java/com/antcolonies/client/FilmFrameMeter.java) separates drawing times from average whole-frame time. Capture individual start-to-start intervals for whole-frame percentiles. Repeat with live AI at the entrance, inside a garden and looking away at the same terrain.

## Where to spend effort if measurements point there

| Expensive work | First experiment | Guardrail |
|---|---|---|
| Worker choices and navigation | Share reachable openings and free job slots. Reconsider on arrival, meaningful change or a bounded retry. Route only the best eligible choice. | A breach or blocked target must invalidate stale choices immediately. Track oldest waiting job and failures per success. |
| Recruitment and alarms | Trial the proposed 32 active routes per colony. Stagger routine reviews. Expire stale claims and defer new recruitment when full. | Keep occupied trips and cargo. Do not defer immediate danger, contact or shelter checks. |
| Gardens and building | Reuse the colony update pass, combine safe changes to one bed and refresh connectivity only where geometry changed. | Count actual block writes and chunk rebuilds. Never skip a handoff, occupancy check or visible placement. |
| Distant simulation | Preserve pending journeys and elapsed game time. Spread expensive reconciliation over ticks if it causes a return spike. | Track oldest outstanding work, save bytes and time to settle. Never force-load terrain or grant food early. |
| Rendering and networking | Compare current models with simplified garden tips first. Count action updates and bytes for one and two viewers. | Keep the worker model and readable carrying, feeding and alarm cues. Avoid per-tick scent messages. |

Change one thing at a time. Repeat the same workload. If a difference is smaller than ordinary run-to-run variation, call it inconclusive and repeat. Investigate a repeatable slowdown or loss of productive work before expanding. A broken conservation check stops that experiment regardless of speed.

## First deliverable

One paired report for the empty arena and current colony, day and night, plus one marked first-worker delivery. Include build and asset revision, hardware, seed, setup, tick range, population actually seen, timing distribution, route failures, deliveries, feeding and the three worst spikes with their events. Attach the traces. Identify the largest measured cost before selecting an optimization. The population-only run follows once this report is trustworthy.
