# Round 21, reader 4: hippo, otter, monitor lizard

S = `savanna/src/main/java/com/antcolonies/savanna`, F = `framework/src/main/java/com/antcolonies`.

**Read whole:** `S/animal/HippoEntity.java`, `S/animal/MonitorEntity.java` (from line 60; above it are imports), `S/animal/OtterEntity.java` (from line 80), `S/animal/HuntTilapiaGoal.java`, `S/animal/HeldCatch.java`, `S/animal/Shore.java`, `RiverBed.java`, `RiverCover.java`, `Trip.java`, `Grazing.java`, `GivenUp.java`, `S/worldgen/HippoPodFeature.java`, `F/colony/LandReady.java`, `F/colony/GroundTop.java`, `F/animal/AnimalLife.java`, `LifeNumbers.java`, `HasLife.java`, `RoomToBreed.java`, `AnimalLives.java`, `F/entity/body/TrueFloors.java`, `BlockMoves.java`; the data files `animal_life/{hippo,monitor,otter}.json`, `neoforge/biome_modifier/{monitor,otter}_spawns.json`, `worldgen/*/hippo_pods.json`.
**Read in part:** `S/animal/RemainsEntity.java` (280-328), `S/animal/BuffaloEntity.java` (200-216), `S/SavannaEvents.java` (107-120, 215-275), `S/gametest/RiverLifeTests.java` (2262-2330), `META-INF/enumextensions.json` (the hippo and otter groups), Minecraft's `MoveControl`, `SmoothSwimmingMoveControl`, `PathNavigation`, `WalkNodeEvaluator`, `LivingEntity`, `Mob`, `Entity`; round 9's parts 3, 4 and 5, round 20's findings for these animals, `docs/OPEN-BUGS.md`.

### 1 (B, proven for the number): a charging hippo moves about ten times faster than it was meant to
**In play:** you stay too near a hippo after its yawn, or shoot one, and it does not run at you: it is simply on you, two or three blocks per tick (the notes want 4 blocks a second; the setting gives about 50). Nobody can run away (a sprint is 5.6 blocks a second), so its "gives up past 16 blocks" never happens on foot. Shot from up to 32 blocks away it arrives in about a second, and it overshoots and jerks about on the way.
**Where:** `S/animal/HippoEntity.java:122-123` (the number and the wish), `:281` (its base speed), `:1518` (used), `:650-659` (its own movement in water); compare `S/animal/BuffaloEntity.java:207-214`.
**Proof:**
1. Line 122-123: "about 0.5 and 4 blocks a second", `STROLL = 0.8, CHARGE_SPEED = 6.0`. Base speed 0.2 (281), so the setting handed to the legs is 1.2.
2. Minecraft uses that number twice on land: as the push and as how far the "stick" is pressed (`Mob.setSpeed`, `LivingEntity.travel`), the second held to at most 1 (`Entity.getInputVector:1402-1407`). So each tick adds 1.2 blocks and ground drag keeps 0.546 of the last tick's: 1.2, then 1.86, settling at about 2.6 blocks a tick, 53 a second. In water its own code (0.9 push, 0.6 kept) comes to about the same.
3. The project has measured this law itself: the buffalo has the same base speed 0.2 and its charge pace **1.70** was measured in a game test at about 5 blocks a second ("push goes with the square of the speed"). The hippo's is 6.0. The buffalo came four days after the hippo and the hippo was not looked at again.
4. The one test of the charge (`aHippoYawnsAtAPlayerThenChargesAndBites`) asks only for the yawn and the bite, so it passes.
**Tried to refute:** looked for a slower path in water, a cap on its speed, or a smaller step in its own `travel`: none. Its stroll (0.8) is fine: about 1.1 blocks a second. The exact look in the game (how far it overshoots) is worked out, not seen.
**Fix:** `CHARGE_SPEED` about 1.5 (4 blocks a second) to 1.7 (5, as the buffalo). This changes play: a running player can then get away. Test it by measuring the pace, as the buffalo's test does.

### 2 (B, proven): a hippo cannot reach a swimmer in water four or more blocks deep: it sinks out of sight under them and never bites
**In play:** you swim over a hippo pool. The hippo yawns at you, then drops to the river bed below you and stands there for up to 12 seconds, harmless, then rests and does it again. You can hit it or shoot it while it floats and it answers the same way. The river's most dangerous animal is safe to swim over exactly where it lives: a pod is laid in the deepest water of its chunk and the rivers near the coast are a median 7 deep.
**Where:** `S/animal/HippoEntity.java:706-711` (sinks while charging), `:277` (its routes run on the bed only), `:345-355` (where the jaws are and how far they reach), `:1500-1520` (the charge), `S/worldgen/HippoPodFeature.java` (`lay`: deepest first), `docs/plans/savanna-rivers.md:66` (median depth 7).
**Proof:**
1. While it charges, `going` is true, so every tick pushes it down until it stands on the bed; there is no line that lifts it.
2. Its routes may not float, so Minecraft starts them on the bed below it (`WalkNodeEvaluator.getStart`, the not-floating branch) and it only gets on along the route once it is within a block of the bed's height (`PathNavigation:271`).
3. The bite asks for the target within 0.9 blocks of a point 0.7 blocks over the hippo's feet (its size is 1.03 at most). So the target's feet must be under about 1.7 blocks above the bed. A player treading water has their feet about 1.4 under the surface, a player swimming flat about half a block: in water 4 deep that is 2.5 to 3.4 above the bed.
4. `TerritoryGoal.tick` has no other branch: it asks for the same route every 8 ticks until the charge's 240 ticks are over, then rests.
**Tried to refute:** a swimmer whose box touches the snout at the very moment the charge starts is bitten once, since the hippo is still at the surface then. The charge test uses shallow ground. Round 9 noted only that hippos leave boats alone, not this.
**Fix:** while it charges something in the water, hold it at its floating depth and swim it straight at the target instead of sinking it (its charge clip on the bed stays for shallow water). It makes deep hippo water dangerous, which is a change in play, and the one its notes describe. Do it together with finding 1.

### 3 (C, likely): after a reload, and from its spawn until its first swim, nothing keeps an otter near its water (the monitor had this fault and was mended; the otter was not)
**In play:** now and then an otter well out in the grass with no river near, wandering for good. It cannot find its way back (it looks for water within 10 blocks only), finds nothing to eat, and since it is kept while a player is within 96 blocks it holds one of the two otter places round the player, so the river itself has one otter fewer.
**Where:** `S/animal/OtterEntity.java:936-938` (the only place its home is set: while it is in the water), `:1053-1065` (set down on the bank at spawn, no home), `:1100-1116` (what is saved: its life and its hunger, not its home), `:364` (the stroll), `:3135` on (`SwimAboutGoal`), `:3028` (the skitter asks "is it within my home" only if it has one). The mended twin: `S/animal/MonitorEntity.java:1044`, `:1080`, `:1090-1091`.
**Proof:**
1. The home spot is what holds its strolls within 14 blocks of the water. Minecraft does not save a mob's home spot (round 9, R9-40), and the otter's own save leaves it out.
2. An otter on land when the world is saved, or just spawned (always put on the bank), so has no home until it is next in the water.
3. On land it strolls about every 5 seconds, up to 10 blocks any way (`RandomStrollGoal`, 1 in 50 on every second tick), but thinks of swimming only about every 16 seconds (1 in 160), and only finds water within 10 blocks. So there are about three free strolls before the first swim; once they have taken it more than 10 blocks from the water nothing leads it back.
**Tried to refute:** most otters are at the water's edge and swim within half a minute, which sets the home again: hence C and "likely", the drift itself was not measured. A curious or playful otter skitters in short bursts instead of strolling, which drifts less. Neither round 9 (part 3) nor the open list has it for the otter.
**Fix:** the monitor's own three lines: set the home at spawn, save it, set it again on load. No other change to play.

## Sound

- **Hippos can never have young, and that is meant:** the life file says no breeding, there is no mate-seeking goal, and the design notes say a killed pod stays gone until calves come. No half-built path to a calf was found. They are never removed by the game and a pod is laid only with new land, so their number can only fall.
- **A monitor saved half way up a tree cannot happen:** it climbs single steps and banks only, never trees. A staged move is not saved, and its box is never inside a block, so one saved in the middle of a climb stands where its box was, on the lower or the upper level. The same for the hippo and the otter.
- **Hippo goals cut in the middle** (going home, the bank rest, nibbling, grazing, wandering the pool, the yawn and the charge): each puts its own state back, and a hippo hurt while lying gets up first. A reload in the middle of any of them leaves it calm.
- **Monitor goals cut in the middle** (flee, hiss, hunt, watch, bask): the same; the first-tick freeze (R9-37), the saved home (R9-40) and "let go of what it cannot reach" (R20-83) hold.
- **Otter:** a catch is let go or eaten on every way out (hurt, killed, unloaded, reloaded: R9-27, 28); either otter ends a game that is off (R9-29), every stage of the newer duets, sneaking and tag has a clock, and a duet cut short ends the game for both; the pup that cannot reach its mother (R20-29) tries again after a minute or when she has moved on; the escape is not planned on every tick (R9-33); fire makes it run (R9-34); kept within 96 blocks (R9-30).
- **The hippo's moved pool and landing (R20-85, R9-16 to 18)** hold: a pool gone or 64 blocks behind is replaced, land that is not loaded is not taken for a dried pool.
- **A led animal is kept (R20-28)** covers all three.
- **The catfish's hunt** (`HuntTilapiaGoal`): spares named and bucket fish, gives up, rests, and does not search on every tick (R9-25).
- **Numbers:** otters and monitors each stay at two round a player and come back through the world's spawner; they do not breed by design; pups grow up while loaded.
- Known already and left out: otters beside a hippo pod being frightened again and again, named fish eaten (R9-36), thunderstorms read as night (R9-19), the monitor strolling out of the water while startled (R9-43).

## Not reached

- `MoveRider`, `Placement` and most of `Duets` were read only where the otter uses them (they are another reader's: the shared body).
- `PodSites`, `RiverSites`: where along a river a pod site falls was not checked again.
- Drawing (the three renderers and models) and sounds.
- Nothing was run: the hippo's real path while charging (1, 2) and how far a homeless otter drifts (3) are worked out from the code, not seen.
