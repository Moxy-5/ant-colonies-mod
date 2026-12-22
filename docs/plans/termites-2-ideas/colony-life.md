# Termites 2.0 colony life: fuller catalogue (scratch input for the coordinator, 2026-12-21)

> One agent's working list from 21 December 2026, kept as it was written. Where it disagrees with [the review](../termites-2-review.md), the review is right. Paths that point to a scratch folder no longer lead anywhere.

N = C:/Users/jfena/.codex/worktrees/astra-colonies/Ant Mod/docs/projects/termites-2/
Labels: OWNER = owner decided; PREVIEW = owner approved the preview (offline, not in the game); PROPOSAL; AWAITING review; LATER = shelved or saved; BUILD = runs in the isolated sandbox build only.
README says "The playable game still uses earlier colony logic", so nothing here is in the ordinary game.

## A. Phase by phase

| Phase | Question | Proved | Surprise | Carried on | Left behind |
|---|---|---|---|---|---|
| Design, 12 Dec (astra-macrotermes-work, astra-colonies-phase-1, -findings, Code-review) | Why do jobs and raids go visibly wrong? | By reading code only: different parts answer different questions about one event | Food can be credited from empty land while away; a retreat that is cut short clears its orders as if it arrived | "Keep the framework, redesign how jobs finish" | Raid pickup and delivery accounting, ranked first there, was overtaken by later work |
| 0, 13 Dec | What does today's game really do? | 132 trips reconciled piece by piece; founding reaches five workers | One failed search hides a plant from everyone for 400 ticks; away credit before delivery; harvest stops after night one with plants left | Per-piece receipts | One layer counted as two meals (forced test); 44 of 64 daytime failed searches were StandByQueenGoal ("daytime queen attendance"), never followed up: see D1 |
| 1 | Can a trial colony be saved safely? | Colony version; unknown version kept inactive and unchanged | An unread queen could found a second colony | Version flag | Migration design |
| 2 (13 notes) | Can one journey survive absence, walls, danger, crowding? | Yes for the tested cases; cap overrun 52 back to 50 bodies; first deposit tick 2,041 to 476 | FleeGoal timer overflow: first alarm never causes flight; seals placed with nobody there | Saved return walks, one danger draw per return | Missing plugger reassignment, lasting pursuit; overflow still open for ordinary colonies (round-22 R22-8) |
| 3 | Do two permanent worker forms and recruitment work at a fork? | Private find, report, one investigator, major confirms, others join | The colony's own mound sealed its only approach | Forms, keep-right passing | Fully sealed forks |
| 3.5, 14 Dec | Can the owner play it? | Play Termites.cmd and /termites trial fork; owner's first impression positive | none | Sandbox pattern | "Full hands-on review remains open" |
| 4 | Do the first five come out in the right mix and does care work? | 3 minor females, 2 major males; two-egg recovery, no third batch | Incubation pauses while carried (a trial choice) | Sex and path fixed at laying | Mid-molt restart, reverse mix, loss of the only cutter |
| 5, 15 Dec | Does food turn into the next worker? | Garden-fed sixth worker at tick 31,318 after 43 deposits; first minor soldier | Shortage run held at five without collapse | Food cycle | Long shortage |
| 6, 15 Dec | Does it build a real home? | Cathedral and side passage opt-in trials | Owner saw building pause (5.89 of 8 allowance, no nodules) | 13-block Cathedral | Full-height growth by itself never shown |
| 7 / 7.1, 15-17 Dec | Can it defend and recover? | Guided raid delivered prey once; four seeds recovered an attacked branch | Danger halves only every 24,000 ticks, so recovery can take days | Scout memory of three empty bearings (owner approved 16 Dec) | Raid frequency; Matabele redesign deferred by owner |
| 8 / 8B.5 / 8B.6, 17-18 Dec | Can it grow by itself to flights and a daughter colony? | Guided flight and founding scenes; big grass fields give 104-107 workers against 20-21 | 405 of 410 empty pickups were nurses racing for one tip; paid meal shares with no place to eat; "home" cells under the floor | Abundant fields are the ordinary test (owner, 18 Dec) | None of the 8B.6 patches accepted; zero flights from a natural run; 150 never reached |
| 8C, 18-21 Dec | What should each member look and move like? | Largest body of approved previews | Batches grew as each gesture asked for a companion | Reuse gestures, code handles routine choices (owner, 21 Dec) | No clip tested in Blockbench playback or the game |
| 9 | Does it hold with several colonies, viewers, weather, absence? | not begun | | Owner: after the model family | |

There is no Phase-6 or Phase-7 note in N; README entries are their only record.

## B. Colony-life ideas and status

OWNER: two permanent worker forms and both soldier castes; 13-block cap and Variant 6 Cathedral; 200 workers with soldiers 20% of workers plus soldiers (50); both royals dead gives one attempt at a new pair, survivor stays; pairs form on meeting, siblings may pair without penalty; egg opaque until the last stage, shells recycled by nurses, king saves the first five; hatch attended if a nurse is near and possible without one; feeding replaces the bath; larvae grow gradually independent; Dumpling as first instar; king is last defender and only he wears a crown; staggered alarm (not built); minor soldiers clamp legs, majors fight head to head; collector slip 15% at three pieces, 65% regrip; traffic jam very rare; three Royal Guards (later); player damage as fun (timing open); abundant fields; models before Phase 9.
PREVIEW: worker growth look; mutual grooming; rest; exhausted forager; garden handoff; Little Shadow; I'm Helping; Skedaddle; Copycat; First Delivery; royal feeding; king's meal; egg pickup; whole chamber; royal visit; first duet; 14 colony turns; ten Sentry batches; Marzipan batches 1-4, 7, 9 (give it one more look), 10, Make a Little Room; adult brace; nurse approaches.
PROPOSAL: age preferences and cutoffs; 140/60 minor/major workers; 38/12 minor/major soldiers; first-minor-soldier rule; temperament from the UUID; nursery rescue ranges; side passages and 22 beds; flight numbers (150 workers, dry day then rain, two dusks); tandem walk; king carries the fungus starter; queen growth pacing; the whole decision-timing plan (Worker-performance trials A-C, 32 route records); One-trip playtest ("no results yet").
AWAITING: Overworked; sleepy stretch; their first egg; Marzipan batch 11 (batch 8 paused); living comb packs; first dig and shaft (dig approved).
LATER: awkward corner; cooperative hauling; New Shoulders; Two at a Time; newborn bath; mandible grip; Wait for Me; chase beyond the door; temperament into adulthood; Molting Lab and Growing Pains (no clips built); Royal Guards; Matabele redesign; world integration; joint sound pass.
BUILD: fork, founding, shortage, growth-cathedral, growth-control, defence, lineage and flight scenes.

## C. Realism

Backed by a source the notes cite (I did not re-open the sources): minor workers female, major workers male, soldiers female; three larval stages, no pupa, helpless presoldiers; in M. bellicosus minors explore and build, majors cut; young inside, old outside; king carries the fungus in M. bellicosus; flights near dusk after rain; soldier drumming relays; replacement royals occur.
Openly labelled game choices: one-attempt succession, widowed queen's one brood cycle, meal numbers, a layer ageing when it yields, flight thresholds, room layout, first-five guarantee, incubation pausing.
Weak, or presented more firmly than its support:
- Soldiers at 20%: the review the notes cite gives about 5 in 100. An honest owner choice, but not realism. The JSON still holds 0.1 per worker.
- Grooming kings and "comforting" come from Reticulitermes. The page says so; clip names do not.
- King as armoured last fighter, Royal Guards with venom: fantasy. The owner should name them as exceptions to "strictly real".
- UNCHECKED, from memory: Macrotermes foragers may carry much of the food in the gut and lay it as faecal pellets, so whole stalks in the jaws would be a readable stand-in.
- UNCHECKED, raised in C:/Ant Mod/docs/reviews/termites-2-plan-review.md point 7: M. bellicosus passes its fungus through the king and may not raise mushrooms; the plan keeps both. I found no answer in Fungus-gardens.md.

## D. New evidence from this review (all from existing logs)

D1. Two trapped nurses explain the starvation and most slow ticks in the two-household field run.
Source: C:/p86-savanna/build/pairField/1/logs/latest.log. Scripts: goals.py, stuck.py, link.py here.
- StandByQueenGoal is 49.4% of all route-search time in that run: 3,540 failed searches. In every other long log I read it is 0 or 1.
- Failures per 1,000 ticks: in the 10,000 ticks before either worker existed 0; only dd7994f0 alive 10.6; both alive 41.2; only a289638c alive 30.9; next 10,000 ticks 7.4 and fading; then 0 for 60,000 ticks. 10.6 + 30.9 = 41.5. Failures start about 4,700 ticks after dd7994f0 emerged, and double about 8,000 ticks after a289638c emerged. Both are before a first meal is due at 24,000.
- One shorter episode (+170,700 to +182,300, 160 failures) came before both and ended without a death.
- Those are the two workers that starved at +272,449 and +296,136, each exactly 72,000 ticks after its only meal clock started. Phase-8-savanna-results.md calls the cause unresolved.
- Failed searches of about 6,000 steps mean the search hit its cap in a large space. That fits a worker shut outside, or in a big network with no way to the queen. The log has no positions, so where they were is NOT known.
- The match is by timing and adding up; the log does not name the searching worker.
- A third episode runs from +367,000 to the end of the run and was never resolved.
- StandByQueenGoal.standInTheCourt asks for her court place and, if refused, at once for the queen herself: two capped searches in one tick, every 40 ticks.

D2. Computer load inflated the tail. pairField ran beside other servers until 06:35:01.
Same time of day, one day apart: median longest search, in windows with a failure, 26.0 to 18.2 ms; mean tick 6.13 to 5.32 ms; windows over 50 ms 48.5% to 17.0%, although the insects rose from 148 to 160. (Trapped nurses also fell from two to one between the two spans, so the drop in over-50 windows is NOT from load alone. The time per capped search is the cleaner comparison.)
Of 288 slow windows without the observer, 226 hold two or more failed queen searches (195 of 575 such windows while sharing, 31 of 284 alone); 62 do not.

D3. My garden-is-full explanation is weaker than I reported.
Tested against real garden counts in C:/p86-twenty/garden.csv: fresh and ripe layers match, old comb was overestimated, total 1.4 to 1.7 times too high, because young workers eat old comb when there are no tips. Corrected for the field runs, nightly peaks from +216k are about 157 to 198 layers against a limit of 176 to 216. "Full" is possible, not shown. The field worlds were cleared before saving, so real stock cannot be recovered. It needs a new run that logs free layers and why a forager was refused.

D4. Peer checks. 3,903 windows, 196 with the observer, 3,707 without, 288 over 50 ms: confirmed. Code is P86 plus six changed files and one new: confirmed. The FoodStore and WorkerFood edits are counters and an observer hook only; no rule changes seen in them. The simulation patch enlarges the arena and adds fields, as intended.

## E. Contradictions and loose ends

- Soldier rate: owner 20%, code 0.1 (15 minor + 5 major at 200). Rounding each rank alone at 0.25 gives 51, not 50.
- The flight gate wants both royals fed within 24,000 ticks, but the king only asks for food after 24,000.
- Statuses differ between README and Phase-8C lists (First Delivery, Copycat, Little Shadow approved in one, awaiting in the other).
- "Royal Guard" names both a major head design and the later minibosses.
- Several Sentry jaws are "selected" in turn; clamp and passing studies were checked on B2 only.
- Major soldier length 12 mm in the live table, 10 mm approved. King 14 mm (founder) and 20 mm (mature).
- Rollout asks for the full game suite; CLAUDE.md allows that only on the owner's word.
- Faults with no accepted fix: tip pickup race; stranded paid shares; home cells under the floor; closed work windows; double-counted layer (Phase 0); danger lockout; first-alarm overflow; mound sealing its own approach; trapped nurses (D1).
- From C:/Ant Mod/docs/reviews/round-22-notes-for-astra.md, also relevant to stability: R22-1 (a torch in the queen's room starves her), R22-7, R22-26, R22-36 (one block or animal stops digging), R22-27, R22-28 (dedicated-server restart can starve workers that were out).
- Never seen: a cold restart of a field session; a natural flight; natural growth to 150.
