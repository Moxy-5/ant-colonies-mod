# Round 21, reader 6: the river fish, the bull shark, and the life kit every animal shares

Read whole, in `framework/src/main/java/com/antcolonies/animal/`: AnimalLife, AnimalLives, Attention, Carried, LifeNumbers, LifeStage, Sex, RoomToBreed, SeekMateGoal, GuardPlaceGoal, HitChain, HasLife, Nearing, GoExactly, ClutchClock, EggClutchBlock, EggClutchBlockEntity, BodyPart, TrueFloors; and `colony/WorldDays`, `season/Seasons`.
Read whole, in `savanna/src/main/java/com/antcolonies/savanna/`: animal/BarbEntity, BarbFeedGoal, DistichodusEntity, DistichodusGrazeGoal, TilapiaFryGoal, TilapiaNestGoal, GrazeAlgaeGoal, HideInCoverGoal, AirGulpGoal, RiverCover, RiverBed, GivenUp, CatfishScatterEggsGoal, HuntTilapiaGoal, EggMeals, BullSharkGoals, DungPickGoal; worldgen/RiverZones; registry/SavannaMobCategories; block/CatfishEggsBlock; all 34 files in `data/antcolonies/animal_life/`; the spawn files of the river animals.
Read in part: animal/TilapiaEntity, CatfishEntity, BullSharkEntity (all but the first 55 to 60 lines), block/AlgaeBlock (from line 60), TilapiaNestBlock, SnailEggsBlock, FrogEggsBlock; SavannaEvents (95-300); OtterEntity (the hunt and the held catch); CrocodileEntity (its fish rule, its hold, the roll); GiantWaterBugEntity (its hold); HeldCatch, FlyCloudEntity (the landed fly), RemainsEntity (`leave`), LandShares (`room`), BigSavanna (`lives`); the biome files (climate and spawn lists).
Minecraft 1.21.1's own source: AbstractFish, AbstractSchoolingFish, WaterAnimal (air), Bucketable, Axolotl (its young), SpawnPlacementTypes, NaturalSpawner (60-420).

### 1 (B, proven): an otter eats the player's own fish, the ones from a bucket or with a name tag
**In play:** the player carries tilapia home in buckets, or names one, and lets them go in the river or a pool beside it. Crocodiles, catfish, bull sharks, frogs and water bugs leave them alone. The first otter within 12 blocks catches and eats them, with no drops. The same for a named barb, crab or bullfrog.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/OtterEntity.java:1136-1138` (what it hunts), `:1639-1640` (picking its prey), `:1200-1206` (the meal: the fish is removed).
**Proof:** `isPrey` asks only for the kind (crab, barb, tilapia, bullfrog). The search at 1640 adds: alive, not the one it gave up on, not held by another, not hidden in the reeds. Nothing asks for `fromBucket()` or a name. The catch is then made unable to be hurt, carried and removed. Every other hunter of fish has the rule: `CrocodileEntity.isFish` (2753-2757, which says "the player's own fish"; the shark uses it too, `BullSharkEntity.java:1001`), `HuntTilapiaGoal.java:244`, `BullfrogGoals.java:291-297`, `GiantWaterBugEntity.java:1467-1468`. A hungry otter looks about every half second and is full for 5 to 7.5 minutes after a meal (a third of that after a small fish), so one otter living near takes two or three a game day, or more when they are small.
**Tried to refute:** no later check in the hunt, the bite or `grab`; the otter's plans do not mention it; it is not in `OPEN-BUGS.md`. The monitor's named crabs and snails (round 9, "Name tags") are the same kind of gap but were written down; the otter was not.
**Fix:** in `isPrey`, leave out anything with a name and any fish `fromBucket()`. It changes play only for the player's own animals.

### 2 (C, proven): young fish born in the player's own pond vanish as soon as the player goes on a trip
**In play:** the player lets two or more tilapia from buckets go in a pond at home. They dig a nest and breed, and the pond has young. The player walks more than 128 blocks away and comes back: every fish born there is gone, only the ones that came out of a bucket are left. The pond never fills.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/TilapiaEntity.java:469-483` (the young are made), `:630-633` (who may be removed).
**Proof:** a tilapia is kept only if it came from a bucket or has a name (`AbstractFish.java:45-52` and line 632). `letOutFry` makes each young fish with its size, age and mother, but never marks it as kept, whatever its mother is. So a fish born of two kept parents counts as wild: from 96 blocks it may go, past 128 it goes at once.
**Tried to refute:** the river's wild fish are meant to go, and must. But for the player's own animals the game's own rule is the other one: a baby axolotl born of bucket parents is kept (`Axolotl.java:267`), and our own tadpole already hands it on (`TadpoleEntity.java:224-226`: a kept tadpole's froglet is kept). The young of a kept fish can be scooped up again one by one to save them, but nothing tells the player so.
**Fix:** in `letOutFry`, if the mother is kept (from a bucket, named or marked), mark each young one as kept. The local limit of 30 within 48 blocks still holds the number down. It changes play only in stocked ponds.

### 3 (C, proven): a mother tilapia scooped into a bucket loses her eggs, and will not breed again for days
**In play:** a female with a swollen throat (eggs in her mouth) looks like the best one to take home. Let out of the bucket, her throat is flat, no young come, and she waits out the rest of her four days before she can breed again.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/TilapiaEntity.java:590-600`; what an ordinary save keeps besides: `:565-573`.
**Proof:** a bucket keeps the fish's "Life" (sex, age, size, wait to breed) and nothing else. Her eggs, when she got them and how long she cares for young are in other entries (`Eggs`, `EggsSince`, `CaringUntil`), written only by the ordinary save. The wait to breed is in "Life", so it stays. The young already hatched and in her mouth are not lost: they swim out as she is taken (`:485-492`).
**Tried to refute:** `Bucketable.bucketMobPickup` calls only `saveToBucketTag` and then removes the fish; nothing else carries the eggs over.
**Fix:** write and read those three entries for the bucket too. No other change to play.

### 4 (C, proven in the code; how it looks is not seen): the catfish male never takes his place at the female's tail while they court
**In play:** on a rainy night she leads him to the shallows. The plan has him curled round her tail. He plays the curled clip wherever he happens to have stopped, up to about 1.3 blocks from her, then swims after her when she gets farther off, and stops again.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/CatfishEntity.java:237-240`; `framework/src/main/java/com/antcolonies/animal/SeekMateGoal.java:104-112`.
**Proof:** each turn he is told to go to a point beside her tail with `getMoveControl().setWantedPosition`. Minecraft's fish obey that only while they are following a route (`AbstractFish.java:181`: not when the route "is done"; else the speed is set to 0, line 198). The courtship itself stops his route as it begins (`SeekMateGoal.java:110-112`), and while he does have a route, chasing her, the route sets its own point over this one. So the line never moves him. The kit's "last bit straight in" (104-107) has no effect for a tilapia or catfish for the same reason. The other fish goals know this and push the fish by hand (`BarbFeedGoal`, `DungPickGoal`, `GrazeAlgaeGoal`).
**Tried to refute:** the catfish has no swimming control of its own. The breeding itself still works: as soon as he is out of touch he gets a new route, so the courtship runs to its end and the eggs come.
**Fix:** in his half of `courting`, push him gently toward the point and turn him to her heading, as `BarbFeedGoal` does. Only the look of the courtship changes.

### 5 (C, proven): a catfish eats a fish out of a crocodile's or otter's jaws, or out of a water bug's claws
**In play:** an otter swims to the bank with a tilapia, a crocodile is gulping one, or a water bug hangs feeding on a barb. A hungry catfish within 14 blocks heads for that same fish, snaps, and it is gone from the other's mouth.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/HuntTilapiaGoal.java:243-246` (which fish it may hunt), `:206-221` (the swallow removes the fish).
**Proof:** a held fish rides its holder and is still alive and in the water. The catfish's rule asks for the kind, alive, in water, wild, near and not hidden, but not whether it is held. The bull shark (`BullSharkEntity.java:1001`), the otter (`OtterEntity.java:1640`), the crocodile (`CrocodileEntity.java:2613`) and the water bug (`GiantWaterBugEntity.java:1467`) all leave a held one alone. Being "unable to be hurt" does not help the fish, as it is removed, not hurt. The water bug holds its catch longest, 40 seconds (`FEED_TICKS` 800), and starts over with nothing.
**Tried to refute:** no holder gets stuck: the otter lets go and hunts again, the crocodile finishes its gulp with nothing in its mouth, the water bug swims back to its spot. So it only looks wrong.
**Fix:** add "not held by another" (`!t.isPassenger()`) to `huntable`. No other change to play.

### 6 (C, likely): a distichodus frightened close to the bank throws itself onto land and can die there
**In play:** hit one, or watch a crocodile or catfish strike beside it, where the water meets a low bank: it leaps clear of the water, lands on the grass and flops. If it does not flop back in, it dies after about 20 seconds.
**Where:** `savanna/src/main/java/com/antcolonies/savanna/animal/DistichodusEntity.java:168-187`; called at `:201-206` (hit) and `HuntTilapiaGoal.java:183-188` (half the strikes near it).
**Proof:** the leap goes straight away from whatever frightened it, 0.3 sideways and 0.55 up a tick, which carries it about 2 blocks. Nothing looks whether there is water where it comes down. A hunter comes from the deep middle and the fish feeds by reeds and mats at the edge, so "away" is often toward the bank. On land Minecraft's fish hop on the spot, 0.05 sideways at random (`AbstractFish.java:118-128`), and lose 2 of their 6 health a second once 15 seconds of air are gone (`WaterAnimal.java:36-46`).
**Tried to refute:** the plan wants the leap and says nothing of land. Not settled: how often one is near enough to a bank no more than a block high; that needs watching in the game.
**Fix:** before it leaps, look 2 blocks along the way; with no water there, leap to the side where there is, or only bolt. The leap over water stays as it is.

## Sound

- **Growing and breeding (the kit):** growth, the wait to breed, sex and size save and load right, also for old saves; growth never runs back; a mate that dies, unloads or is taken frees the other; a mate out of reach is left out for five minutes. No egg waits long enough to miss its hatching (every hatching time is under the 10 days after which eggs count as gone). Eggs go by the world's running time, so sleeping or `/time set` does not harm them.
- **Days never going back (`WorldDays`, new in round 20):** read whole; its sum is right for sleeping, `/time set` back and forward, and a command that holds the sun still; it is ready before the world's animals load.
- **Carrying young, guarding, hit boxes, looking at things:** young in a mouth are let out when the mother is killed, eaten or scooped up, and are not doubled by a save. Hit boxes pass leads, name tags and clicks to the animal.
- **Filling up or emptying out:** neither, by reading. The world spawns tilapia only up to 23 within 64 blocks and breeding stops at 30 within 48; tilapia and catfish share one cap of 45 round a player, barbs have 40, distichodus 8, sharks 2. The spawner keeps replacing what is eaten. The meals are far apart (catfish 2 to 8 minutes, a shark about a day), so the catch stays well under what comes back. Nothing was measured in a running game.
- **A player's pond:** on the floodplain it counts as an oxbow and gets a few fish of its own (meant); on the open savanna as a rain pan, with none (meant). Under a roof or in a cave nothing spawns.
- **Waterfalls and one-block water:** tilapia need two blocks of water, distichodus two, sharks four. A barb may appear in water one block deep, also flowing (its note says 1 to 3 deep); a barb in a farm's water hole is possible on river or floodplain land but should be rare.
- **Ice:** the savanna's lands are all far too warm to freeze; under ice a player places, the catfish gives up its trip for air and tries again later, without harm.
- **The shark:** the round 9 fixes for the breach, the stranded shark, its meetings with crocodiles and hippos and its hunts are whole; every one of its actions has an end.
- **Barbs and distichodus** do not breed, as planned; they lean on the spawner alone. A fly a barb was after is free again when that barb dies.

## Not reached

- Nothing was run. The numbers in a river over many days are reckoned from the caps, meals and waits, not counted in a long run.
- The kit's other users (crocodile nests, frog, crab, snail, eagle, warthog and the rest) were only checked where they call the kit; their own breeding code belongs to other readers.
- The making of the oxbows, river algae and bends (`OxbowFeature`, `RiverAlgaeFeature`, `RiverBends`) and the drawing code and clips of the five fish were not read.
- Left out as too small to matter: a guarding crocodile that is interrupted on her way back to the nest may, once in a while, wait a minute before going on; a tilapia male moved far from his nest reads its land once.
