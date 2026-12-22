# Termites 2.0 catalogue: nest, defense, raids, land, and what is really in the game

> One agent's working list from 21 December 2026, kept as it was written. Where it disagrees with [the review](../termites-2-review.md), the review is right. Paths that point to a scratch folder no longer lead anywhere.
Compiled 21 Dec 2026, read-only. Status is one of: owner decided / owner approved the preview / proposal / awaiting review / shelved or saved for later / in a playable build.
"P86" = snapshot 348147845b67 (C:\Users\jfena\.codex\worktrees\termite-8b6). "Coded" means the code exists there behind a sandbox-only trial switch; no ordinary world runs it.
"Not found" = searched for and not seen, not proof of absence. Notes = the termites-2 folder in Astra's worktree.

## Nest and mound
| Idea | Phase / source | Status | In P86 code? |
|---|---|---|---|
| Mound cap 13 blocks | 6, Construction.md | owner decided | Yes, trial only (MoundPlan.CATHEDRAL_MAX_HEIGHT). Ordinary profile still says 32 |
| Cathedral shape no. 6, 8 x 10 x 13, 223 cells, seed 42, 458 jobs | 6, mound-study | owner approved the preview | Yes, trial only. Other seeds vary; full 13 never reached unassisted |
| Compact mouth on the top block | 6 | proposal carried out by Astra | Yes (CompactTermiteMouthBlock) |
| Build from inside, pellet by pellet, builder withdraws | 6, Construction.md | proposal carried out | Yes (BuildMoundGoal, MoundGrowth, MoundSafePassage). 435 "no-available-claim" pellet drops and 717 "gave up on spot" lines in one field log |
| Spare work window so returning workers keep a route | 8B.6 | proposal, experiment only | No. Lives in zips |
| Side passages round the queen, 12 cells | 6, Underground.md | proposal carried out | Yes (Phase6NestLinks); approaches from 8 workers, cross doors from 12 and 16 |
| 22 corner beds, centre cross kept clear (88 layers) | 6, Underground.md | proposal | Only as a first choice for major workers; everybody falls back to all 54 cells |
| Brood keeps two near corners of G1 | 6 | proposal | No. Eggs go on ANY comb first, one cell each, up to 10 cells |
| Moving grip on walls, adaptive leg animation | 6 / 8C | proposal | Not found as designed |
| Two insects pass in a one-block gallery | Passing.md | owner decided goal (Matabele); measurement only | Not tested in game. Study used a 12 mm major soldier, 10 mm is now chosen |
| Founder shaft and royal digging clips | after 8 | in a playable build (Phase 4 folder) | No, newer than P86 |
| Egg clutch model | 8C | in a playable build (Phase 4 folder) | No, newer than P86 |

## Garden
| Idea | Source | Status | In P86 code? |
|---|---|---|---|
| Comb as conveyor: fresh, ripe, old; tips picked by nurses | 5 | in a playable build | Yes (partly predates 2.0) |
| Two-person processing of forage | 5 | in a playable build (trial) | Yes, switch; logged processed=0 in the field runs |
| Warm garden look, clay rooms, walking paths | Garden-art.md, Garden-concept.png | owner approved the direction | No |
| Living comb, raised (1,192 faces) or flat (327); today 489 | Fungus-gardens.md | awaiting review | No, never opened in a game client |
| Dead young and cast skins recycled in the garden | Molting-lab / First-hatch | owner decided | Skins: not found |
| First layer of a daughter nest must be a real cut and packing | 8 | proposal carried out | Yes (Phase8StarterGarden) |

## Defense
| Idea | Source | Status | In P86 code? |
|---|---|---|---|
| 200 workers + 50 soldiers; 38 minor, 12 major | Soldiers.md | owner decided | Target coded (Phase7SoldierDemand). Best unassisted result 107 workers, 6 + 1 |
| Drum, retreat, seal behind the last carrier, wait, reopen | 7, Soldier-watch | in a playable build | Yes, minus the 7.1 repairs of 17 Dec |
| 7.1 repairs (feeding-site credit, helper release, saved signal, next post, body budget) | 7.1 | in a playable build (Phase 4 folder) | No |
| Minor soldiers clamp legs, majors meet the head-on fight | Soldiers.md | owner decided | Numbers exist for both ranks (leg_cut, clamp); no strict split |
| Staggered alarm (each reacts at its own moment) | 18 Dec | owner decided | Not found (P86 is older) |
| Third-instar helpers flee fast | 19 Dec | owner decided | Not found (P86 is older) |
| King as last defender of the chamber | Royal-pair.md | owner decided | No fighting goal on the king |
| Three royal guards | Royal-guards.md | shelved or saved for later (confirmed) | No |
| Major soldier: Hybrid jaws, E head, D thorax, A legs, 10 mm | 8C | owner approved the preview | No, offline |
| Lockjaw B2, C Fine on Swift Long legs | 8C | owner approved the preview | No, offline |
| Sentry combat clips | 8C | owner approved the preview | No, offline |
| Lava, TNT and player damage response | Rollout.md | shelved or saved for later | Not found |

## Raids and Matabele
| Idea | Source | Status | In P86 code? |
|---|---|---|---|
| Bounded raid, option B, no deep chase | Matabele.md | owner decided | Raid rules, raid goal and raid timing files are unchanged from the 13 Dec base |
| Scouts remember empty directions | 16 Dec | owner decided | Yes (ScoutMemory) |
| Rethink Matabele as a smaller, later project | 16 Dec | shelved or saved for later | No |
| Matabele Coal, blend polished | models/matabele.md | owner approved the preview | No, offline |
| Matabele Walk 01 | models/matabele-leg.md | awaiting review | No, offline |

## The land
| Idea | Source | Status | Where it stands |
|---|---|---|---|
| Open gold plains with red thorn patches | Drylands.md, drylands.png | owner decided | Master now has gold plains, red thornveld, deadwood flats, rocky steppe |
| Ground palette and seasonal ground | Ground.md | owner approved the concept | Not in P86; master went its own way |
| Vegetation set, shepherd's tree | Vegetation.md | proposal | Partly overtaken: master has its own plants |
| Kopjes 8, 13 or 18 blocks | Kopjes.html | shelved or saved for later in the notes | Built on master in rocky steppe |
| Valleys, wildlife spread | Wildlife-later.md | shelved or saved for later | Animal spread is built on master |
| Wild mounds in the new lands | our side | waiting for 2.0 (tag no_mounds_yet) | None yet |
| Abundant dry grass as the ordinary test field | 18 Dec | owner decided | Simulation patch in C:\p86-savanna, not P86; density is synthetic |

## Families (needed to read the above)
| Idea | Status | In P86 code? |
|---|---|---|
| Flights, pairing, daughter nests, succession | built by Astra, sandbox trial, not in the owner's launcher | Yes |
| 150 living workers before the first flight | rule kept (8B.6) | Yes (Phase8Development.WORKER_THRESHOLD); never reached unassisted |

## Garden arithmetic (numbers from macrotermes.json in P86 and the four 18 Dec logs)
- 6 rooms x 9 cells x 4 layers = 216. Up to 10 young each block one cell: 176 left for new forage. A blocked cell still gives tips.
- One layer gives at most one tip. A layer is fresh about 0.5 day, ripe very briefly, then old for up to 3 days on average unless eaten.
- Cost of one worker: 2 tips for the egg + 5 for the larva, plus her own young meals.
- If the garden is always full: flow per day = (layers + 3 x old layers eaten per day) / 3.5. With 176 and about 20 eaten: about 67. Measured from day 10 on: 61, 62 and 65 deposits a day.
- Rebuilt fill from the logged deposits (comb.py, an estimate): daily peaks level off at 166 to 195 layers in all three field households from day 10 on, three quarters of it old comb, while workers rose from about 65 to 107.
- With only the 22 corner beds (88 layers) the same sum gives about 42 a day.
- If old comb lasted 1.5 days instead of 3: about 100 a day. Untested, and a balance call.
