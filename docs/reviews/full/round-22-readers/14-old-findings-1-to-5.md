# Reader 14: the old findings of rounds 1 to 5, settled

**Files read** (the parts each finding names, not whole files, unless said):
`docs/OPEN-BUGS.md`, the full text of the 160 findings in `docs/reviews/full/round-01` to `round-05`, `docs/DESIGN.md` (three lines).
Framework, colony: `AwayLife`, `Brood`, `Colony`, `ColonyHooks`, `ColonyManager`, `ColonyParts`, `DangerMap`, `FieldLife`, `FoodStore`, `ForagingHoles`, `BuildLife`, `GroundReader`, `Neighbours`, `Nest`, `NestLedger`, `NestLife`, `NestWalls`, `Population`, `QueenCare`, `Watchers`.
Framework, bodies, legs and fights: `AbstractAntEntity`, `Clamp`, `AntNavigator`, `AntPathFinder`, `DoorwayMotion`, `Errand`, `Route`, `Fights`, `NestDefence`, `HitChain`, `GroundBend`, `AntAnimationController`, `Attention`, `ModEvents`, and the goals `AntWanderGoal`, `ClipGrassGoal`, `DigGoal`, `EatGoal`, `FightGoal`, `FleeGoal`, `GoInsideGoal`, `MouthToMouth`, `QueenToRoomGoal`, `StandByQueenGoal`, `StayWithQueenGoal`, `StoreFoodGoal`, `WaitAtNestGoal`, `WoundCareGoal`.
Framework, drawing: `AntRenderer`, `InsectModel`, `ClientEvents`, `BodySizes`, `ClampedHeadLayer`, `YoungPaleLayer`, `LostLegRenderer`.
Savanna, colony: `Alarm`, `BarePatches`, `DeadMounds`, `DeadWoodCall`, `DeadWorks`, `FeedingGallery`, `FungusGarden`, `Galleries`, `GalleryCatchUp`, `GalleryUpkeep`, `GalleryWeb`, `GardenAway`, `HiddenTrips`, `HoleTurns`, `KingCare`, `Mound`, `MoundAwayBuilding`, `MoundGrowth`, `MoundPlan`, `MoundShaping`, `MoundWear`, `Mushrooms`, `NewLandMounds`, `Raid`, `RaidDefence`, `Soldiers`, `SavannaNumbers`, `SavannaParts`.
Savanna, bodies, goals and blocks: `MatabeleEntity`, `TermiteKingEntity`, `TermiteQueenEntity`, `TermiteWorkerEntity`, `BuildMoundGoal`, `DefendGoal`, `PlugHoleGoal`, `RetreatGoal`, `ShapeMoundGoal`, `HippoEntity`, `SavannaMudBlock`, `TermiteHoleBlock`, `TermiteMoundBlock`, `TermiteTunnelBlock`, `TreeLeavesBlock`, `SavannaEvents`.
Savanna, drawing: `BuffaloModel`, `BullfrogRenderer`, `CrocodileModel`, `DoumModel`, `FlyCloudRenderer`, `FlySwarm`, `HippoModel`, `LionModel`, `MonitorModel`, `MudCoatLayer`, `MudCoatLook`, `MudFootprints`, `OtterModel`, `StandTilt`, `TermiteQueenModel`.
Data and tests: `macrotermes.json`, `structure/termite_mound.json`, the tag `termite_wood`; `DoorwayMotionTest`, `LegsTests`, `RaidRulesTest`, `TermiteNewLandTests`, `WoundOddsTest` (parts); other tests only searched by name.
Minecraft's own: `LivingEntity`, `NetherPortalBlock` (the portal parts).
The game's own logs in the play folder (`run/logs`), only the `[new-land]` lines, for R5-7.

**How it was done:** by reading and searching. Nothing was run, built or measured, apart from counting log lines for R5-7. Every row names the place in today's code that was looked at.

**What the verdicts mean:** *gone*: today's code no longer does this. *Still true, a player could notice* and *still true, costs only* (it costs us when building; no player sees it). *Not settled*: needs a measurement, named in the row. *Astra's*: still true (or the part named is), but in termite, mound or Matabele code that is being redesigned; the row says whether a player sees it and whether its cost was ever measured.

**The short of it:** hardly anything went away by itself: two are gone. One is more serious than its grade, a Nether portal near a nest (R1-49). Nearly half of the list (70) belongs to Astra's redesign and can wait for it.

## The verdicts

**By verdict** (160 of 160): Astra's 70, still true, costs only 48, still true, a player could notice 26, not settled 13, gone 2, a player can meet it after all 1.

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
| R3-45 | still true, a player could notice | in Peaceful the nest's defenders still pour out and chase, and their sting does nothing (`NestDefence.fair`, `:100-102`; `Fights.java:138-144`). Waits for the owner |
| R4-2 | not settled | partly eased: up to two more drawings of an animal with a mud coat (`MudCoatLayer.java:38-59`). Needs frame time beside a muddy herd |
| R4-3 | not settled | `YoungPaleLayer.java:32-47` draws a young insect twice at any distance. Needs frame time in a nursery |
| R4-4 | still true, costs only | `ClampedHeadLayer.java:69` |
| R4-5 | still true, costs only | the drawn size is still set only by the renderer (`AbstractAntEntity.java:3494`, `:3574`; `AntRenderer.java:124`); a one-tick pop at most, likely too small to see |
| R4-6 | still true, costs only | `MudCoatLayer.java:62-70` |
| R4-7 | still true, costs only | `MudCoatLook.java:27`, `:63`, `YoungPaleLayer.java:26`, `:41`: kept pictures are never dropped; a few of them |
| R4-8 | still true, costs only | `LostLegRenderer.java:71-76` |
| R4-9 | still true, a player could notice | Minecraft's own pigs and cows get a mud coat nothing draws, and shed bits of mud while looking clean (`SavannaMudBlock.java:249-271`). Waits for the owner |
| R4-10 | still true, costs only | the stale comments are still there: `AntRenderer.java:39`, `InsectModel.java:16`, `ClientEvents.java:15`, `BodySizes.java:16`, `:52` |
| R4-11 | still true, costs only | half: the strike ride has its unit test now (`StrikesRideTest`); lost legs, the clamped head and the pale coat still have no check of their drawing |
| R4-14 | still true, costs only | `BullfrogRenderer.java:171-174`; nothing else uses that part today |
| R4-15 | not settled | `FlyCloudRenderer.java:174-199`, `:227-229`. Needs frame time beside several fly clouds |
| R4-16 | still true, a player could notice | rare: a fly held on the tongue is hidden for 1.5 s and then flies out of the frog's mouth (`BullfrogRenderer.java:200-201`, `FlySwarm.java:264-265`) |
| R4-17 | still true, a player could notice | a footprint can hang in the air over a ledge (`MudFootprints.java:67-71`, `:76-85`) |
| R4-18 | still true, a player could notice | half fixed as noted (6.5 ms a frame for a full river): far animals still work out every pose at every frame (`PoseMemory` is used only by `InsectModel`), and drawing distances are as they were |
| R4-19 | not settled | still reads the speed note as text at every frame (`AntAnimationController.java:129-140`, `:233-237`). Needs frame time with 60 walking insects; the fix (remember it) is small and safe without measuring |
| R4-20 | not settled | `AbstractAntEntity.java:2784-2791`, `:2889-2904` still search at every tick, seen or not. Needs the screen's tick time beside two colonies |
| R4-21 | not settled | `GroundBend.java:115-172`, asked by `CrocodileModel.java:105-107` and `MonitorModel.java:146-148`. Needs frame time beside several |
| R4-22 | still true, costs only | `CrocodileModel.java:47-67` |
| R4-27 | Astra's | true: a young queen's look on the walk (`TermiteQueenModel.java:78-85`) |
| R4-29 | still true, a player could notice | a swing or an arrow passes through a head that is dipped to drink or graze (`HitChain.place`, `:104-117`). Waits for the owner |
| R4-30 | still true, a player could notice | a crocodile's or monitor's body, legs and tail snap to the ground's shape in one frame as you come near (`CrocodileModel.java:102-104`, `MonitorModel.java:131-139`, `GroundBend.java:118-120`) |
| R4-31 | not settled | `DoumModel.java:60`, `:91-103`: still 24 kept looks. Needs the time of one chunk redraw in a palm grove |
| R4-32 | still true, a player could notice | a buffalo or lion killed on a step straightens level at once and falls with one end over the drop (`StandTilt.java:61-64`, `BuffaloModel.java:82`, `LionModel.java:89`). Waits for the owner |
| R4-33 | still true, costs only | `OtterModel.java:73-78`, `CrocodileModel.java:164-170`; nothing shows today |
| R4-34 | still true, a player could notice | a dying hippo's head goes on turning after you for a second (`HippoModel.java:55`, `:64-87`; `HippoEntity.java:692`) |
| R4-35 | still true, costs only | `LionModel.java:89`, `MonitorModel.java:120`, `HippoModel.java:69` |
| R4-36 | still true, costs only | `MonitorModel.java:100`; the half in `TermiteQueenModel.java:24-28` is Astra's |
| R4-37 | still true, costs only | `MonitorModel.java:101-103`, `:129-130` |
| R5-7 | Astra's | a player sees it as a short hitch. Measured from the game's own logs, 28 November to 18 December: 6,247 mounds put in after the first three of a sitting, 166 of them (about 3 in 100) over 50 ms, the longest 128 ms; the first three of a sitting up to 375 ms. `NewLandMounds.java:601-677` still does a whole mound in one tick |
| R5-9 | Astra's | a player sees termites building from outside: the clocks of 1 and 5 minutes are unchanged (`Mound.java:70`, `:78`, `:404`, `:899`), and `MoundAwayBuilding.java:96` still moves the stage on. Waits for the owner |
| R5-10 | Astra's | the whole plan is still walked for the spots, for "is soil wanted" and for the shaping (`Mound.java:680`, `:775-790`, `:941-952`); not measured |
| R5-11 | Astra's | unchanged: `macrotermes.json` has `max_workers` 200 and 0.25 blocks a day for each worker. Waits for the owner |
| R5-12 | Astra's | rare, a stray channel: `MoundShaping.java:155-158` still puts a tunnel block where the plan has soil, and `Mound.jobAt` (`:611`, with `:592-594`) finds no job for it |
| R5-13 | Astra's | costs only: the pretend mound (`MoundGrowth.java:428-429`) and the game (`Mound.java:604-617`) still judge apart |
| R5-15 | Astra's | `NestLedger.java:146` still hands on the whole rest of the budget and takes nothing off; `FungusGarden.java:100-141` walks every comb for each try; not measured |
| R5-16 | Astra's | a player can notice slow far colonies: only her body grows her (`TermiteQueenEntity.java:176-183`); away the size last seen counts (`NestLife.java:72`) |
| R5-17 | Astra's | unchanged: `StoreFoodGoal.java:86`. Waits for the owner |
| R5-18 | Astra's | a player who digs into a dead mound can find him: `TermiteKingEntity.java:133-169`, `KingCare.java:101-105`; `Colony.java:749` ends the colony without counting him |
| R5-22 | Astra's | a player sees it: the wear's days are unchanged (`MoundWear.java:27`, 5 days for the spires, `:32`, 30 days for the hump). Waits for the owner |
| R5-25 | Astra's | rare: `DeadMounds.java:549-553` still puts the washed-out soil down without looking who stands there, while its neighbour `DeadWorks.java:290` does look |
| R5-26 | Astra's | costs only: each place still has its own set of checks (for example `Mound.java:911-916`, `MoundAwayBuilding.java:116`, `DeadMounds.java:549`) |
| R5-27 | Astra's | only with a spawn egg: `Mound.isMoundBlock` (`:1056-1059`) still asks what kind of block, never whose |
| R5-28 | Astra's | costs only, termite tests. Most gaps are still there: no test names `moundWalls` or `moundReach`, and `Mound.fillForTests` (`:1159`) does not fill them |
| R5-29 | Astra's | smaller: there is one judge of rain now (`Colony.java:555`). Left: `Mushrooms.java:57-70` forgets whether it rained when the game closes and runs only near a player, so one who arrives just after the rain sees no mushrooms |
| R5-30 | Astra's | costs later: `Mound.java:343` has one steady pace and no place to ask the season |
| R5-31 | Astra's | only after an update changes the mound's plan: `Mound.java:229-243` keeps the saved counts once taken |
| R5-32 | Astra's | only after `/reload`: `Mound.java:294-296` hands out the held plan without asking which numbers it was made for |
| R5-33 | Astra's | costs only: `MoundPlan.java:220-228` still drops a failure without a word; `NewLandMounds.forgetAll` (`:167`) clears the waiting list only, not the kept plans |
| R5-34 | Astra's | only for somebody editing the species file: no range check in `SavannaNumbers.java:165-172` |
| R5-35 | Astra's | costs only: the comments are still wrong (`TermiteMoundBlock.java:123-127`, `BuildMoundGoal.java:37-49`, `MoundPlan.java:102`, `Mushrooms.java:56`, `MoundShaping.java:27-32`; the code's `dead_share` is 0.75 at `TermiteMoundStructure.java:79`, the file's 0.55) |
| R5-36 | Astra's | costs only: the dead branches are at `MoundShaping.java:171-173` and `MoundAwayBuilding.java:157` |
| R5-37 | Astra's | costs only: `BuildMoundGoal.java:177` and `:241` still write at INFO |
| R5-38 | Astra's | looks only: windows are opened by `BuildMoundGoal.java:258` alone |
| R5-39 | Astra's | rare: `MoundShaping.java:166` still leaves an insect in a channel where it is |
| R5-40 | Astra's | a player with a shovel can open and close a tunnel window in survival (`TermiteTunnelBlock.java:227-243`); the other small leftovers were not each looked at again |
| R5-41 | Astra's | `FungusGarden.java:426-443` still reads every comb for each question; not measured |
| R5-42 | Astra's | tiny: the four running fractions are still not saved (`GardenAway.java:20-25`) |
| R5-43 | Astra's | `DeadMounds.java:575` only marks a mound settled, `:798-819` still writes every column; the save's size was not measured |
| R5-44 | Astra's | costs only: `NewLandMounds.java:288-289` still asks "crowded" before "already put in" |
| R5-45 | Astra's | harmless: `NewLandMounds.java:501` |
| R5-46 | Astra's | `DeadWorks.java:92-104` still leaves out the side rooms; whether a gallery ever lies in one was not traced |
| R5-47 | Astra's | costs only, a test that may fail now and then: the fence is set at `TermiteNewLandTests.java:48` and `:63` and taken away only where a test ends well (`:126`, `:212` and on); there is no `finally` in the file |
| R5-48 | Astra's | tiny: `Mound.java:335-348` is still paid in one sum |
| R5-49 | Astra's | `BarePatches.java:159-193` has no limit a look; not measured |
| R5-51 | Astra's | true and meant to stay (the finding itself proposes no change): `DeadWorks.java:286-295` |
| R5-62 | Astra's | a player in spectator sees it: `FieldLife.java:520`, `:622` and `:692` still ask `viewersInSight`, which leaves a spectator out (`Watchers.java:48-50`). Shared code, but only termites use it. Waits for the owner |
| R5-66 | Astra's | a player sees it: soldiers never bite him. `Fights.java:90-94` needs a part the termites do not have; the comment at `DefendGoal.java:131` still says they lunge. Waits for the owner |
| R5-67 | Astra's | a player sees it in a far raid: `Alarm.java:478-504` and `:512-525` are unchanged, no soldier passes the drumming on. Waits for the owner |
| R5-68 | Astra's | half left as noted: 60 in 100 soldiers, at most 12, answer a raid nobody watches (`Raid.java:1984`, `:2052`), only those within 16 blocks a watched one |
| R5-70 | Astra's | costs later: the separate judges are all still there (`Alarm.java:381-385`, `RaidDefence.java:211`, `:301`); `Soldiers.java:175-176` still counts a paralysed soldier as fit |
| R5-71 | Astra's | a player can meet it: `Alarm.java:513` still stops a soldier that answers one trouble from hearing another |
| R5-72 | Astra's | `DefendGoal.java:267-273` still asks its legs directly, one place after another; `Soldiers.java:466-469` still hands out the beat by the seal without asking whether it can be reached; not measured |
| R5-73 | Astra's | a player can notice it by comparing colonies: `FieldLife.java:275-291` and the gate at `:542` are unchanged. Shared code, but only termites use it; to be built with a soak |
| R5-74 | Astra's | a little free food where two colonies meet: the count is still kept by each colony (`FoodStore.java:67`, `:641`, `:705-711`) |
| R5-76 | Astra's | smaller than it sounds: `GalleryUpkeep.java:380-382` still gives back the full length, but every new piece out to food takes its full length off again (`GalleryWeb.java:895`), so it does not add up for ever |
| R5-77 | Astra's | a player can notice a web that stands still after a raid: `GalleryWeb.java:483-485` and `:765-767` give up that second without counting a try when an attack is the reason |
| R5-78 | Astra's | rare: `GalleryWeb.pieceTo` (`:784-800`) asks neither about neighbours nor about attacks on the way; only the food itself is asked about (`ForagingHoles.java:888-889`) |
| R5-79 | Astra's | `ForagingHoles.java:389` still asks the dear question (is the whole gallery dug) before the cheap one (is the hole open); swapping the two is the whole fix; not measured |
| R5-81 | Astra's | a player can meet it: away, only the turns are picked (`Galleries.java:380-385`), and coming back sets no hole right (`GalleryCatchUp.java:39-44`), so holes stand open by day 70 to 120 blocks off |
| R5-82 | Astra's | costs only, termite tests: the galleries still have no sample for the save-and-load check (`SavannaParts.java`) |
| R5-83 | Astra's | `NestWalls.java:97-121` is worked out afresh by `Alarm.java:320` and `:663`; the wide look at `Alarm.java:370-373`; the inside cells at `Nest.java:1052-1056`. Not measured |
| R5-84 | Astra's | rare: `HiddenTrips.java:219-220` and `:345-362` still put it back without asking whether that cell is open |
| R5-85 | Astra's | costs only: `GalleryUpkeep.java:408-438` never takes a filled piece out of `smallPieces`; `HiddenTrips.java:152` still goes by the number of tunnels |
| R5-86 | Astra's | no change was proposed: `DangerMap.java:230` fades by game time |
| R5-87 | Astra's | a player can notice: no dead leaves of the giant trees in `macrotermes.json`'s food list. Waits for the owner |
| R5-88 | Astra's | a player can notice over weeks: `BarePatches.java:156` and `:188` still put back the one kind, the short tuft (`macrotermes.json`, `grows_back`) |
| R5-89 | Astra's | `DeadWoodCall.java:84-86` still measures the wood before asking whether it is known; not measured |
| R5-90 | Astra's | costs only: `new_holes.small_pieces` and `small_food.pieces` are still two 8s in `macrotermes.json`; the wood is still listed in three places |
| R5-91 | Astra's | costs only: no range check (`SavannaNumbers.java:240-251`, `:259-261`) |
| R5-92 | Astra's | `GalleryWeb.java:1131` still saves each piece's whole way; not measured |
| R5-93 | Astra's | rare: `GalleryUpkeep.java:330-334` checks the blocks it fills, `soilFor` (`:391-399`) reads the ones beside them unchecked |
| R5-94 | Astra's | costs only: no termite goal asks to run every tick, so `DefendGoal.java:36` (20) is a bite every two seconds and `RetreatGoal.java:27` (300) is 30 seconds |
| R5-95 | Astra's | may never show: `FeedingGallery.java:44`, `:85` still stop at 256 |
| R5-96 | Astra's | costs later: `BarePatches.java:110` and `:190` have fixed times |
| R5-97 | Astra's | costs only: still wrong at `Alarm.java:53`, `:57`, `:353`, `:509-510`, `FeedingGallery.java:36`, `:43`, `TermiteHoleBlock.java:16-18`, `GalleryWeb.java:484`, `Raid.java:1851`; the class comment of `SavannaEvents.java:26-29` is ours, not Astra's |

## A player can meet it after all

### R1-49 (graded C; I suggest B): a colony insect that steps into a Nether portal is lost for good, and its colony counts it for ever

**In play:** you build a Nether portal within reach of a nest's foragers (a termite colony forages out to about 56 blocks). Now and then an insect walks into the purple and is gone. In the Nether a few stray insects stand about for ever, belonging to nobody. At home the colony goes on counting them, so it runs with that many fewer real workers than it thinks. A young queen who has not dug in yet and walks through would found a second colony on the other side.

**The path, step by step:**
1. To the ants' route planner a portal block is open air (`LevelCellMap.isOpen`, 41-58).
2. None of the colony insects says "I do not use portals". In our code only the tumbleweed does (`TumbleweedEntity.java:160`).
3. Minecraft lets any living creature through (`LivingEntity.java:3453`), and one that is not a player goes at once, without the wait a player has (`NetherPortalBlock.java:114`).
4. The colony is told nothing: `ModEvents.java:45-47` passes over an insect that left for another dimension.
5. On the other side it finds no colony with its number and drops it (`TermiteWorkerEntity.java:201-211`, `MatabeleEntity.java:460-470`); it never goes away by itself (`AbstractAntEntity.java:3123`).
6. At home nothing puts the count right: `Population.direct` (581-632) only swaps bodies with the numbers it has. A search of both mods for any such repair found none.
7. A queen without a colony makes one (`TermiteQueenEntity.java:149-154`).

**How sure:** each step is `proven` by reading. `Likely`: how often a route really crosses the portal, since it stands in a frame an ant would mostly walk round. Not looked at: whether insects counted but gone can keep a colony without a queen from ending.

**The fix:** colony insects never use portals: one rule in the shared insect body (`AbstractAntEntity`), as the tumbleweed has.

No other finding of rounds 1 to 5 came out worse than its grade. Two came out smaller: R5-76 (a new piece out to food takes the given-back length off again) and R5-29 (there is one judge of rain now).

## The ten most worth fixing, best value first

None of these is in Astra's lane by name; numbers 1, 5, 7, 8 and 9 are in the shared insect code her colonies use too, so she should be told. "Your call" means the owner was asked and has not answered.

1. **R1-49**, lost insects at a Nether portal: colony insects never use portals, one rule in `AbstractAntEntity`.
2. **R4-32**, a buffalo or lion killed on a step dies with one end in the air (your call; the review's pick is yes): `StandTilt` holds the last tilt once the animal is dead.
3. **R4-34**, a dying hippo's head still follows you: `HippoModel` leaves out the eyes and head once it is dead, one line.
4. **R4-17**, a muddy footprint hanging in the air beside a ledge: `MudFootprints` checks the block under the print's own place, not under the player's middle.
5. **R3-5**, a stung insect's load vanishes: it drops its load as a dying insect does, in place of deleting it.
6. **R4-30**, a crocodile or monitor snapping into its pose as you come near: the first near picture counts as one ordinary frame, so the pose eases in.
7. **R3-1 and R3-43**, a staggering insect is quick again after you leave and come back to the world: on loading, the slowness is put back while the venom is working.
8. **R3-21**, termites eat a player's hay bales with `mobGriefing` off (your call; the review's pick is yes): only the eating of hay bales asks the rule, the nest's own digging does not.
9. **R3-30**, an insect sent home loses its first try now and then: the four goals plan their walk when they start, as `FleeGoal` does already.
10. **R4-9**, clean-looking pigs and cows shedding mud (your call; the review's pick is yes): Minecraft's own animals get no mud coat at all.

**Just under the ten:** R4-19 (remember each walk's speed note in place of reading it as text at every frame: small and safe, though its gain was not measured). R3-20 with R3-33 (far colonies dig and cut twice as fast as the insects you watch) is a bigger thing than any of the ten, but it changes how fast termite colonies grow, so it needs the owner's answer and Astra.

## For Astra: the termite and raid ones a player can meet

- To see beside a mound or a raid: R5-9 (building from outside), R5-22 (dead mounds slump within a month), R5-66 (soldiers never bite a player), R5-67 and R5-71 (soldiers that do not hear), R5-81 (holes left open by day 70 to 120 blocks off), R5-62 (grass vanishing before a spectator).
- To see over days: R5-16 (far queens stay small), R5-73 (far colonies fed by nothing), R5-77 (the web stands still after a raid), R5-88 (tall grass does not come back tall), R5-68 (raids watched and unwatched are fought differently).
- To feel as a hitch: R5-7. In the game's own logs since 28 November about 3 mounds in 100 still take over 50 ms in one tick, the longest 128 ms, after the first few of a sitting. So the "about 15 ms" of the last note is right for most mounds, not for all.
- The cheapest cost to try first: R5-79, two questions swapped in one line (`ForagingHoles.java:389`).

## Not reached

All 160 have a verdict. Where the look was thinner than the rest:

- R2-25, R3-4 and R3-29 are lists of small leftovers: seen as still there, not every line of them checked.
- R3-27: the two feeding goals were searched, not read again line by line.
- R5-28 and R5-82 (what no test checks): judged by searching the tests' names and the parts' samples, so a test under another name could have closed one of the gaps.
- R5-40 and R5-85: the first items were read, the last small ones were not each looked at again.
- R5-46: whether a gallery can lie in a side room is still not traced.
- The findings that need a measurement (the 13 "not settled", and the rows of Astra's that say "not measured") stay open until somebody measures; none was judged cheap or dear by guess.
- R5-7's count is from the logs of the play folder on this computer. What else ran at the time (tests, other games) is not known, so the longest times may be the computer's and not the mod's.
