# Round 21, reader 3: the crocodile

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`. All by reading; nothing was built or run.

**Read whole:** S/animal `CrocodileEntity`, `CrocodileBreeding`, `CrocFlySnapGoal`, `NestLane`, `EggMeals`, `HeldCatch`, `Holds`, `RiverBed`, `Shore`;
S/block `CrocodileNestBlock`, `CrocDroppingsBlock`; S/worldgen `CrocodileNestFeature`; S/client `CrocodileRollClient`;
F/animal `AnimalLife`, `SeekMateGoal`, `GuardPlaceGoal`, `HitChain`, `BodyPart`, `Carried`, `ClutchClock`, `EggClutchBlock`, `EggClutchBlockEntity`, `GoExactly`, `RoomToBreed`; F/colony `LandReady`;
the crocodile's life, spawn, nest feature and slide loot files.
**Read in part:** `NestSites` (its rules), `HippoEntity` (its territory goal), `HippoPodFeature` (`lay`), `FlyCloudEntity` (the landed fly), `RiverCover`, `TrueFloors` (the first 120 lines), `Grazing.bankStand`,
`SavannaEvents` (the mount and despawn events), the crocodile's lines in `SavannaEntities`, `SavannaBlocks`, `SavannaItems` and the language file; round 9 parts 1 and 2; the crocodile's lines in OPEN-BUGS, round 20, DESIGN and the life cycle plan.
Minecraft and NeoForge facts were looked up in the sources (named at each finding).

## Findings

### 1 (B, proven): a mother who has just dug out her young runs away from anyone standing within 6 blocks, and never carries them to the water
**In play:** you stand by a crocodile's nest to watch it hatch (in creative, where she does not see you off; or in survival a few blocks outside the 5 she
guards). She guards it boldly, digs it open, the hatchlings crawl out, and at that moment she bolts into the water. Five seconds later she comes out, sees you, bolts again, and so on.
After a minute the hatchlings give up on her and go to the water alone: no carrying in the mouth, no nursery, nobody guarding them. It spoils the very scene a player waits four days for.
**Where:** `S/animal/CrocodileBreeding.java:401-407`; `S/animal/CrocodileEntity.java:508-516`, `:959-960`, `:1136-1147`, `:1062-1066`; `CrocodileBreeding.java:257`, `:303`.
**Proof:** 1. What keeps a mother from fleeing a player is only `guardPlace() == null` in the fright check (`CrocodileEntity:959`). 2. When the nest is dug open the mother goal sets `nestAt = null` (`CrocodileBreeding:404`) and
goes on to fetch the young (`:406`). 3. `guardPlace` answers her nest or her nursery (`CrocodileEntity:512-515`); the nursery is only made at her first delivery (`CrocodileBreeding:494-497`). So from the hatching to the first delivery it answers "nothing".
4. She is on land then, so within half a second `playerTooNear` (6 blocks, 2.5 if you crouch; a creative player counts, only a spectator does not, `:1138`) startles her. 5. Startled, the mother goal ends (`:303`)
and may not start (`:257`) for 100 ticks, and the rush to the water (`PlungeGoal`, priority 0) takes her in. 6. Back in the water the goal starts again (`hatchSite` is still set), she walks out, and step 4 repeats. 7. The young wait 1,200 ticks at most (`CrocodileBreeding:70`, `CrocodileEntity:984-985`).
Every time a player stands that near. A hit on her in that stretch does the same (`hurt`, `:1009`, `:1028`): she flees rather than turns.
**Tried to refute:** the nursery guard goal, `motherWork` and `busyMother` do know `hatchSite` and `carried`, but the fright check asks none of them. With nobody within 6 blocks all works. From the second trip on she has a nursery and stands firm.
**Fix:** in the fright check and in `hurt`, count a mother with `hatchSite` set or young in her mouth as guarding (she does not flee). Only this scene changes.

### 2 (B, proven): the courting male never comes to lie beside the female: the pair play their 21 second show with one body through the other
**In play:** the courtship (head slaps, dancing water, the roll) is played with the two middles about 1.3 blocks or less apart, at whatever angle he arrived, so two bodies of 5.5 and 7.5 blocks lie through each other. The plan says he lies alongside, facing her way.
**Where:** `S/animal/CrocodileBreeding.java:109-126`; `F/animal/SeekMateGoal.java:95-118`; `S/animal/CrocodileEntity.java:322`.
**Proof:** 1. The kit starts the show once the middles are within `touch` = half of both widths + 0.5: for a 0.9 wide box at sizes about 1.02 and 0.78 that is 1.3 blocks (`SeekMateGoal:95`). 2. `alongside` wants him 1.87 x 1.11 x 0.9 = 1.9 blocks to her side. It stops his route
(`CrocodileBreeding:116`) and then gives his move control the spot (`:118`). 3. The crocodile's move control is Minecraft's `SmoothSwimmingMoveControl`; its `tick` moves only `if (operation == MOVE_TO && !mob.getNavigation().isDone())`, else it sets every speed to 0
(`net/minecraft/world/entity/ai/control/SmoothSwimmingMoveControl.java`, `tick`). With the route just stopped, `isDone()` is true, so the spot is never swum to. 4. The turn to her heading is only in the other branch, within 0.3 of the spot (`:119-125`), which he never reaches.
5. If he did reach it, the kit would send him back: 1.9 is over `touch`, so `SeekMateGoal:96-111` would swim him in again.
**Tried to refute:** Minecraft's own pushing apart acts only while the walking boxes overlap (about 0.8), and she is held still. The breeding film does have a live pair courting (`tools/film/crocodile_breeding_frames.film`, `live_court`), but I have seen no pictures from it. So I did not see it drawn; that the spot is never swum to is certain from the code.
**Fix:** move him by a gentle push toward the spot (as the bask's settling does, `CrocodileEntity:1468-1474`), turn him all the while, and let the kit count a pair as together out to the kind's own courting distance. Looks only.

### 3 (B, proven): once a crocodile has you, no command or item gets you out: not creative, not spectator, not /tp, an ender pearl or chorus fruit
**In play:** seized while testing or playing, you type `/gamemode creative`: nothing can hurt you any more, but you stay in the jaws and are rolled up to 12 times (about 42 seconds) unless you hit it hard enough. `/gamemode spectator` leaves you, a spectator, in the jaws.
`/tp` (your own, or a friend's to save you), an ender pearl (used up) and chorus fruit put you back in the mouth the next tick. A `/tp` to another dimension while held leaves you there at the crocodile's coordinates, inside rock or over lava, still held.
The same blind spot at the other end: switch to creative, spectator or Peaceful while it is creeping up on you (up to 30 seconds) and it still seizes you.
**Where:** `S/SavannaEvents.java:327-333`; `S/animal/CrocodileEntity.java:2152-2158` (`stalk`), `:2182`, `:2448-2464` (`grab`), `:2478-2520` (`roll`).
**Proof:** 1. The event refuses every way off while the crocodile holds a living player, whoever asks. 2. `Entity.removeVehicle` returns without letting go when it is refused (`Entity.java:2143-2150`). 3. `ServerPlayer.setGameMode` (spectator), `ServerPlayer.teleportTo`, the pearl and the fruit all
get you off by `stopRiding`/`unRide` and then only move you (`ServerPlayer.java` `teleportTo`, `setGameMode`; `ThrownEnderpearl.onHit`; `ChorusFruitItem.finishUsingItem`). 4. Next tick `positionRider` (`CrocodileEntity:793-805`) sets you back at its teeth. 5. `ServerPlayer.changeDimension` does not clear the ride
(`setRemoved` lets go only for a removal that destroys), and the world ticks a player as a passenger wherever he is (`ServerLevel.tickPassenger`). 6. The hold is ended only by 8 points of damage to it, your death, or 12 rolls (`:2513`). 7. Creative, spectator and Peaceful are asked only when prey is picked (`isPrey:2636-2639`), never in `stalk`, `charge`, `grab` or `roll`.
**Tried to refute:** `/kill` and leaving the game do get you out. A held player cannot use a portal (`Entity.canUsePortal(false)` is false for a passenger, `Entity.java:2274`, `:2781-2783`), so the other-dimension case needs a command.
**Fix:** refuse only the player's own step off (sneaking) while he is a fair catch: let it through when the player is creative, a spectator, or is being teleported; and have the hunt let go when a player prey stops being fair (one test in the hunt's `tick`). Being held in survival stays as it is.

### 4 (A for what it does, but very rare; the way there proven, the odds not measured): making a new-land nest mother can crash the world
**In play:** you travel along a river through new land and the game crashes with "Accessing LegacyRandomSource from multiple threads" (or "Exception generating new chunk"). Most players will never meet it: it takes two threads in the same few billionths of a second, once for each mother made (about one per 300 blocks of new river).
**Where:** `S/animal/CrocodileEntity.java:325`; `S/worldgen/CrocodileNestFeature.java:157`.
**Proof:** 1. New land's nests are laid in the decoration step, which runs on the world-making threads (`ChunkMap.runGenerationTask` hands it to the worldgen mailbox, `ChunkStatusTasks.generateFeatures`). 2. At half the nests the feature makes a mother with `create(level.getLevel())` (`:157`). 3. Her constructor rolls
`level.random.nextInt(1200)` (`:325`): the live world's own dice, not hers. 4. Those dice are not made for two threads (`Level.java:107`, `RandomSource.create()`): when two threads roll at once, `LegacyRandomSource.next` throws. 5. The game's own thread rolls the same dice all the time (mob spawning, weather, random ticks). 6. The throw lands on either thread; both end in a crash report.
**Tried to refute:** the rest of her making uses her own dice or the region's (`AnimalLife` rolls with `mob.getRandom()`). I searched the other animals placed by new land (hippo, buffalo, lion, warthog, impala): none rolls `level.random` in its constructor. The fish, the bullfrog and the shark do, but they are never made by new land.
**Fix:** `sunIn = random.nextInt(1200)` (her own dice). One word; nothing changes in play.

### 5 (C, proven): a mother's hiss can crash the game on the one tick her nursery days end
**In play:** you stand in survival by a mother's nursery just as her two days of care run out; if that very tick is the last of her hiss, the server crashes. One tick in roughly 200, and only if you are there then.
**Where:** `S/animal/CrocodileBreeding.java:672`; `S/animal/CrocodileEntity.java:508-516`.
**Proof:** 1. At tick 30 of the hiss `tick()` asks `Vec3.atCenterOf(croc.guardPlace())` with no check for "nothing". 2. `guardPlace` answers null from the tick the game time reaches `crecheUntil` (`:515`). 3. The goal's own check (`canContinueToUse`, which does ask) runs only every second tick (`Mob.serverAiStep`); the hiss counts from 1 on a checked tick, so tick 30 always falls on an unchecked one. 4. A null there is a crash while ticking the animal.
**Tried to refute:** on tick 29 the check has passed, so it needs the care to end exactly on tick 30. Her nest cannot vanish from `nestAt` meanwhile (only the mother goal clears it, and that one is held off).
**Fix:** take the place once at the top of `tick` and stop if it is null.

### 6 (C, proven): hatchlings let out by a player's hit are strangers to their own mother: she does not fetch them, and may eat one
**In play:** you hit a nest whose eggs are calling, with the mother beside it. The young crawl out as planned, but she pays them no mind: no carrying, no nursery. Hungry from days of guarding, she hunts at once, and a hatchling in the water by her is fair prey. The same when a blast opens the nest, or when she had not come after three calls.
**Where:** `S/block/CrocodileNestBlock.java:175`, `:225`, `:240`; `S/animal/CrocodileEntity.java:472-477`, `:2632-2635`, `:2015-2016`.
**Proof:** 1. All three ways call `letOut(level, pos, null)`, so `hatchedBy(null)` leaves `motherId` empty. 2. Her fetching asks for young with her id (`CrocodileBreeding:414-415`): none. 3. With the nest gone her `nestAt` is cleared (`:275-276`), `guardPlace` is null and she may hunt; her hunger ran down while she guarded (`:935-937`). 4. `isPrey` spares only young whose `motherId` is hers. A hatchling feeds her half a day (`FED_SMALL`), so she takes one, not the clutch.
**Tried to refute:** she may pick you or a fish first if nearer. The design wants the young out "there and then"; it says nothing of her turning on them.
**Fix:** in `letOut` with no mother given, pass the one guarding this nest if she is within 32 blocks (`motherNear` already looks for her). She then gathers them as after her own digging.

### 7 (C, proven in the code; how often is for play to show): a mother starts her two days of care over again each time she meets one of her older young on a bank
**In play:** two days after the hatching her care should end. But the young stay hatchlings for four days more and go ashore to sun themselves; when she comes within 8 blocks of one lying there, she picks it up, carries it to the water and guards a new nursery there for two more days, attacking players and not hunting or mating. It can repeat until they are six days old.
**Where:** `S/animal/CrocodileBreeding.java:283-285`, `:412-416`, `:494-497`; `data/antcolonies/animal_life/crocodile.json` (`young_days` 6, `care_days` 2).
**Proof:** 1. `youngToFetch` takes any young of hers within 8 blocks that is out of the water with no nursery now. Nothing asks whether it has just hatched. With no hatching under way it looks round her own spot (`:413`). 2. After the care days `crecheAt()` is null for all of them. 3. Hatchlings bask like any crocodile (`AshoreGoal` and `BaskGoal` ask no age). 4. `deliver` then starts a new nursery of the full `careTicks`.
**Tried to refute:** she does not do it while she basks herself (the bask holds the same priority) or while a player frightens her. With no young ashore near her nothing happens.
**Fix:** fetch only while `hatchSite` is set, or young that still wait for her (`waitForMother > 0`). Her care then ends when the life file says.

### 8 (C, proven): shot while it is stalking, the crocodile sinks on the spot in place of making off
**In play:** you shoot, from the bank, the crocodile creeping up on you. It should dive and swim off out of reach (your call, R9-24). It does when it was idling. When it was hunting, it only goes under where it is for five seconds, an easy target, and then hunts you again.
**Where:** `S/animal/CrocodileEntity.java:1030-1036`, `:1041-1055`, `:2073`, `:2597-2600`.
**Proof:** 1. The hit startles it and plans the way off (`:1034-1035`). 2. Within two ticks the hunt's own check fails because it is startled (`:2073`), and the hunt's `stop` ends the route just made (`:2600`). In the tick between, the stalk may already plan its way back to the prey (`:2174-2175`). 3. Nothing plans the way off again. 4. No hunting pause is set (only an escape from its jaws sets one, `:1024`), so when the fright is over it hunts again at once.
**Tried to refute:** idle, basking or walking ashore, the route stands. With prey in its jaws this branch is not used, on purpose.
**Fix:** remember the place of danger and plan the way off once no hunt runs (or end the hunt first), with the usual hunting pause.

### 9 (C, likely): a mother with a hippo resting by her nest goes to and fro between the two
**In play:** a pod's pool or resting bank lies within about 7 blocks of a nest: the mother swims off 12 blocks, comes back to within 6 of her nest, turns away again, for as long as the hippo stays; a bull bites her now and then (5 hearts, at most about once a minute). A female on her way to dig a nest there keeps setting off for the same spot.
**Where:** `S/animal/CrocodileEntity.java:342-349`, `:1586-1639`; `F/animal/GuardPlaceGoal.java:52-56`; `S/animal/CrocodileBreeding.java:293-298`, `:314-316`, `:545-584`.
**Proof:** 1. Keeping clear of hippos (priority -1) takes her over from guarding (0) and from the nest work (1) within 7 blocks of a hippo and ends 10 blocks off. 2. She is then over 6 blocks from her nest, so guarding walks her back into the 7. 3. R9-7 cured this for basking spots only: `nestSite` asks for no hippos. 4. The nest work, broken off, starts with no site and finds the same nearest one again; a spot counts as failed only when her minute runs out (`:314`), which it never does.
**The open step:** how often a hippo rests that near a nest. Nest sites and pod sites are picked without knowing of each other (`NestSites`, `HippoPodFeature`), but I did not work out how often they meet.
**Fix:** let `nestSite` pass by spots with a hippo near (`byHippo`, as the basking spots do), and a mother at her nest mind only a charging hippo.

### 10 (C, proven): the crocodile's nest is missing from the creative menu
**In play:** you look for the nest in the creative menu to place one: it is not there, though the eggs of the snail, the catfish, the bullfrog and the eagle are. Only `/give` brings it.
**Where:** `S/registry/SavannaItems.java:234`; `S/SavannaEvents.java:574-581`.
**Proof:** the item exists, with a name and a picture, but `SavannaItems.CROCODILE_NEST` is written nowhere in `SavannaEvents`. I compared every plain block item in `SavannaItems` with that file: it is the only one missing.
**Tried to refute:** no comment, plan or commit text I found says it was left out on purpose.
**Fix:** one line beside the other clutches.

## Round 9's fixes, checked again
- R9-1 (partner mark), R9-5 (the player's own animals), R9-7 (basking spots; finding 9 is the half it did not reach), R9-10 (a nest far away): right and whole.
- R9-6 (Peaceful): right for a new hunt; one already under way goes on (finding 3).
- R9-24 and R9-11's first half: works for an idle crocodile, not a hunting one (finding 8).
- R20-81 and R20-82 in the guard and the mate search: read line by line, sound.

## Sound
- **The hunt on prey:** fish, frogs, small animals, big animals on the bank, herd animals and buffalo calves each end in every way I tried (prey dead, gone, mounted, out of the water, out of reach; the crocodile hurt or killed). No hunt without an end. Riders, ridden animals and a player in a boat are never picked.
- **The hold over a save, a quit and a logout:** prey is saved riding and let go on load with its own mind back; a player who logs out takes the crocodile along and is free on his return; nothing is doubled or lost.
- **Prey killed, scooped into a bucket or stolen while being swallowed:** no copy, no crash.
- **The nest:** laying, covering, the calls, room and shells follow the game time, so `/time set` and sleeping cannot upset them. Breaking it by hand, blasts, a piston, water and dug-out sand behave as written. No loot is meant (no loot table on purpose).
- **Carried young** come out if she is killed, and are saved with her otherwise; a change of dimension keeps them.
- **The world's nests** stay inside the land they may touch, and read no live land.
- **The fly snap, eaten eggs, the otter's grip, the holds file, the river bed rule, the shore stand and the eagle's lane:** nothing found.

## Not reached
- The crocodile's model and drawing (`CrocodileModel`, `CrocodileRenderer`), its clips and block models, except the roll's drawing code.
- The prey animals' side of the `led` mark: only how the impala, the warthog and the hare answer a blow and a flight was read (nothing found), not the rest of their minds.
- Costs already listed as "to measure" (R9-2, R9-8, R9-9) were not judged again.
