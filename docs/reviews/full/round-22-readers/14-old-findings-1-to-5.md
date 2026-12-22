
## The verdicts

**By verdict** (84 of 160): still true, costs only 44, still true, a player could notice 24, not settled 10, Astra's 3, gone 2, a player can meet it after all 1.

| Number | Verdict | Why |
|---|---|---|
| R1-5 | still true, costs only | `QueenCare.java:221` still rolls the queen's own dice for what is laid |
| R1-6 | still true, costs only | `DangerMap.java:31`, `Neighbours.java:25`: the class still does what the finding says, no effect in play |
| R1-15 | still true, costs only | `FoodStore.java:1141-1144` loads without clearing first; `seedsDropped` (111-115) is read by nothing |
| R1-23 | still true, costs only | `NestWalls.java:175`, `:473` |
| R1-25 | still true, costs only | `Nest.java:1028-1040` and `NestWalls.java:586-597`: two answers to one question |
| R1-31 | not settled | needs the tick time and the autosave size in a big explored world: `ColonyManager` ticks every colony however far, and `AwayLife.java:445` marks the save as changed every away second |
| R1-32 | still true, costs only | `AwayLife.java:410-413` clears the report of what happened away as soon as someone is back; the gallery part of the finding is mostly covered by `GalleryCatchUp.java:39-41` |
| R1-33 | still true, costs only | `Colony.java:517-520` |
| R1-34 | still true, costs only | `ColonyParts.java:27-28`, `:37-41`; `Colony.java:31-35`, `:426` |
| R1-38 | gone | one judge of rain now: `Colony.rainsNow` (`Colony.java:555`), made by the fix of R5-60 |
| R1-39 | not settled | the searches are still there (`Brood.java:160-162`, `:311`, asked by `QueenCare.java:366`, `:410`, `:458`; `AwayLife.java:320` only now and then); needs a tick measure with many far colonies |
| R1-40 | still true, costs only | `AwayLife.isHere` (`:173`) is asked again in `Population.java:452` and `FungusGarden.java:366` |
| R1-41 | still true, costs only | `Brood.raiseFoundingBatch` (`:207-239`) has no "is the colony away" check, but it shares its egg count and clock with the away numbers (`:386-406`), so no egg is laid twice |
| R1-49 | a player can meet it after all | a colony insect that steps into a Nether portal is lost for good and its colony counts it for ever: `AbstractAntEntity` has no portal rule, `ModEvents.java:45-47`. See below |
| R1-50 | still true, costs only | `Nest.java:44`, `:1247`: the progress of the block being dug is not saved, one block's digging at most |
| R2-4 | still true, costs only | the navigator's `follow` is called only by `LegsTests` (115, 588, 671) |
| R2-5 | still true, costs only | `AntNavigator.java:714` builds a debug text at every plan; `:1006`, `:1014`, `:1020` |
| R2-6 | still true, a player could notice | half: the heading is saved now (`AbstractAntEntity.java:3083`, `:3117`), the ceiling side and channel wall are not (`:3079-3084`): an ant may lie wrong for a moment after loading |
| R2-10 | still true, a player could notice | tiny: a walk may cut a corner over a one-block gap, since the short cut is checked for room and not for ground (`AntNavigator.java:1764-1766`, `:1845`) |
| R2-12 | still true, costs only | `AntNavigator.java:1932-1934` still overwrites the place chosen beside an opening; whether it shows was not settled |
| R2-13 | still true, costs only | `AntNavigator.java:1981`, `:2291`, `:2317`, `:2340`, `:2352` |
| R2-15 | still true, costs only | `AntNavigator.java:1321-1322` ignores pushes under 0.01; I found no way for a player to meet it |
| R2-16 | not settled | the repeat searching is fixed (`AntNavigator.java:720-733`, `:904-929`); one hopeless search may still take 6,000 steps (`AntPathFinder.java:77`, once measured at 36 to 57 ms). Needs a count of how often in play |
| R2-18 | not settled | mostly fixed: wet mud costs 4 (`SavannaMudBlock.java:100`); a blocked step still costs 50 (`AntNavigator.java:711`). Needs the length of detours round one ant standing still |
| R2-23 | still true, costs only | `AntPathFinder.java:409-411`; the comment at `:266` is wrong |
| R2-25 | still true, costs only | the leftovers it lists are still in `nav` |
| R2-26 | still true, costs only | `Route.hasFall` (`:68`) and two public costs (`:65`, `:72`) |
| R2-27 | still true, costs only | gaps in the tests; `SoftGroundSearchTest` closed one of them |
| R2-29 | still true, costs only | `AntNavigator.java:2291` and on hand the size over; `DoorwayMotion.java:48-60` is right for every size used today |
| R2-34 | still true, costs only | `AbstractAntEntity.java:2733`, `:2759` |
| R2-35 | still true, costs only | comments: `AbstractAntEntity.java:2441`, `DoorwayMotion.java:152` |
| R2-36 | still true, costs only | `DoorwayMotionTest` still proves little; a smaller body is tested now (`:79`) |
| R2-39 | gone | `Errand.gaveUp` (`:219-232`) and `BuildMoundGoal.walkToSpot` (`:226-250`) try one spot at a time and stop, by the fix of R5-8 |
| R3-1 | still true, a player could notice | small: after loading, a staggering ant is no longer slowed (`AbstractAntEntity.java:908-940` never puts the slowness back; `:1545-1548`) |
| R3-2 | still true, costs only | `AbstractAntEntity.java:3176-3182`: an insect named `film:...` poses; a hook for our own films |
| R3-3 | still true, costs only | both tests are still there: `WoundOddsTest` 24-41, `RaidRulesTest` 134 |
| R3-4 | still true, costs only | unchanged |
| R3-5 | still true, a player could notice | a stung insect's load vanishes instead of falling (`AbstractAntEntity.java:1563`) |
| R3-6 | still true, a player could notice | small: `NestDefence.java:355` against `:268` |
| R3-7 | still true, a player could notice | small: `AbstractAntEntity.holds` (`:1770-1771`) does not ask whether the holder is itself down |
| R3-8 | still true, costs only | `AbstractAntEntity.java:2553-2555` |
| R3-9 | still true, a player could notice | barely: `AbstractAntEntity.java:1538`, saved at `:3053`, is never lowered |
| R3-10 | not settled | half fixed: the look is once a second (`FightGoal.java:211-212`); the shut-in answer is not shared (`:477`). Needs its cost in a big fight |
| R3-14 | still true, a player could notice | `FleeGoal.java:79-88`: the fleeing worker sets off a moment late |
| R3-15 | still true, costs only | `FightGoal.java:502-514` and `WoundCareGoal.java:139-149` hold the same code twice |
| R3-16 | still true, costs only | `AbstractAntEntity.java:2355`, `AntWanderGoal.java:86`, `:96`, `:194`, `GoInsideGoal.java:46`, `StandByQueenGoal.java:31-37` |
| R3-17 | still true, costs only | `WoundCareGoal.java:124-126`, `AntWanderGoal.java:135`, `FightGoal.java:223` |
| R3-20 | still true, a player could notice | a colony nobody watches digs and cuts twice as fast as the insects you watch (`BuildLife.java:38`, `FieldLife.java:56` against `DigGoal.java:30`, `ClipGrassGoal.java:39`). Waits for the owner |
| R3-21 | still true, a player could notice | nothing in the framework asks the game rule `mobGriefing`: termites eat a player's hay bales with it switched off |
| R3-25 | still true, costs only | `DigGoal.java:93-104`; `ColonyHooks.java:239` is changed by no species |
| R3-26 | still true, costs only | `Errand.java:49-57`, `StoreFoodGoal.java:43`, `MouthToMouth.java:94` |
| R3-27 | still true, costs only | `FeedLarvaGoal` and `FeedQueenGoal` (searched, not read again line by line) |
| R3-28 | still true, a player could notice | a small snap as two ants begin a feed (`MouthToMouth.java:95-101`) |
| R3-29 | still true, costs only | unchanged |
| R3-30 | still true, a player could notice | one lost try: `GoInsideGoal.java:63-76`, `WaitAtNestGoal.java:51-65`, `StayWithQueenGoal.java:63-75`, `QueenToRoomGoal.java:64-70` plan their walk in the question, not in the start; `FleeGoal.java:98-110` is fixed |
| R3-33 | still true, a player could notice | the same thing as R3-20: only four framework goals ask to run every tick |
| R3-34 | not settled | needs a count of the goals' questions and their time, by day, in a full nest |
| R3-36 | still true, a player could notice | half: the lost load (R3-5) is left; the meal in the jaws is fixed by `EatGoal.eatUp` (`:140-149`) |
| R3-40 | still true, a player could notice | `Fights.java:147-150`: of many bites in one half second only the hardest counts, as for every mob. Waits for the owner |
| R3-41 | still true, a player could notice | `Fights.squeeze` (`:172-181`), `Clamp.java:169-175`, `:221-225`. Waits for the owner |
| R3-42 | Astra's | raid code; and it needs a line per raid in a soak |
| R3-43 | still true, a player could notice | the same thing as R3-1; `Clamp.java:330` also starts its count again at 400 after loading |
| R3-44 | Astra's | the same death code in `MatabeleEntity.java:483`, `TermiteWorkerEntity.java:224`, `TermiteKingEntity.java:187` and the soldier; costs only |
| R3-45 | still true, a player could notice | `NestDefence.fair` (`:100-102`) and `Fights.java:138-144` never ask for Peaceful: ants bite a player there. Waits for the owner |
| R4-2 | not settled | partly eased: up to two more drawings of an animal with a mud coat (`MudCoatLayer.java:38-59`). Needs frame time beside a muddy herd |
| R4-3 | not settled | `YoungPaleLayer.java:32-47` draws a young insect twice at any distance. Needs frame time in a nursery |
| R4-4 | still true, costs only | `ClampedHeadLayer.java:69` |
| R4-6 | still true, costs only | `MudCoatLayer.java:62-70` |
| R4-7 | still true, costs only | `MudCoatLook.java:27`, `:63`, `YoungPaleLayer.java:26`, `:41`: kept pictures are never dropped; a few of them |
| R4-8 | still true, costs only | `LostLegRenderer.java:71-76` |
| R4-9 | still true, a player could notice | bits of mud fly off a clean animal too (`SavannaMudBlock.java:249-271`). Waits for the owner |
| R4-14 | still true, costs only | `BullfrogRenderer.java:171-174`; nothing else uses that part today |
| R4-15 | not settled | `FlyCloudRenderer.java:174-199`, `:227-229`. Needs frame time beside several fly clouds |
| R4-17 | still true, a player could notice | a footprint can hang in the air over a ledge (`MudFootprints.java:67-71`, `:76-85`) |
| R4-21 | not settled | `GroundBend.java:115-172`, asked by `CrocodileModel.java:105-107` and `MonitorModel.java:146-148`. Needs frame time beside several |
| R4-22 | still true, costs only | `CrocodileModel.java:47-67` |
| R4-27 | Astra's | true: a young queen's look on the walk (`TermiteQueenModel.java:78-85`) |
| R4-29 | still true, a player could notice | a swing or an arrow passes through a head that is dipped to drink or graze (`HitChain.place`, `:104-117`). Waits for the owner |
| R4-30 | still true, a player could notice | the crocodile's and monitor's body snaps to the ground's shape as you come near (`CrocodileModel.java:102-104`, `MonitorModel.java:131-139`, `GroundBend.java:118-120`) |
| R4-32 | still true, a player could notice | a buffalo or lion killed on a slope snaps level as it dies (`StandTilt.java:61-64`, `BuffaloModel.java:82`, `LionModel.java:89`). Waits for the owner |
| R4-34 | still true, a player could notice | a dying hippo's head goes on turning after you for a second (`HippoModel.java:55`, `:64-87`; `HippoEntity.java:692`) |
| R4-35 | still true, costs only | `LionModel.java:89`, `MonitorModel.java:120`, `HippoModel.java:69` |
| R4-36 | still true, costs only | `MonitorModel.java:100`; the half in `TermiteQueenModel.java:24-28` is Astra's |
| R4-37 | still true, costs only | `MonitorModel.java:101-103`, `:129-130` |


## Not reached

Still to do: R4-18, R5-7, R5-68, R5-73, R5-10, R5-12, R5-15, R5-16, R5-18, R5-25, R5-27, R5-71, R5-72, R5-74, R5-76, R5-77, R5-78, R5-79, R5-81, R5-83, R5-84, R5-88, R5-9, R5-11, R5-17, R5-22, R5-62, R5-66, R5-67, R5-87, R4-11, R4-19, R4-20, R4-31, R5-13, R5-26, R5-28, R5-70, R5-82, R4-5, R4-10, R4-16, R4-33, R5-29, R5-30, R5-31, R5-32, R5-33, R5-34, R5-35, R5-36, R5-37, R5-38, R5-39, R5-40, R5-41, R5-42, R5-43, R5-44, R5-45, R5-46, R5-48, R5-49, R5-51, R5-85, R5-86, R5-89, R5-90, R5-91, R5-92, R5-93, R5-94, R5-95, R5-96, R5-97, R5-47.
