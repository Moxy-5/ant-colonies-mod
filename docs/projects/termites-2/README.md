# Termites 2.0

Project home • 12 December 2026 • Astra • codex/astra-colonies

**Owner playtest feedback · 16 December.** After seeing a natural raid, the owner wants to rethink Matabele from the ground up as a smaller project with fewer, more complex phases. Concerns include robotic scouting, uneven marching, quiet colony life, model character and how raiders and termite defenders respond to one another. The [Phase 7 interaction design](Matabele.md) records the existing baseline. Future raid depth, phase order and specific mechanics are still open.

**Matabele scout search · 16 December.** Owner approved remembering unsuccessful directions, exploring after repeated misses, responding to boundaries and retaining successful routes and real scent cues. In the isolated Phase 7 build each scout remembers up to three empty bearings and changes sector after two qualifying misses. Blind searches prefer fresh steps and stalled outbound walks switch to reachable ground. A confirmed find clears the misses. Controlled tests covered repeated empty trips and a target beyond the south wall. The 6,200-tick unassisted run saw no raid. A separate 34,000-tick run saw a natural 22-ant column and matched one captured termite to its delivery at the pile. That raid started before repeated misses. Frequency and player validation remain open.

**Phase 7 expanded sandbox · 15 December.** The isolated Phase 7 launcher now uses a separate 49 × 61 defense plot with four-high connected panes. The original save retains its old footprint. GameTests checked the perimeter and legacy save bounds, plus recovery after reopening. One unassisted seed-0 observation saw a 22-ant column muster, march out, attack, regroup and return home. No physical prey receipt was recorded in that run. Raid rules are unchanged and frequency remains unmeasured.

**Phase 7 playtest · 15 December.** The owner saw a scout fall off the defense platform. At saved tick 31,378 the sole active Matabele scout matched the major at (−16.6, −60, 64.5), beyond the west edge and 13 blocks below the walking surface. No recorded finds, trails or raids that day. This run cannot establish autonomous raid reliability. Other runs remain undiagnosed.

**[Phase 7 · Defend the nest](Matabele.md) · 15 December.** The opt-in [soldier and defense trial](Soldiers.md) is integrated in the isolated development worktree on `codex/termite-phase4`. The corrected helper search continues past unreachable workers on retry. Friendly collection is tracked separately from raid capture. The Windows build passed with 412 unit tests passing and three skipped. All 11 restart stages passed before the Java corrections, followed by 13 targeted GameTests on the corrected copy. A guided raid delivered prey once and the other branch delivered fresh grass. A separate controlled case demonstrated recovery on the attacked branch. Unassisted raid formation, same-branch recovery in a full raid, performance and player review remain open. Use `/termites trial defense` in an empty sandbox. See `docs/termite-sandbox.md` in the implementation checkout for switching scenes.

**[Phase 6 · Grow the nest](Rollout.md) · 15 December.** The [Cathedral](Construction.md) and [side passages](Underground.md) are integrated as opt-in trials in the isolated development worktree on `codex/termite-phase4`, including five portable geometry test fixtures. The build passed with 406 unit tests passing and three skipped. Independent review passed 61 regular GameTests and two three-process replays. The first ring reached 40 deposits. Jobs 456–458 used a prepared mature fixture. Start `/termites trial growth-cathedral` in an empty sandbox or compare with `/termites trial growth-control`. The owner liked the first playtest and observed a construction pause. The saved colony grew from 12 to 16 workers. At tick 27,263 the stage 1 allowance was 5.89 of the 8 required for stage 2. The last garden observation recorded zero nodules. Fixed night does not stop elapsed ticks. Autonomous full-height growth, sustained feeding and performance remain open. The owner wants the full comparison after all phases.

**[Phase 5 · Food cycle checkpoint](Phase-5-integration.md) · 15 December.** Phase 4 and the corrected food cycle are integrated in the isolated development worktree. A harvest-fed sixth worker emerged naturally. The build, 34 focused GameTests and 82 regression checks (three shared) passed. Player review remains open.

**[Phase 4 · Royal care](Phase-4-royal.md) · 15 December.** In a controlled chamber the king gathered one isolated egg and kept checking the brood until a minor nurse reached it. Five young survived two restarts. All 23 selected GameTests and the build passed. The playable founding scene is still pending. [Patch, worlds and logs](phase4-royal.zip)

**[Phase 4 · The carried tenth egg](Phase-4-eggs.md) · 14 December.** A nurse delivered the same egg through two restarts. The nursery stayed at ten. Interruption, death, repeated handoffs, distant transfer and the simulated worker cap passed in isolation. [Patch, worlds and logs](phase4-eggs.zip)

**[Phase 4 started · The first five](Phase-4-first.md) · 14 December.** In isolated trials, five founding eggs produced three minors and two majors both nearby and after returning from away. Both groups opened the entrance. Recovery and worker-cap checks passed. All 13 selected GameTests passed across two runs. The playable founding scene is still pending. [Patch and logs](phase4-first.zip)

**[Phase 3.5 playable testing sandbox](Rollout.md#playable-testing-sandbox) · 14 December.** Integrated at 2492dfc1 on codex/termite-phase3 and stabilized at f97f3717. Open Play Termites.cmd, then use `/termites trial fork`. Reset uses `/termites trial reset confirm`. The controlled report, delivery, reset and two fresh restarts passed. Full owner review remains open. See the player guide `docs/termite-sandbox.md` in the implementation snapshot.

**[Phase 3 complete in isolation](Phase-3-resume.md) · 14 December.** Trial termites kept right in narrow galleries. Five pairings completed 20 passes with no observed collision-box overlap in the final run. All 69 selected GameTests, the build and two mixed-save restarts passed. [Patch, logs and replay](phase3-close.zip)

**[Phase 3 specialists at capacity and distant loss](Phase-3-resume.md)** passed the population and restart checks. The missing form took the first open worker slot with eight soldiers sharing the 50-body limit. A distant carrier death left one identifiable item through restart and freed the other finder to cut. [Patch, saves and logs](phase3-specialist.zip)

**[Phase 3 autonomous alarm retreat](Phase-3-resume.md)** passed 31 tests and the build. Trial workers now prefer routes with less exposure to a local alarm. In both mirrored forks the exposed major took the safe exit while the other major continued its trip. Both delivered once. [Patch and logs](phase3-escape.zip)

**[Phase 3 private cargo across distance](Phase-3-resume.md)** passed four fresh server stages and the build. The same major retained its private claim through 1,400 ticks of chunk unload or loaded distant simulation. Each copy produced one confirmation and one deposit after restart. [Replay and logs](phase3-private-distance.zip)

**[Phase 3 competing patches and local alarms](Phase-3-resume.md)** passed 28 fork tests and the build. Two majors split between hay blocks. The second delivered through a safe exit while the first carrier was held. Removing one source preserved both deliveries and prevented confirmation of the missing patch. [Patch and logs](phase3-patches.zip)

**[Phase 3 private cut across restarts](Phase-3-resume.md)** passed five fresh server stages. One major confirmed the hay on returning and delivered once after another restart. In a separate copy its death left one forage item and reopened the other finder's claim without crediting the garden. [Replay and logs](phase3-private-return.zip)

**[Phase 3 independent discoveries and separate exits](Phase-3-resume.md)** passed all 24 fork checks. Two independent finders now share one initial claim. A loaded major used the opposite exit in both mirrored trials. A six-worker colony with just one major kept a nurse active. [Patch and logs](phase3-independent.zip)

**[Phase 3 recruitment and restarts](Phase-3-resume.md)** passed seven fresh server stages and 18 fork tests. Three competing foragers sent one investigator, then two cutters. Three pieces reached the garden exactly once. The opt-in trial now checks available garden space. Saved worker forms restore their scaled collision boxes before the first tick. [Patch, saves and logs](phase3-recruitment.zip)

**[Phase 3 investigation trial](Phase-3-resume.md)** passed all 18 fork tests. A minor walked home to report hay. A second major became eligible only after the investigator returned with a piece. Removing the hay prevented confirmation and preserved delivery. [Patch and logs](phase3-investigation.zip)

**[Phase 3 last-piece claims](Phase-3-resume.md)** passed 15 fork tests. Trial workers on opposite approaches now share the remaining piece limit. [Replay and logs](phase3-private-pieces.zip)

**[Phase 3 private discovery](Phase-3-resume.md)** passed four server stages. The major learned of the patch only when the minor returned.

**[Resume Phase 3](Phase-3-resume.md)** · The same major kept a cut through a restart and 1,400 sealed ticks. In a second copy it delivered once through a side passage opened by the test. All four server stages passed. [Replay and logs](phase3-return.zip)

**[Phase 3 started · permanent adult worker forms](Phase-3-forms.md) · 14 December.** Minor and major workers kept separate age, meal and injury records with identical jobs. Two restarts and 13 targeted tests passed. The 140/60 worker trial stayed within 50 active bodies. A single-entrance run stranded a load. In a separate run, opening a side exit restored harvesting.

**[Phase 2 journey checkpoint passed in isolation](Phase-2-continuity.md) · 14 December.** An empty finder reported after returning home across restarts. A loaded worker waited for nine blocked receiving spots to reopen and delivered once. In 9,600 ticks the trial delivered all 16 cuts within the active cap. All 44 selected checks, four compatibility stages and the build passed. [Two permanent worker forms](Rollout.md) are next in the proposed sequence.

**[Phase 2 interrupted raid retreat](Phase-2-retreat.md) · 14 December.** The trial kept the gallery open through a 275-tick interruption. After restart the marked carrier reached its destination with its grass, delivered once and retained one deposit across a second restart. Expiry released the workers without sealing. All nine selected checks and the build passed.

**[Phase 2 first alarm with cargo](Phase-2-carrier.md) · 14 December.** Fixed a first-contact timer overflow in the isolated trial. Loaded workers started fleeing in 20 and 28 ticks and delivered once. The original shaft control exceeded 600 ticks, the only failure among 39 checks. Both final cargo tests passed.

**[Phase 2 crowded fork and local alarm](Phase-2-crowd.md) · 14 December.** With 200 workers and 50 soldiers, three isolated comparisons recorded 44% fewer searches and 87% fewer failures in the trial. The trial stayed within 50 bodies. Tick times were mixed. The original alarm control exceeded 600 ticks, the sole failure among 37 targeted checks.

**[Phase 2 local approach trial](Phase-2-access.md) · 13 December.** When one small passage was verifiably sealed, the opposite arm stayed eligible immediately. Opening one arm restored only that side. Uncertain cases kept the shared wait. All 30 selected tests and the build passed in isolation.

**[Phase 2 blocked fork](Phase-2-fork.md) · 13 December.** A connected worker took the other arm. An isolated worker's failed search excluded a reachable tuft for 400 ticks even after the path reopened. Six fork trials each produced one delivery and a fed nymph. All 22 targeted tests passed. The shared wait remains unchanged.

**[Phase 2 danger on slopes and a blocked delivery](Phase-2-risk.md) · 13 December.** The original carrier stopped before a new obstacle, delivered with it still there and kept one deposit across restart. A reversed ramp delayed exposure until repair. Losses on a wall and ramp left one item on the preceding floor. All 15 targeted tests and both server stages passed.

**[Phase 2 wall restart and simultaneous breaches](Phase-2-wall.md) · 13 December.** The carrier unloaded mid-descent and returned in the same block with its load. Two openings exposed workers at different points along their routes while a third worker stayed hidden. All six isolated checks passed.

**[Phase 2 interrupted descent and gallery breaches](Phase-2-interruptions.md) · 13 December.** In the isolated trial, the carrier completed a descent after unloading and restarting. When a loaded tunnel opened or filled while the observer was away, the worker emerged with its cargo in five ticks. The single deposit survived another restart.

**[Phase 2 ramps, walls and return costs](Phase-2-terrain.md) · 13 December.** Seven terrain checks passed, including missing support and a reversed ramp. Checking 42 saved walks over a wall took 0.76–0.90 ms per batch at the median in two isolated runs.

**[Phase 2 saved walks and danger](Phase-2-walk.md) · 13 December.** The original moving carrier advanced five verified steps across a real chunk unload and delivered once. Wall, loss, survival and restart checks passed. Trial progress is limited to flat sections and uses conditions on return.

**[Phase 2 empty-handed finders](Phase-2-finders.md) · 13 December.** Three repeated interruptions preserved one private discovery under population pressure. Death and capture cleared it. Fixed a stale report when the finder revisits a depleted source. All nine targeted tests passed in isolation. Distant travel and risk remain open.

**[Phase 2 distance and restart checkpoint](Phase-2-distance.md) · 13 December.** The original Phase 0 cut stayed with its carrier past normal grace, through a server restart and in both chunk reload orders. One layer after each delivery. Unloaded workers still wait for their chunks. Distant travel and risk remain open.

**[Phase 2 started](Phase-2.md) · 13 December.** A frozen finder and a hidden carrier each kept their grass through simulated absence and returned with one deposit in isolated tests. Distant travel time, risk and real restarts remain open.

**[Phase 1 save checkpoint passed](Phase-1.md) · 13 December.** Legacy termites, trial termites and Matabele survived two restarts. An unsupported version stayed inactive and unchanged. Isolated implementation on codex/termite-phase1. [Journey continuity](Rollout.md) is next in the proposed sequence.

**[Phase 0 complete](Phase-0-close.md) · 13 December.** The restored colony reached six workers. Both blocked forks recovered. Item tracking reconciled 132 deliveries. Three-day trials exposed starvation and stalled harvesting. A forced test counted two meals from one layer. No gameplay fixes yet.

**[Phase 0 routes, reloads and founding](Phase-0-next.md) (13 December).** Both connected detours and both short reload orders passed. A founding colony reached six workers. Distant early credit remains open. Save compatibility is the recommended next checkpoint.

**[Phase 0 delivery and population results](Phase-0-continuity.md) · 13 December.** Restart, shared-chunk unload and hidden travel preserved the marked delivery. Distant simulation credited it early. Nine pairs completed at 200/20 and 200/50. Keep the current behavior as the control.

**[Phase 0 first measurements](Phase-0.md) · Initial results, 13 December.** Control build and 16 GameTests passed. A failed search excluded the other forager for 400 ticks in both directions. Timing trials are preliminary. No gameplay changes.

**[Implementation order and rollback plan](Rollout.md)** · Proposed 13 December. Measure the unchanged game, [follow one piece of grass](One-trip.md) and test the blocked fork. Prove save compatibility before enabling new behavior.

**[Performance planning](Performance.md) · Worker intelligence and pathfinding first.** Review the [blocked fork experiment](Worker-performance.md) and [staggered worker decisions](Worker-performance.md#staggered-worker-decisions). Start with the [code review](Code-review.md) and measure the current colony before changing behavior. [Matabele interactions](Matabele.md) and encounter-based [pairing](Reproduction.md) approved. Keep the existing raid system and the new worker model. Begin isolated gameplay trials with [the first five workers](First-workers.md). [World integration](Integration.md) is deferred until the landscape is approved and the colony is ready for world trials.

**Start here in a new chat.** This is the live design index. Read individual pages for approval status. A proposal records work already done and may still need a decision. The playable game still uses earlier colony logic.

| Topic | Working notes |
| --- | --- |
| Colony life | [Species and castes](Species-and-castes.md) · [Royal pair](Royal-pair.md) · [First workers](First-workers.md) · [Nursery](Nursery.md) · [Succession](Royal-succession.md) · [Reproduction](Reproduction.md) |
| Food and defense | [Worker intelligence](Worker-intelligence.md) · [Gardens](Fungus-gardens.md) · [Garden art](Garden-art.md) · [Soldiers](Soldiers.md) · [Matabele](Matabele.md) |
| Nest | [Cathedral](Mound-viewer.html) · [Construction](Construction.md) · [Underground](Underground.md) |
| Habitat | [Drylands handoff](Handoff.md) · [Ground](Ground.md) · [Vegetation](Vegetation.md) |

The owner chose open golden plains, red thorn country, subtle rolls and occasional large rocky landmarks. [Ground and grass](Ground.md) visual direction approved. [Large kopjes](Kopjes.html), valleys and [wildlife distribution](Wildlife-later.md) are parked.

[![Drylands concept looking toward the river](drylands.png)](Drylands.md)

Concept art for discussion. The composition compresses distance. The mound, tree forms and lighting are illustrative.

## Decisions and open questions

- [Adapting to player damage](Rollout.md#adapting-to-player-damage) (owner direction, 14 December 2026). Make the response to lava, TNT and other destructive play fun to watch. Colonies can suffer lasting losses or die. Timing remains open.

- [Soldiers and defense](Soldiers.md) — [follow the last carrier](Soldier-watch.html) through three illustrated scenarios.

- [Building from inside](Construction.md) — [play through 458 construction jobs](Inside-cathedral.html) in the approved seed 42 design.

- [Explore the revised 13-block Cathedral and five alternatives in 3D](Mound-viewer.html) or [compare the silhouettes](Mound-comparison.png). **Approved on 12 December 2026 — Variant 6, [Cathedral](Cathedral-13.png).** Keep the narrow buttresses, side chimneys and four-block central taper. The reference measures 8 × 10 × 13 blocks, including the tip.

- [Underground nest](Underground.md) — compare the existing rooms with two proposed side passages in the [interactive plan](Nest-walk.html).

- [Fungus gardens](Fungus-gardens.md) — review the underground room, comb stages and model budget. The block studies use the current four-layer limit.

- [Worker intelligence](Worker-intelligence.md) — test discovery, confirmation and delivery at a fork. Keep [the royal pair](Royal-pair.md) and nursery supplied while recruiting.

- [Nursery and caste development](Nursery.md) — keep the first five workers, raise minor soldiers before majors and show the presoldier stage.

- [Royal succession](Royal-succession.md) — a surviving royal stays with the nest. Loss of both can trigger a single attempt to raise a new pair.

- Confirmed by the owner — rebuild the termite experience, including new models, behavior, construction, food, defense and the relationship with Matabele raids. Keep useful existing systems. Two permanent worker forms, minor and major, alongside both soldier castes. Aim for a hard maximum of 13 blocks above ground for the new mounds.
- Colony balance — preserve worker efficiency. At maturity [soldiers make up 20%](Species-and-castes.md#balancing-a-small-colony) of workers and soldiers combined, giving 200 workers and 50 soldiers.
- Confirmed direction — drylands are the largest landscape. Start at the river and generally get drier going outward. Plan the habitat first. Work on isolated terrain before changing where colonies naturally appear.
- Open — exact landscape proportions, plant roster, termite species, variation between mound footprints, model timing and artist, existing-world migration, colony distribution and raid balance. The image approves none of these by itself.
- Coordination — Astra handles the termite and Matabele redesign separately. Other developers continue woodland and animal work. Coordinate before touching shared world generation, navigation or assets. No new animal interactions are assumed.

## Working sequence

| Stage | Outcome | Status |
|---|---|---|
| 1. Audit | [First investigation](../../reviews/astra-colonies-phase-1.md) and [prioritized findings](../../reviews/astra-colonies-findings.md) | Source review complete, runtime findings still to verify |
| 2. Design | [Drylands](Drylands.md), [implementation handoff](Handoff.md), [worker organization and species](../../plans/astra-macrotermes-work.md) and colony designs above | [Design-to-code review](Code-review.md) complete. [Performance proposal](Performance.md) ready for review. |
| 3. Baseline | [Measure the current colony](Performance.md#first-comparison). Record existing behavior on identical seeds before replacing it. Measure arrivals, actual food transfers, interruptions, saves and server cost | [Measurements complete](Phase-0-close.md) |
| 4. Build in small steps | Follow the [rollout](Rollout.md). Prove journeys, worker forms, recruitment and the first food cycle before expanding the nest and defenses | [Phase 3 complete in isolation](Phase-3-resume.md) · [Playable fork and restart checks](Rollout.md#playable-testing-sandbox) |
| 5. Prove continuity | Watch full colony life cycles, raids, seasonal changes, loading and long-term recovery before moving natural spawns | Planned |
| 6. [World integration](Integration.md) | Compare marked sites and natural generation on test copies before deciding placement and migration | Deferred by owner. Trial sequence proposed. |

### Model and habitat checkpoints

Choose a reference species and rough dimensions before final art. Try both workers and a soldier in a common test gallery. Verify passing, wall turns, carrying, feeding and contact with ants. Then finish the full model family, textures and clips alongside behavior. Include the royal pair, queen growth, immature stages and both soldier forms. Winged adults remain tied to the future flight milestone.

Prototype young and mature mound shapes on slopes and flats. The old profile uses 32 stages tied to height. Ensure tips stay under the new cap, preserve underground room, measure construction time and check that a worn dead mound can still host a Matabele colony. Preserve existing saves until an explicit migration is designed.

Begin with founding and division of labor. Use the first food trip to connect excavation, foraging, fungus and brood care. Expand into galleries, soldier response and Matabele raids later. Log accepted decisions separately from experiments.
