# Termites 2.0 bug search: for Astra to double check

Claude, 21 December 2026. The user asked for your second look before anything is mended. Nothing in the termites was changed.

**Read first:** [part 1, the bones](termites-2-bugs-part-1.md) and [part 2, the life](termites-2-bugs-part-2.md), in plain words. Every find with its steps and evidence: [part 1 in full](full/termites-2-part-1.md), [part 2 in full](full/termites-2-part-2.md).

**The code that was read:** the Phase 8 game in `C:\p86-stuck`, a copy with only log lines added (`AntNavigator`, `CombinedWorldProbe`), compared with the Phase 7.1 game in your `termite-phase4` folder.

**What helps most from you, in this order:**

1. Is anything on the bug list meant to be that way? Then it is no bug, and it comes off.
2. The questions in the last column. Only you know what was intended.
3. Would a repair touch how the termites look or live? Then it moves to the user's choices.
4. Finds you think are wrong. Do not lean on the word "read": 25 agents and Claude can share a mistake.

**Where** names the first places only; the full pages have the rest. **How sure:** *seen* = also shown by a test run. *Read by Claude* = agents and then Claude followed it in the code. *Read* = two agents did. *Open* = one link is not shown.

## The bugs

| Name | Weight | How sure | Where | Question for you |
|---|---|---|---|---|
| mound-1 | B | seen | Mound:933-942, BuildMoundGoal:279-283, TermiteTunnelBlock, Mound:478 |  |
| nest-1 | A | read by Claude | FungusGarden:587, NestLife:361, QueenCare:625, KingCare:120 | Mend together with garden-1. |
| garden-1 | A | read by Claude | FungusGarden:591, NestLedger:73, GardenAway:78, FoodStore:1483 | Is holding back all tips while away meant, or only for the last layer of a bed? |
| away-1 | A | read by Claude | AwayLife:493-496, AwayLife:512-520, AwayLife:682-692, WorkerHunger:61-78 | Is it right that only the hunger clock is moved on, and the trip stays as it was? |
| save-story-1 | A | read by Claude | QueenCare:270, QueenCare:295, QueenCare:704 | What torn save was the "could already have hatched" stop written for? |
| bodies-2 | A | read by Claude | Phase8Development:549-563, AwayLife:360-399 |  |
| bodies-1 | A | read by Claude | Phase8Development:565, Nest:873 | In which room should a waiting winged adult appear? |
| nest-2 | A | read by Claude | NestLedger:126-129, Nest:444-453, FungusGarden:587 |  |
| saving-1 | B | read | RaidDefence:666-684 |  |
| walking-2 | B | read by Claude | StoreFoodGoal:227-243, AntNavigator:893-908, ForagingHoles:48 | Is a longer wait between tries all right, if she keeps her load? |
| save-story-3 | B | read by Claude | LineageArrivals:42, AwayLife:397, Phase8Development:577, Brood:669 |  |
| far-story-4 | B | read | QueenCare:577, NestLife:249-262, Brood:668-678 |  |
| bodies-3 | B | read by Claude | Phase8Trial, TermiteQueenEntity, TermiteKingEntity, Phase8Development |  |
| lineage-1 | B | read | Colony:1261-1272, Colony:1319, Brood:1126-1129, ColonyManager:425-429 |  |
| care-2 | B | read by Claude | KingCare:96, Phase8Development:361-373 | How late may the king's meal be before a colony is not "recently fed"? Mending this makes flights a little more frequent. |
| flight-start-2 | B | read by Claude | Phase8FlightClock:62-68, Phase8FlightRuntime:161-163 | How long a gap after loading may be forgiven? |
| garden-2 | B | read by Claude | StoreFoodGoal:69, FungusGarden:62-65, EatGoal:78, WorkerHunger:61-76 | Should any big worker take the piece after a while, or may she lay it down? |
| flight-land-2 | B | read by Claude | Phase8FlightScene:346-358, Phase8Tandem:155-168, Phase8FlightRuntime:559-567 |  |
| flight-land-4 | B | read by Claude | Phase8Settlement:234-241, Phase8DaughterBinding:189-193, TermiteSandboxCommands:223-228 | Which part of the check for others in the plot is needed for safety? |
| flight-land-1 | B | read by Claude | Phase8Settlement:249-263, Phase8FlightScene:616-622, Phase8Arena:63-76, Phase8Household:63-64 |  |
| flight-land-3 | B | read by Claude | Phase8Settlement:266-275, Phase8FlightScene:616-622, Colony:1035-1038, Phase8Arena:57-60 |  |
| away-3 | C | open | AwayLife:477-480, AwayLife:493-496, Strays:87-95, Population:733 |  |
| bodies-4 | C | read | Phase8Trial, TermiteQueenEntity, TermiteKingEntity |  |
| bodies-5 | C | read | TermiteWorkerEntity, AbstractAntEntity |  |
| galleries-3 | C | read | HiddenTrips:232-234 |  |
| nest-3 | C | open | Nest:66, DigGoal:190-197, Mound:131 |  |
| away-4 | C | read | Population:843-844, Population |  |
| saving-3 | C | read | Colony:1241-1248, AwayLife |  |
| lineage-2 | C | read | Phase8Trial:89-97, Phase8Development:545-569, Phase8Trial:161-166 |  |
| save-story-5 | C | read | Brood:1421, Brood:1446, AwayLife:593 |  |
| save-story-6 | C | read | HiddenTrips:252, HiddenTrips:336, HiddenTrips:401 |  |
| life-story-1 | C | read | FoodStore:1382, CarryCorpseGoal, Refuse:48, Refuse |  |
| forage-2 | C | read | FungusGarden:95, FoodStore:482-513, FoodStore:866-876, StoreFoodGoal:75 | Which distance was meant, 10 or 15? |
| care-3 | C | read | QueenCare:670-673, KingCare:157-168, Colony:958-960 |  |
| flight-land-6 | C | read | Phase8FlightMotion:267-277, Phase8Development:605-622, TermiteAlateEntity:109-118, Phase8FlightRuntime:515-524 |  |
| alarm-4 | C | read | Phase8FlightRuntime:260-266, ForagingHoles:359 |  |
| forage-1 | C | read | FoodMap:51, FoodMap:263, FoodMap:323-332, FoodMap:114 |  |
| grass-story-2 | C | read | FoodStore, FoodStore:385, TermiteWorkerEntity, FrameworkLoads:37 |  |
| forage-3 | C | read | FoodStore:1532, FoodStore:1521, FoodStore:1475-1483, NestLedger:201-223 |  |
| young-3 | C | read | AntEggEntity:119-122, AntLarvaEntity:283-286 |  |
| alarm-3 | C | read | RaidDefence:747-755, Alarm:788-797, SavannaParts |  |
| alarm-2 | C | open | RaidDefence:618-625, Alarm:277-283 |  |
| flight-start-4 | C | open | Phase8FlightProgress:87-101, Phase8FlightRuntime:57, Phase8FlightClock:89-97 |  |

A = loses or doubles something, or kills a colony. B = a player would notice. C = small or rare.

`saving-1`, `away-4` and `alarm-3` are already mended in Phase 7.1 and come along with the joining.

## The user's choices, where your word is needed

| Name | Where | Question for you |
|---|---|---|
| away-2 | FieldLife:486-495, FieldLife:549, FoodCycle:125, Phase8DaughterBinding:131 | You switched unseen gathering off in handoff mode. What should a daughter live on while the player is away? |
| mound-3 | MoundAwayBuilding:39-57 | The comment calls it temporary. What is still needed before it can grow while away? |
| mound-4 | Phase8Household:61, TermiteGrowthScene:52, Mound:243-249 | Should daughters build the Cathedral? |
| lineage-3 | Phase8Trial:153-168 | Should the deadline run while nobody is near and heirs cannot take over? |
| mound-2 | Mound:478, MoundShaping | May a stage go on past a block nobody can reach? |
| lineage-4 | ColonyManager:198-207, Colony:907-925 | Is it meant that a royal who vanishes without dying is never counted as lost? |
| young-2 | Soldiers:113-121, FoodCycle:40-48, Phase8DaughterBinding:131, Phase8Development:374-375 | Was the one-soldier rule only meant for the first trial? |
| care-1 | Brood:1197-1198, NestLife:277-278, Phase8Development:385-409, Phase8FlightRuntime:226-228 | What should happen at 200 workers? |
| flight-start-3 | Phase8Development:376, Phase8FlightRuntime:194, Phase8Development:241-242 | Does "adequate food" mean never empty for one second, or well fed over a brood cycle? |
| flight-land-5 | Phase8FlightScene:313, Phase8FlightRuntime:573-580, Phase8DepartureLedger:29, Phase8Development:120-124 | How does a homeless pair end? |
| alarm-1 | RaidDefence:273-279, Phase7Trial:25-29, FoodCycle | May every 2.0 colony use the Phase 7 closing up after the joining? |

## Not read

- A dead Cathedral wearing down, and Matabele moving into it.
- The films and models of 8C, which are not in either game.
- A crash that saves only the flight scene or only the nest.

## What else Claude has made since your handoff

None of this changes how the termites look or live.

- **The trapped workers**, your open question from Phase 8: [found and explained](termites-2-trapped-workers.md), not mended. One question there is for you: should a closed nest open for its own soldiers left outside?
- **The measuring tool** you asked for: `python tools/run_report.py`, on `master`. Its first lines say how to use it.
- **Minor B and Sentry in a test game**, exactly as approved: branch `claude/termite-first-look`, folder `C:\Ant Mod\.claude\worktrees\first-look`. Sentry stays smooth. The user has not judged them yet.
- **The plan:** [Phase 9](../plans/termites-2-phase-9.md). Next is joining the two games. It needs the user's yes, and your look at the three files where they clash.

**Please write your answers in your own folder** and tell the user where they are. Claude reads them there and carries them over.

## From the driver ants joining `master` (25 December 2026)

Driver ants (`antcolonies:dorylus`) now live in new land, 48 blocks or more from a mound, and raid at night. Two lines changed so that termites and Matabele ants let them be; keep both in Termites 2.0:

- `Fights.isFoe`: an insect of another species with a colony is a foe only if it is listed or its own species has a `fight` section.
- `Raid.isPrey`: only `SavannaSpecies.MACROTERMES`, not every insect that is no Matabele.
